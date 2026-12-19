package com.example

import grails.gorm.services.Service

/**
 * A GORM *Data Service*: you only declare method signatures - GORM writes the implementation
 * ($AuthorServiceImplementation) at COMPILE time, based on the method name, parameters and return type.
 *
 * ≈ the client Prisma generates for you:
 *     get(id)            ≈ prisma.author.findUnique({ where: { id } })
 *     list(max: 10)      ≈ prisma.author.findMany({ take: 10 })
 *     findByEmail(email) ≈ prisma.author.findFirst({ where: { email } })
 *
 * @Service(Author) = "this data service is for the Author domain class".
 * It's registered as a Spring bean named `authorService` (class name, first letter lowercased),
 * so any controller/service declaring `AuthorService authorService` gets it injected.
 *
 * Every method is transactional automatically (reads run as read-only transactions).
 */
@Service(Author)
interface AuthorService {

    // =====================================================================================
    // BUILT-IN GORM OPERATIONS
    // Reserved names GORM already knows -> delegate to Author's standard methods
    // (Author.get, Author.list, ...). The name must match exactly; the query is fixed.
    // =====================================================================================

    // -> Author.get(id)      SELECT ... FROM authors WHERE id = ?
    Author get(Serializable id)

    // -> Author.list(args)   SELECT ... FROM authors [ORDER BY ..] LIMIT ? OFFSET ?
    //    args: [max: 10, offset: 0, sort: 'name', order: 'asc']
    List<Author> list(Map args)

    // -> Author.count()      SELECT count(*) FROM authors
    Long count()

    // -> author.save()       validate constraints (incl. a SELECT for unique email), then INSERT/UPDATE authors
    //    throws ValidationException if invalid
    Author save(Author author)

    // -> Author.get(id)?.delete()   DELETE FROM books WHERE id = ? for each of their books (cascade via belongsTo),
    //                               then DELETE FROM authors WHERE id = ?
    //    Returns the deleted author, or null if no such id (same as BookService.delete).
    Author delete(Serializable id)

    // =====================================================================================
    // DYNAMIC FINDERS (our own queries)
    // WE define the query through the method name: [findBy|findAllBy|countBy] + Property + [Comparator].
    // GORM parses the name. Property names are checked at compile time (a typo = build error).
    // =====================================================================================

    // findBy + Email  (findBy = first match only)  -> SELECT ... FROM authors WHERE email = ? LIMIT 1
    Author findByEmail(String email)
}
