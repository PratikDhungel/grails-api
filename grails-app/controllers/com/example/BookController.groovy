package com.example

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
class BookController {

    // This controller only speaks JSON (≈ always res.json(...), never HTML).
    static responseFormats = ['json']

    // Injected by name, same as in services. Controllers stay thin: HTTP in/out only,
    // the actual work happens in services.
    BookService bookService

    /**
     * GET /api/books?max=10&offset=0
     *
     * Method parameters are bound from the request automatically:
     * `Integer max` <- ?max=...   (≈ const max = parseInt(req.query.max))
     * A missing or non-numeric value just becomes null - no crash.
     */
    def index(Integer max, Integer offset) {
        int safeMax = Math.min(max ?: 10, 100)      // default 10, cap at 100 (protect the DB)

        // built-in list -> SELECT ... FROM books ORDER BY id LIMIT ? OFFSET ?
        List<Book> books = bookService.list(max: safeMax, offset: offset ?: 0, sort: 'id')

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
}
