package com.example

/**
 * Prisma equivalent:
 *   model Book {
 *     id            Int      @id @default(autoincrement())
 *     title         String
 *     isbn          String   @unique
 *     price         Decimal  @db.Decimal(10, 2)
 *     publishedYear Int?
 *     author        Author   @relation(fields: [authorId], references: [id], onDelete: Cascade)
 *     authorId      Int
 *     ...
 *   }
 */
class Book {

    String title
    String isbn
    BigDecimal price          // BigDecimal for money - never Float/Double (rounding errors)
    Integer publishedYear     // Integer (object) rather than int (primitive) so it can be null

    Date dateCreated
    Date lastUpdated

    // Many-to-one back to Author -> creates the author_id foreign key column on the books table.
    // Declared explicitly so compile-time tools (e.g. Data Service finders like findAllByAuthor) can see it.
    Author author

    // `belongsTo` adds ownership: "Author OWNS Book" -> deleting an Author cascades the delete to its books.
    static belongsTo = [author: Author]

    static constraints = {
        title         blank: false, maxSize: 255
        isbn          blank: false, unique: true, matches: /[0-9-]{10,17}/
        price         min: 0.0, scale: 2
        publishedYear nullable: true, min: 1450, max: 2100
    }

    static mapping = {
        table 'books'
        price  sqlType: 'numeric(10,2)'
        author index: 'idx_books_author_id'   // we'll often query "books by author" -> index the FK
    }

    String toString() { title }
}
