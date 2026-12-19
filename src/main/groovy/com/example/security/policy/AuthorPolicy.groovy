package com.example.security.policy

import com.example.Author
import com.example.security.AuthenticatedUser

/**
 * An AUTHOR user may edit their own author profile, but NOT create new authors.
 */
class AuthorPolicy extends OwnershipPolicy<Author> {

    /**
     * OVERRIDING: replaces the inherited canCreate with a stricter rule.
     * Code calling policy.canCreate(...) through the Policy type gets THIS version for authors
     * and the inherited one for books - decided at runtime by the real object (polymorphism).
     */
    @Override
    boolean canCreate(AuthenticatedUser user, Author author) {
        isStaff(user)       // only EDITOR+; an AUTHOR account can't create more author profiles
    }

    @Override
    protected boolean isOwner(AuthenticatedUser user, Author author) {
        user != null && author?.user?.id == user.id
    }
}
