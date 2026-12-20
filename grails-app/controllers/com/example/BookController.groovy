package com.example

import com.example.pricing.DiscountCatalog
import com.example.pricing.DiscountPolicy
import com.example.pricing.Money
import com.example.security.policy.Policy
import com.example.web.BaseApiController

import static org.springframework.http.HttpStatus.CREATED
import static org.springframework.http.HttpStatus.NO_CONTENT

/**
 * A controller = a class in grails-app/controllers whose name ends in "Controller".
 * Each public method is an "action" that can handle an HTTP request.
 *
 * Express equivalent:
 *   router.get('/api/books',     (req, res) => ...)   -> index()
 *   router.get('/api/books/:id', (req, res) => ...)   -> show()
 *
 * The URL -> action wiring lives in UrlMappings.groovy (≈ the router).
 *
 * `extends BaseApiController` (INHERITANCE): notFound(), forbidden(), conflict(), unprocessable(),
 * isStale(), safeMax(), NEVER_BIND and currentUser all come from the parent class.
 */
class BookController extends BaseApiController {

    // This controller only speaks JSON (≈ always res.json(...), never HTML).
    static responseFormats = ['json']

    // Injected by name. Controllers stay thin: HTTP in/out only, the work happens in services.
    BookService bookService

    // Declared as the INTERFACE type, filled with the BookPolicy bean (resources.groovy).
    // This controller only knows "something that can answer canCreate/canUpdate for books".
    Policy<Book> bookPolicy

    DiscountCatalog discountCatalog    // all promotions by code (resources.groovy)

    /** Fills in the parent's abstract method (OVERRIDING). */
    @Override
    protected String resourceName() { 'Book' }

    /**
     * GET /api/books?max=10&offset=0
     * `Integer max` <- ?max=...   (≈ const max = parseInt(req.query.max)); missing/invalid -> null
     */
    def index(Integer max, Integer offset) {
        // join fetch -> SELECT books + authors in ONE query (no N+1 when the view reads author.name)
        respond bookService.findAll(max: safeMax(max), offset: offset ?: 0, sort: 'id')
    }

    /**
     * GET /api/books/:id      `Long id` <- the $id URL segment (≈ req.params.id)
     */
    def show(Long id) {
        // built-in get -> SELECT ... FROM books WHERE id = ?     (null -> 404 via views/notFound.gson)
        respond bookService.get(id)
    }

    /**
     * POST /api/books
     * Body: {"title": "...", "isbn": "...", "price": 9.99, "publishedYear": 2001, "author": 1}
     *
     * `Book book` as a parameter = DATA BINDING from the JSON body (≈ new Book(req.body)):
     * Grails creates the Book, copies matching fields ("author": 1 -> loads Author 1), runs the constraints.
     */
    def save(Book book) {
        // Ownership: an AUTHOR may only create books for their own author profile.
        if (!bookPolicy.canCreate(currentUser, book)) return forbidden('You can only create books for your own author profile')

        if (book.hasErrors()) return unprocessable(book.errors)        // 422

        // built-in save -> SELECT (unique isbn check) + INSERT INTO books ...
        bookService.save(book)
        respond book, status: CREATED                                   // 201
    }

    /**
     * PUT /api/books/:id
     * Body: fields to change + the "version" the client last saw, e.g. {"price": 11.99, "version": 0}
     */
    def update(Long id) {
        // built-in get -> SELECT ... FROM books WHERE id = ?
        Book book = id ? bookService.get(id) : null
        if (book == null) return notFound()                             // 404

        // Ownership check #1, on the book AS STORED: is it the caller's book?
        if (!bookPolicy.canUpdate(currentUser, book)) return forbidden('You can only edit your own books')

        Map body = request.JSON as Map                                  // ≈ req.body
        if (isStale(book, body)) return conflict(id, book.version)     // 409 (optimistic locking)

        // ≈ Object.assign(book, req.body), minus the fields clients may never set
        bindData(book, body, [exclude: NEVER_BIND])

        // Ownership check #2, AFTER binding: the body may contain "author": <someone else's id>.
        if (!bookPolicy.canUpdate(currentUser, book)) {
            book.discard()     // tell Hibernate: forget these in-memory changes, never flush them
            return forbidden('You can only assign books to your own author profile')
        }

        // hasErrors() = binding errors ("price": "abc"); validate() = constraints. hasErrors() FIRST:
        // validate() clears the binding errors.
        if (book.hasErrors() || !book.validate()) return unprocessable(book.errors)

        // built-in save -> UPDATE books SET ..., version = version + 1 WHERE id = ? AND version = ?
        bookService.save(book)
        respond book                                                    // 200
    }

    /**
     * GET /api/books/:id/price?promo=STUDENT      (public)
     * -> {"bookId": 1, "listPrice": 9.99, "promo": "STUDENT", "discount": 2.00, "finalPrice": 7.99, ...}
     *
     * POLYMORPHISM: `discount` may be a PercentageDiscount, FixedAmountDiscount or NoDiscount -
     * this code doesn't know or care which. No if/else per promo code.
     */
    def price(Long id, String promo) {
        Book book = id ? bookService.get(id) : null
        if (book == null) return notFound()

        DiscountPolicy discount = discountCatalog.forCode(promo)       // no promo -> NoDiscount
        if (discount == null) {
            return badRequest("Unknown promo code '${promo}'. Available: ${discountCatalog.codes.sort().join(', ')}".toString())
        }

        Money listPrice = Money.of(book.price)
        Money off = discount.discountFor(listPrice)                     // <- the polymorphic call
        Money finalPrice = listPrice - off                              // operator overloading -> minus()

        respond([bookId     : book.id,
                 listPrice  : listPrice.amount,
                 promo      : discount.code,
                 description: discount.description,
                 discount   : off.amount,
                 finalPrice : finalPrice.amount])
    }

    /**
     * DELETE /api/books/:id   (ADMIN only - enforced by AuthInterceptor)
     */
    def delete(Long id) {
        // built-in delete -> SELECT ... WHERE id = ?, then DELETE FROM books WHERE id = ? AND version = ?
        Book deleted = id ? bookService.delete(id) : null
        if (deleted == null) return notFound()                          // 404
        render status: NO_CONTENT                                       // 204 (≈ res.status(204).end())
    }
}
