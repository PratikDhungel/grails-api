package com.example

import com.example.security.CurrentUserAware
import com.example.security.policy.Policy

import static org.springframework.http.HttpStatus.CONFLICT
import static org.springframework.http.HttpStatus.CREATED
import static org.springframework.http.HttpStatus.FORBIDDEN
import static org.springframework.http.HttpStatus.NO_CONTENT
import static org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY

/**
 * A controller = a class in grails-app/controllers whose name ends in "Controller".
 * Each public method is an "action" that can handle an HTTP request.
 *
 * Express equivalent:
 *   router.get('/api/books',     (req, res) => ...)   -> index()
 *   router.get('/api/books/:id', (req, res) => ...)   -> show()
 *
 * The URL -> action wiring lives in UrlMappings.groovy (≈ the router).
 */
class BookController implements CurrentUserAware {

    // This controller only speaks JSON (≈ always res.json(...), never HTML).
    static responseFormats = ['json']

    // Injected by name, same as in services. Controllers stay thin: HTTP in/out only,
    // the actual work happens in services.
    BookService bookService

    // Declared as the INTERFACE type, filled with the BookPolicy bean (resources.groovy).
    // This controller only knows "something that can answer canCreate/canUpdate for books".
    Policy<Book> bookPolicy

    /**
     * GET /api/books?max=10&offset=0
     *
     * Method parameters are bound from the request automatically:
     * `Integer max` <- ?max=...   (≈ const max = parseInt(req.query.max))
     * A missing or non-numeric value just becomes null - no crash.
     */
    def index(Integer max, Integer offset) {
        int safeMax = Math.min(max ?: 10, 100)      // default 10, cap at 100 (protect the DB)

        // join fetch -> SELECT books + authors in ONE query (no N+1 when the view reads author.name)
        List<Book> books = bookService.findAll(max: safeMax, offset: offset ?: 0, sort: 'id')

        // `respond` = content negotiation + rendering (≈ res.json(books))
        respond books
    }

    /**
     * GET /api/books/:id
     *
     * `Long id` <- the $id segment of the URL   (≈ req.params.id)
     */
    def show(Long id) {
        // built-in get -> SELECT ... FROM books WHERE id = ?
        // `respond null` makes Grails return 404 (rendered by views/notFound.gson)
        //   ≈ if (!book) return res.status(404).json({ message: 'Not Found' })
        respond bookService.get(id)
    }

    /**
     * POST /api/books
     * Body: {"title": "...", "isbn": "...", "price": 9.99, "publishedYear": 2001, "author": 1}
     *
     * `Book book` as a parameter = DATA BINDING from the JSON body (≈ new Book(req.body)):
     *   1. Grails creates a new Book
     *   2. copies matching JSON fields onto it ("author": 1 -> loads Author with id 1)
     *   3. runs the constraints -> any problems end up in book.errors
     * Our code runs only after all that.
     */
    def save(Book book) {
        // Ownership: an AUTHOR may only create books for their own author profile.
        // (Checked against the BOUND book: "author": 2 in the JSON is what we're judging.)
        if (!bookPolicy.canCreate(currentUser, book)) {
            respond([error: 403, message: 'You can only create books for your own author profile'], status: FORBIDDEN)
            return
        }

        // Invalid input -> 422 + the list of errors (rendered by views/errors/_errors.gson)
        //   ≈ if (!result.success) return res.status(422).json(result.error)   (Zod style)
        if (book.hasErrors()) {
            respond book.errors, status: UNPROCESSABLE_ENTITY
            return
        }

        // built-in save -> SELECT (unique isbn check) + INSERT INTO books ...
        bookService.save(book)

        // 201 Created + the saved book (now it has an id, dateCreated, ...)
        //   ≈ res.status(201).json(book)
        respond book, status: CREATED
    }

    /**
     * PUT /api/books/:id
     * Body: any fields to change, plus the "version" the client last saw, e.g.
     *   {"price": 11.99, "version": 0}
     *
     * Unlike save(), we load the EXISTING row first, then copy the body onto it.
     */
    def update(Long id) {
        // built-in get -> SELECT ... FROM books WHERE id = ?
        Book book = id ? bookService.get(id) : null
        if (book == null) {
            respond null            // 404
            return
        }

        // Ownership check #1, on the book AS STORED: is it the caller's book?
        if (!bookPolicy.canUpdate(currentUser, book)) {
            respond([error: 403, message: 'You can only edit your own books'], status: FORBIDDEN)
            return
        }

        Map body = request.JSON as Map     // the parsed JSON body (≈ req.body)

        // ---- Optimistic locking ------------------------------------------------------------
        // Every UPDATE bumps the row's `version`. If the client edited version 0 but the DB is
        // already at version 1, someone else saved in between -> refuse instead of silently
        // overwriting their change ("lost update"). 409 Conflict = "reload and try again".
        // (Not sent through `respond book.errors`: views/errors/_errors.gson forces status 422.)
        if (body.version != null && book.version > (body.version as Long)) {
            respond([error  : 409,
                     // .toString(): "${...}" makes a GString, which the JSON renderer would output as {}
                     message: "Book ${id} was changed by someone else (now version ${book.version}). Reload it and try again.".toString()],
                    status: CONFLICT)
            return
        }

        // Copy the body onto the loaded book (≈ Object.assign(book, req.body)),
        // but never let the client set these fields.
        bindData(book, body, [exclude: ['id', 'version', 'dateCreated', 'lastUpdated']])

        // Ownership check #2, on the book AFTER binding: the body may contain "author": <someone else>.
        // Without this, an author could move their book onto another author's profile.
        // (Nothing is saved yet: the changed object is just discarded at the end of the request.)
        if (!bookPolicy.canUpdate(currentUser, book)) {
            book.discard()     // tell Hibernate: forget the changes, don't flush them
            respond([error: 403, message: 'You can only assign books to your own author profile'], status: FORBIDDEN)
            return
        }

        // hasErrors() = binding errors (e.g. "price": "abc"); validate() = constraints.
        // Check hasErrors() FIRST: validate() clears the binding errors.
        if (book.hasErrors() || !book.validate()) {
            respond book.errors, status: UNPROCESSABLE_ENTITY
            return
        }

        // built-in save -> UPDATE books SET ..., version = version + 1 WHERE id = ? AND version = ?
        bookService.save(book)
        respond book                // 200 OK + the updated book
    }

    /**
     * DELETE /api/books/:id
     *
     * ≈ Express:
     *   const book = await prisma.book.delete(...).catch(() => null)
     *   if (!book) return res.status(404).json(...)
     *   res.status(204).end()
     */
    def delete(Long id) {
        // built-in delete -> SELECT ... WHERE id = ?, then DELETE FROM books WHERE id = ? AND version = ?
        Book deleted = id ? bookService.delete(id) : null
        if (deleted == null) {
            respond null                    // 404
            return
        }
        // 204 No Content: success, and there's nothing to send back (≈ res.status(204).end())
        render status: NO_CONTENT
    }
}
