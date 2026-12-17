package com.example

import grails.util.Environment
import grails.validation.ValidationException
import groovy.util.logging.Slf4j

/**
 * BootStrap runs ONCE at startup, after every Spring bean exists and is wired,
 * and before the app accepts HTTP requests. ≈ a seed script run at server start.
 */
@Slf4j
class BootStrap {

    // Injected by name, same as in a service.
    CatalogService catalogService
    AuthorService authorService
    BookService bookService

    def init = { servletContext ->
        log.info "[lifecycle] BootStrap.init - all beans are ready"

        // Only seed in development, and only when the DB is empty (BootStrap runs on every restart).
        if (Environment.current != Environment.DEVELOPMENT || authorService.count() > 0) {
            return
        }

        log.info "===== Seeding data ====="
        catalogService.createAuthorWithBooks(
            [name: 'Ursula K. Le Guin', email: 'ursula@example.com'],
            [
                [title: 'A Wizard of Earthsea', isbn: '978-0553383041', price: 9.99, publishedYear: 1968],
                [title: 'The Left Hand of Darkness', isbn: '978-0441478125', price: 12.50, publishedYear: 1969],
            ]
        )
        catalogService.createAuthorWithBooks(
            [name: 'Ted Chiang', email: 'ted@example.com'],
            [[title: 'Exhalation', isbn: '978-1101947883', price: 15.00, publishedYear: 2019]]
        )

        // ---- DEMO: a transaction that fails halfway and rolls back -----------------------
        // The author is valid and gets INSERTed, then the 2nd book fails validation
        // (negative price, malformed ISBN). Expect: ROLLBACK, and NO 'Bad Example' author in the DB.
        log.info "===== Rollback demo ====="
        try {
            catalogService.createAuthorWithBooks(
                [name: 'Bad Example', email: 'bad@example.com'],
                [
                    [title: 'Valid Book', isbn: '978-0000000001', price: 5.00],
                    [title: 'Invalid Book', isbn: 'nope', price: -1],
                ]
            )
        } catch (ValidationException e) {
            log.warn "Rollback demo failed as expected: ${e.errors.allErrors.size()} validation error(s) " +
                     "-> ${e.errors.fieldErrors*.field}"
        }

        log.info "===== Result: ${authorService.count()} authors, ${bookService.count()} books ====="
        log.info "Summary for author 1: ${catalogService.authorSummary(1L)}"
    }

    def destroy = {
        log.info "[lifecycle] BootStrap.destroy - app shutting down"
    }
}
