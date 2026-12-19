package com.example.security

/**
 * The roles a user can have, from least to most powerful.
 *
 * src/main/groovy = plain Groovy/Java classes that are NOT Grails artefacts
 * (not a controller/service/domain) - no conventions, no injection, just code.
 *
 * ≈ TypeScript:  enum Role { READER, EDITOR, ADMIN }
 *
 * Hierarchy: ADMIN can do everything EDITOR can, EDITOR everything READER can.
 */
enum Role {

    READER,   // can read (and later: own-books rules for authors)
    EDITOR,   // can create/update books and authors
    ADMIN     // can also delete

    /**
     * Does this role grant at least the `required` role?
     *   ADMIN.includes(EDITOR) == true,  READER.includes(EDITOR) == false
     *
     * Relies on declaration order: ordinal() is 0, 1, 2 for READER, EDITOR, ADMIN.
     * The rule lives INSIDE the enum, so callers never compare ordinals themselves.
     */
    boolean includes(Role required) {
        this.ordinal() >= required.ordinal()
    }
}
