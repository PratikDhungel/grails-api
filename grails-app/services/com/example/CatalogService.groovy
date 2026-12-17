package com.example

import grails.gorm.transactions.Transactional
import groovy.util.logging.Slf4j
import jakarta.annotation.PostConstruct

/**
 * A *regular* Grails service: a class in grails-app/services whose name ends in "Service".
 * Grails registers it as a singleton Spring bean named `catalogService`.
 *
 * Data Services (AuthorService/BookService) = simple CRUD, auto-implemented.
 * Regular services (this)                   = business logic that combines several steps.
 *
 * ≈ a NestJS @Injectable() service, or the "service layer" module you'd write in Express.
 */
@Slf4j   // adds a `log` field (≈ const log = pino() at the top of a JS module)
class CatalogService {

    // ---- Dependency injection (autowire BY NAME) -------------------------------------------
    // Spring sees a property called `authorService`, finds the bean with that name and sets it.
    // We never write `new AuthorService()`. ≈ NestJS: constructor(private authorService: AuthorService)
    AuthorService authorService
    BookService bookService

    // ---- Lifecycle callback ----------------------------------------------------------------
    // Runs once at startup, AFTER the dependencies above were injected, BEFORE any request.
    @PostConstruct
    void init() {
        log.info "[lifecycle] CatalogService created; injected authorService=${authorService != null}, bookService=${bookService != null}"
    }

    /**
     * Create an author and their books as ONE unit of work: all rows are saved, or none are.
     *
     * @Transactional wraps the method, conceptually:
     *     BEGIN
     *       ...method body...
     *     COMMIT            -- if it returns normally
     *     ROLLBACK          -- if it throws a RuntimeException (e.g. ValidationException)
     *
     * Express equivalent you'd write by hand:
     *     const client = await pool.connect();
     *     try { await client.query('BEGIN'); ...; await client.query('COMMIT'); }
     *     catch (e) { await client.query('ROLLBACK'); throw e; }
     *     finally { client.release(); }
     */
    @Transactional
    Author createAuthorWithBooks(Map authorProps, List<Map> booksProps) {
        // built-in save -> SELECT (unique email check) + INSERT INTO authors ...
        Author author = authorService.save(new Author(authorProps))
        log.info "Saved author id=${author.id}, now saving ${booksProps.size()} book(s)"

        booksProps.each { Map props ->
            Book book = new Book(props)
            book.author = author
            // built-in save -> SELECT (unique isbn check) + INSERT INTO books ...
            // The data service's own transaction JOINS this one (it doesn't start a new one).
            // If this book is invalid -> ValidationException -> the author INSERT above is rolled back too.
            bookService.save(book)
        }
        author
    }

    /**
     * readOnly = true: a hint to Hibernate/Postgres that nothing will be written
     * (skips dirty-checking, can be routed to a read replica). Use it for every pure read.
     */
    @Transactional(readOnly = true)
    Map authorSummary(Long authorId) {
        // built-in get -> SELECT ... FROM authors WHERE id = ?
        Author author = authorService.get(authorId)
        if (!author) return null

        // dynamic finder -> SELECT ... FROM books WHERE author_id = ?
        List<Book> books = bookService.findAllByAuthor(author)
        [
            author    : author.name,
            bookCount : books.size(),
            totalValue: books.sum(0.0) { it.price },   // ≈ books.reduce((s, b) => s + b.price, 0)
        ]
    }
}
