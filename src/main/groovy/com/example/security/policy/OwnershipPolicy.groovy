package com.example.security.policy

import com.example.security.AuthenticatedUser
import com.example.security.Role

/**
 * Shared rule for records that have an "owner":
 *     staff (EDITOR or higher) may change anything,  everyone else only what they own.
 *
 * ABSTRACT class = a half-finished class: it implements the shared logic, but leaves one step
 * (isOwner) for subclasses to fill in. You can't `new OwnershipPolicy()` - only its subclasses.
 * This shape is called the TEMPLATE METHOD pattern: the base class fixes the algorithm,
 * subclasses supply one piece of it.
 *
 * JS equivalent:
 *   class OwnershipPolicy {
 *     canUpdate(user, r) { return this.isStaff(user) || this.isOwner(user, r) }
 *     isOwner(user, r) { throw new Error('subclass must implement') }   // JS has no `abstract`
 *   }
 *   class BookPolicy extends OwnershipPolicy { isOwner(user, book) { ... } }
 *
 * Java/Groovy check it at COMPILE time: a subclass that forgets isOwner() doesn't compile.
 */
abstract class OwnershipPolicy<T> implements Policy<T> {

    @Override
    boolean canCreate(AuthenticatedUser user, T resource) {
        isStaff(user) || isOwner(user, resource)
    }

    @Override
    boolean canUpdate(AuthenticatedUser user, T resource) {
        isStaff(user) || isOwner(user, resource)
    }

    /** protected = for this class and its subclasses only (not for controllers). */
    protected boolean isStaff(AuthenticatedUser user) {
        user != null && user.hasRole(Role.EDITOR)
    }

    /** The one piece each subclass must provide: does `user` own `resource`? */
    protected abstract boolean isOwner(AuthenticatedUser user, T resource)
}
