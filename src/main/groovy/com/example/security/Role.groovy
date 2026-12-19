package com.example.security

/**
 * The roles a user can have, from least to most powerful.
 *
 * src/main/groovy = plain Groovy/Java classes that are NOT Grails artefacts
 * (not a controller/service/domain) - no conventions, no injection, just code.
 *
 * ≈ TypeScript:  enum Role { READER, AUTHOR, EDITOR, ADMIN }
 *
 * Hierarchy: each role can do everything the roles before it can.
 *
 * Inserting AUTHOR in the middle changed every ordinal() after it - harmless, because the users table
 * stores the NAME ('EDITOR'), not the number (User.mapping: role enumType: 'string').
 * With ordinal storage, every existing EDITOR would silently have become an AUTHOR.
 */
enum Role {

    READER,   // can read
    AUTHOR,   // can create/update ONLY their own books and author profile (see BookPolicy / AuthorPolicy)
    EDITOR,   // can create/update any book or author
    ADMIN     // can also delete

    /**
     * Does this role grant at least the `required` role?
     *   ADMIN.includes(EDITOR) == true,  READER.includes(EDITOR) == false
     *
     * Relies on declaration order: ordinal() is 0, 1, 2, 3 for READER, AUTHOR, EDITOR, ADMIN.
     * The rule lives INSIDE the enum, so callers never compare ordinals themselves.
     */
    boolean includes(Role required) {
        this.ordinal() >= required.ordinal()
    }
}
