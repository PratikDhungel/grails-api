package com.example

import com.example.security.policy.Policy
import com.example.web.BaseApiController

import static org.springframework.http.HttpStatus.CREATED
import static org.springframework.http.HttpStatus.NO_CONTENT

/**
 * Author endpoints. Same structure as BookController (see that file for the detailed explanations),
 * plus two endpoints that use the Author -> Books relationship.
 *
 *   GET    /api/authors               index
 *   GET    /api/authors/:id           show
 *   POST   /api/authors               save     (EDITOR+)
 *   PUT    /api/authors/:id           update   (EDITOR+, or the author's own account)
 *   DELETE /api/authors/:id           delete   (ADMIN; cascades to the author's books)
 *   GET    /api/authors/:id/books     books    (nested resource)
 *   GET    /api/authors/:id/summary   summary  (business logic from CatalogService)
 */
class AuthorController extends BaseApiController {

    static responseFormats = ['json']

    // Injected by name
    AuthorService authorService
    BookService bookService
    CatalogService catalogService
    Policy<Author> authorPolicy        // the AuthorPolicy bean - same interface as bookPolicy, different rules

    @Override
    protected String resourceName() { 'Author' }

    /** GET /api/authors?max=10&offset=0 */
    def index(Integer max, Integer offset) {
        // built-in list -> SELECT ... FROM authors ORDER BY id LIMIT ? OFFSET ?
        respond authorService.list(max: safeMax(max), offset: offset ?: 0, sort: 'id')
    }

    /** GET /api/authors/:id */
    def show(Long id) {
        // built-in get -> SELECT ... FROM authors WHERE id = ?   (null -> 404)
        respond authorService.get(id)
    }

    /** POST /api/authors   Body: {"name": "...", "email": "..."} */
    def save(Author author) {
        if (!authorPolicy.canCreate(currentUser, author)) return forbidden('Only editors can create authors')

        // binding + constraints already ran (blank name, invalid email, duplicate email -> errors)
        if (author.hasErrors()) return unprocessable(author.errors)      // 422

        // built-in save -> SELECT (unique email check) + INSERT INTO authors ...
        authorService.save(author)
        respond author, status: CREATED                                   // 201
    }

    /** PUT /api/authors/:id   Body: fields to change + "version", e.g. {"name": "...", "version": 0} */
    def update(Long id) {
        // built-in get -> SELECT ... FROM authors WHERE id = ?
        Author author = id ? authorService.get(id) : null
        if (author == null) return notFound()                             // 404

        // Ownership: an AUTHOR may only edit their own profile
        if (!authorPolicy.canUpdate(currentUser, author)) return forbidden('You can only edit your own author profile')

        Map body = request.JSON as Map
        if (isStale(author, body)) return conflict(id, author.version)   // 409

        // 'books' excluded too: the books collection is managed through /api/books.
        // (`user` needs no entry: it's bindable: false in the domain class.)
        bindData(author, body, [exclude: NEVER_BIND + ['books']])

        if (author.hasErrors() || !author.validate()) return unprocessable(author.errors)   // 422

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
        if (deleted == null) return notFound()                            // 404
        render status: NO_CONTENT                                         // 204
    }

    /**
     * GET /api/authors/:id/books   (nested resource: "the books OF this author")
     */
    def books(Long authorId) {
        // built-in get -> SELECT ... FROM authors WHERE id = ?
        Author author = authorId ? authorService.get(authorId) : null
        // the OVERLOADED notFound(String): a specific message, since the URL is about books
        if (author == null) return notFound("Author ${authorId} not found".toString())
        // dynamic finder -> SELECT ... FROM books WHERE author_id = ?
        respond bookService.findAllByAuthor(author)                       // [] if they have no books
    }

    /**
     * GET /api/authors/:id/summary -> {"author": "...", "bookCount": 2, "totalValue": 22.49}
     */
    def summary(Long authorId) {
        // CatalogService.authorSummary -> get author + findAllByAuthor, in one read-only transaction
        respond authorId ? catalogService.authorSummary(authorId) : null  // null -> 404
    }
}
