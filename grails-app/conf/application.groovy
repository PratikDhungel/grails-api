// Groovy-based config. Grails merges this with application.yml at startup.
// It's needed for settings that are CODE (closures), which YAML can't express.

// Default mapping applied to EVERY domain class (each class can still override it in its own `static mapping`).
grails.gorm.default.mapping = {
    // 'identity' = let Postgres generate the id on INSERT (a bigserial column).
    // Each table gets ITS OWN sequence (authors_id_seq, books_id_seq, ...)
    // instead of GORM's default single shared `hibernate_sequence`.
    id generator: 'identity'
}
