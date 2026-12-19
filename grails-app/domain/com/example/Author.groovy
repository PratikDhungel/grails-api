package com.example

import com.example.security.User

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

    // The login account that IS this author (optional: most authors have no account).
    // Many-to-one -> an authors.user_id column referencing users.id. Used by AuthorPolicy/BookPolicy
    // to decide "is this the caller's own author profile / own book?".
    User user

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
        // nullable: optional.  unique: one author profile per account.
        // bindable: false -> data binding (new Author(json), bindData) NEVER sets it, even if the JSON
        // contains "user": 3. Protection against MASS ASSIGNMENT: otherwise an editor could
        // POST {"name": "...", "user": 1} and attach the admin's account to an author.
        // Only server code (BootStrap, an admin endpoint) can set it, with a plain assignment.
        user nullable: true, unique: true, bindable: false
    }

    // How the class maps to the database (table/column names, indexes, fetching...).
    static mapping = {
        table 'authors'
        books sort: 'title'          // default order when you access author.books
    }

    String toString() { name }
}
