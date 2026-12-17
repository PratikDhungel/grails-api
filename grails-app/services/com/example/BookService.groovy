package com.example

import grails.gorm.services.Service

/**
 * GORM Data Service for Book - see AuthorService for how these work.
 * Bean name: `bookService`.
 */
@Service(Book)
interface BookService {

    Book get(Serializable id)

    List<Book> list(Map args)

    Long count()

    // Method name -> query, parsed at compile time:
    //   findAllBy + Author                     -> WHERE author_id = ?
    //   findAllBy + Price + LessThanEquals     -> WHERE price <= ?
    // A typo in a property name here is a COMPILE error, not a runtime surprise.
    List<Book> findAllByAuthor(Author author)

    List<Book> findAllByPriceLessThanEquals(BigDecimal maxPrice)

    Book save(Book book)

    void delete(Serializable id)
}
