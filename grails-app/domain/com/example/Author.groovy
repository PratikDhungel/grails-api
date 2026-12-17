package com.example

/**
 * A domain class = a database table (GORM / Hibernate).
 * Any class inside grails-app/domain is picked up automatically - no registration needed.
 *
 * Prisma equivalent:
 *   model Author {
 *     id          Int      @id @default(autoincrement())
 *     name        String
 *     email       String   @unique
 *     books       Book[]
 *     dateCreated DateTime @default(now())
 *     lastUpdated DateTime @updatedAt
 *   }
 */
class Author {

    // Each typed property becomes a column. `id` and `version` columns are added automatically.
    String name
    String email

    // Special names: GORM fills these in on insert/update ("auto-timestamping").
    Date dateCreated
    Date lastUpdated

    // One-to-many: an Author has many Books. GORM adds a `books` collection (a Set) to Author.
    // The foreign key lives on the book table (book.author_id), not here.
    static hasMany = [books: Book]

    // Validation rules - checked on save()/validate(), BEFORE any SQL runs.
    // Properties are required (nullable: false) by default.
    // ≈ a Zod/Joi schema, but attached to the model itself.
    static constraints = {
        name  blank: false, maxSize: 100
        email blank: false, email: true, unique: true
    }

    // How the class maps to the database (table/column names, indexes, fetching...).
    static mapping = {
        table 'authors'
        books sort: 'title'          // default order when you access author.books
    }

    String toString() { name }
}
