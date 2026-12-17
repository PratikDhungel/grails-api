package com.example

import grails.gorm.services.Service

/**
 * A GORM *Data Service*: you only declare method signatures - GORM writes the implementation
 * at COMPILE time, based on the method name, parameters and return type.
 *
 * ≈ the client Prisma generates for you:
 *     get(id)            ≈ prisma.author.findUnique({ where: { id } })
 *     list(max: 10)      ≈ prisma.author.findMany({ take: 10 })
 *     findByEmail(email) ≈ prisma.author.findUnique({ where: { email } })
 *
 * @Service(Author) = "this data service is for the Author domain class".
 * It's registered as a Spring bean named `authorService` (class name, first letter lowercased),
 * so any controller/service declaring `AuthorService authorService` gets it injected.
 *
 * Every method is transactional automatically (reads run as read-only transactions).
 */
@Service(Author)
interface AuthorService {

    Author get(Serializable id)

    List<Author> list(Map args)        // args = pagination/sorting: [max: 10, offset: 0, sort: 'name']

    Long count()

    Author findByEmail(String email)   // "findBy" + property name -> WHERE email = ?

    Author save(Author author)         // INSERT or UPDATE; throws ValidationException if constraints fail

    void delete(Serializable id)
}
