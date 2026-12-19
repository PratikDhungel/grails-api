package com.example.security.policy

import com.example.security.AuthenticatedUser

/**
 * "May this user do X to this record?" - one implementation per kind of record.
 *
 * An INTERFACE = a contract with no code: "anything that is a Policy can answer these questions".
 * Controllers depend on THIS type, not on BookPolicy/AuthorPolicy, so they don't care how the
 * answer is computed (ABSTRACTION), and the right rules run depending on the actual object
 * behind the variable (POLYMORPHISM).
 *
 * <T> = a generic type parameter, exactly like TypeScript:
 *   interface Policy<T> {
 *     canCreate(user: AuthenticatedUser, resource: T): boolean
 *     canUpdate(user: AuthenticatedUser, resource: T): boolean
 *   }
 *
 * Why not just roles? The interceptor answers "may an AUTHOR send PUT /api/books/1 at all?".
 * Only after loading book 1 can we answer "is book 1 THEIRS?" - that's what policies are for.
 * (Delete stays role-only: ADMIN, enforced by AuthInterceptor.)
 */
interface Policy<T> {

    boolean canCreate(AuthenticatedUser user, T resource)

    boolean canUpdate(AuthenticatedUser user, T resource)
}
