package com.example

import com.example.security.CurrentUserAware
import com.example.security.policy.Policy

import static org.springframework.http.HttpStatus.CONFLICT
import static org.springframework.http.HttpStatus.CREATED
import static org.springframework.http.HttpStatus.FORBIDDEN
import static org.springframework.http.HttpStatus.NO_CONTENT
import static org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY

/**
 * Author endpoints. Same structure as BookController (see that file for the detailed explanations),
 * plus two endpoints that use the Author -> Books relationship.
 *
 *   GET    /api/authors               index
 *   GET    /api/authors/:id           show
 *   POST   /api/authors               save
 *   PUT    /api/authors/:id           update
 *   DELETE /api/authors/:id           delete   (cascades to the author's books)
 *   GET    /api/authors/:id/books     books    (nested resource)
 *   GET    /api/authors/:id/summary   summary  (business logic from CatalogService)
 */
class AuthorController implements CurrentUserAware {

    static responseFormats = ['json']

    // Injected by name
    AuthorService authorService
    BookService bookService
    CatalogService catalogService
    Policy<Author> authorPolicy        // the AuthorPolicy bean - same interface, different rules

    /** GET /api/authors?max=10&offset=0 */
    def index(Integer max, Integer offset) {
        int safeMax = Math.min(max ?: 10, 100)
        // built-in list -> SELECT ... FROM authors ORDER BY id LIMIT ? OFFSET ?
        respond authorService.list(max: safeMax, offset: offset ?: 0, sort: 'id')
    }

    /** GET /api/authors/:id */
    def show(Long id) {
        // built-in get -> SELECT ... FROM authors WHERE id = ?   (null -> 404)
        respond authorService.get(id)
    }

    /**
     * POST /api/authors
     * Body: {"name": "...", "email": "..."}
     */
    def save(Author author) {
        if (!authorPolicy.canCreate(currentUser, author)) {
            respond([error: 403, message: 'Only editors can create authors'], status: FORBIDDEN)
            return
        }

        // binding + constraints already ran (blank name, invalid email, duplicate email -> errors)
        if (author.hasErrors()) {
            respond author.errors, status: UNPROCESSABLE_ENTITY
            return
        }
        // built-in save -> SELECT (unique email check) + INSERT INTO authors ...
        authorService.save(author)
        respond author, status: CREATED
    }

    /**
     * PUT /api/authors/:id
     * Body: fields to change + the "version" the client last saw, e.g. {"name": "...", "version": 0}
     */
    def update(Long id) {
        // built-in get -> SELECT ... FROM authors WHERE id = ?
        Author author = id ? authorService.get(id) : null
        if (author == null) {
            respond null                                                    // 404
            return
        }

        // Ownership: an AUTHOR may only edit their own profile
        if (!authorPolicy.canUpdate(currentUser, author)) {
            respond([error: 403, message: 'You can only edit your own author profile'], status: FORBIDDEN)
            return
        }

        Map body = request.JSON as Map

        // Optimistic locking: client edited an older version -> 409
        if (body.version != null && author.version > (body.version as Long)) {
            respond([error  : 409,
                     message: "Author ${id} was changed by someone else (now version ${author.version}). Reload it and try again.".toString()],
                    status: CONFLICT)
            return
        }

        // 'books' excluded too: the books collection is managed through /api/books, not by replacing it here
        bindData(author, body, [exclude: ['id', 'version', 'dateCreated', 'lastUpdated', 'books']])

        if (author.hasErrors() || !author.validate()) {
            respond author.errors, status: UNPROCESSABLE_ENTITY            // 422
            return
        }

        // built-in save -> UPDATE authors SET ... WHERE id = ? AND version = ?
        authorService.save(author)
        respond author
    }

    /**
     * DELETE /api/authors/:id
     * Book `belongsTo` Author, so Hibernate deletes the author's books first (cascade).
     */
    def delete(Long id) {
        // built-in delete -> SELECT author, SELECT their books, DELETE each book, DELETE the author
        Author deleted = id ? authorService.delete(id) : null
        if (deleted == null) {
            respond null                                                    // 404
            return
        }
        render status: NO_CONTENT                                           // 204
    }

    /**
     * GET /api/authors/:id/books   (nested resource: "the books OF this author")
     * ≈ Express: router.get('/api/authors/:authorId/books', ...)
     */
    def books(Long authorId) {
        // built-in get -> SELECT ... FROM authors WHERE id = ?
        Author author = authorId ? authorService.get(authorId) : null
        if (author == null) {
            respond null                                                    // 404: unknown author
            return
        }
        // dynamic finder -> SELECT ... FROM books WHERE author_id = ?
        respond bookService.findAllByAuthor(author)                         // [] if they have no books
    }

    /**
     * GET /api/authors/:id/summary -> {"author": "...", "bookCount": 2, "totalValue": 22.49}
     * The controller stays thin: the logic lives in CatalogService (written in step 4).
     */
    def summary(Long authorId) {
        // CatalogService.authorSummary -> get author + findAllByAuthor, in one read-only transaction
        respond authorId ? catalogService.authorSummary(authorId) : null    // null -> 404
    }
}
