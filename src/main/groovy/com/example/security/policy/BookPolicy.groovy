package com.example.security.policy

import com.example.Book
import com.example.security.AuthenticatedUser

/**
 * A book belongs to the user whose account is linked to the book's author:
 *     book.author.user.id == caller's id
 *
 * INHERITANCE: canCreate/canUpdate/isStaff come from OwnershipPolicy unchanged;
 * this class only adds the missing piece.
 */
class BookPolicy extends OwnershipPolicy<Book> {

    @Override
    protected boolean isOwner(AuthenticatedUser user, Book book) {
        // `?.` = safe navigation (same as JS optional chaining): no author or no linked account -> null -> false.
        // Reading .id on a lazy proxy doesn't hit the DB (the proxy already knows its id).
        user != null && book?.author?.user?.id == user.id
    }
}
