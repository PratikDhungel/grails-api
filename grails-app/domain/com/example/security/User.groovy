package com.example.security

/**
 * An account that can log in to the API.
 *
 * Security rules baked into this class:
 *   - we store a password HASH, never the password itself
 *   - the hash is never rendered in JSON (there's no user template exposing it)
 */
class User {

    String username
    // BCrypt hash, e.g. "$2a$10$N9qo8uLOickgx2ZMRZoMye...". Set ONLY via PasswordService.hash(...)
    String passwordHash
    Role role = Role.READER        // enum -> stored as a varchar column ('READER', 'EDITOR', 'ADMIN')
    boolean enabled = true         // lets an admin block an account without deleting it

    Date dateCreated
    Date lastUpdated

    static constraints = {
        username blank: false, unique: true, maxSize: 50, matches: /[a-zA-Z0-9._-]+/
        passwordHash blank: false
    }

    static mapping = {
        // "user" is a RESERVED WORD in PostgreSQL (SELECT * FROM user fails / means something else),
        // so the table must be named differently.
        table 'users'
        // store the enum by NAME ('ADMIN'), not by position (2): reordering the enum later
        // would otherwise silently change everyone's role. (This is GORM's default - made explicit here.)
        role enumType: 'string'
    }

    String toString() { username }   // never include the hash in toString (it ends up in logs)
}
