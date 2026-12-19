package com.example

import grails.gorm.services.Service

/**
 * GORM Data Service for Book - see AuthorService for how these work.
 * Bean name: `bookService`.
 *
 * We only declare signatures; GORM generates the implementation ($BookServiceImplementation) at compile time.
 * Every method runs in a transaction (reads are read-only).
 */
@Service(Book)
interface BookService {

    // =====================================================================================
    // BUILT-IN GORM OPERATIONS
    // Reserved names GORM already knows -> delegate to Book's standard methods
    // (Book.get, Book.list, ...). The name must match exactly; the query is fixed.
    // =====================================================================================

    // -> Book.get(id)      SELECT ... FROM books WHERE id = ?
    Book get(Serializable id)

    // -> Book.list(args)   SELECT ... FROM books [ORDER BY ..] LIMIT ? OFFSET ?
    //    args: [max: 10, offset: 0, sort: 'title', order: 'asc']
    List<Book> list(Map args)

    // -> Book.count()      SELECT count(*) FROM books
    Long count()

    // -> book.save()       validate constraints, then INSERT INTO books ... (or UPDATE if it has an id)
    //    throws ValidationException if invalid
    Book save(Book book)

    // -> Book.get(id)?.delete()   SELECT by id, then DELETE FROM books WHERE id = ?
    //    Return type Book (instead of void): GORM returns the deleted book, or null if no such id
    //    -> the caller can tell "deleted" from "not found" with one call.
    Book delete(Serializable id)

    // =====================================================================================
    // DYNAMIC FINDERS (our own queries)
    // WE define the query through the method name: [findBy|findAllBy|countBy] + Property + [Comparator].
    // GORM parses the name. Property names are checked at compile time (a typo = build error).
    // =====================================================================================

    // findAllBy + Author                -> SELECT ... FROM books WHERE author_id = ?
    List<Book> findAllByAuthor(Author author)

    // findAllBy + Price + LessThanEquals -> SELECT ... FROM books WHERE price <= ?
    List<Book> findAllByPriceLessThanEquals(BigDecimal maxPrice)
}
