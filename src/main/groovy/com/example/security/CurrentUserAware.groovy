package com.example.security

/**
 * Gives any controller a `currentUser` property: the caller AuthInterceptor verified (or null).
 *
 * A TRAIT = a reusable chunk of methods you mix into a class (`implements CurrentUserAware`).
 * Unlike an interface it can contain code; unlike a base class, a class can use many traits.
 * ≈ a JS mixin:  Object.assign(BookController.prototype, currentUserMixin)
 * (Grails itself uses traits everywhere: every controller silently gets the `Controller` trait,
 * which is where render/respond/request come from.)
 */
trait CurrentUserAware {

    /** In the controller: `currentUser` (Groovy turns property access into this getter call). */
    AuthenticatedUser getCurrentUser() {
        // `request` is resolved at runtime on the class using the trait (the controller has one)
        request.getAttribute(AuthInterceptor.CURRENT_USER) as AuthenticatedUser
    }
}
