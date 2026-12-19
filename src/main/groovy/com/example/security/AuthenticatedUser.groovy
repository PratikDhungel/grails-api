package com.example.security

import groovy.transform.Immutable

/**
 * Who is making the current request - built from a VERIFIED token, not loaded from the DB.
 *
 * @Immutable: Groovy generates a constructor, getters, equals/hashCode/toString, and makes every
 * field final - once created it can never change (≈ Object.freeze({ id, username, role }) in JS).
 * Good for identity data that's passed around a request: nothing can accidentally modify it.
 */
@Immutable
class AuthenticatedUser {
    Long id
    String username
    Role role

    /** Does this user's role grant at least `required`? (delegates to the rule inside Role) */
    boolean hasRole(Role required) {
        role.includes(required)
    }
}
