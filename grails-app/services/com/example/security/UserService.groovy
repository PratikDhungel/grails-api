package com.example.security

import grails.gorm.services.Service

/**
 * GORM Data Service for User (same idea as AuthorService / BookService).
 * Bean name: `userService`.
 */
@Service(User)
interface UserService {

    // =====================================================================================
    // BUILT-IN GORM OPERATIONS
    // =====================================================================================

    // -> User.get(id)     SELECT ... FROM users WHERE id = ?
    User get(Serializable id)

    // -> User.count()     SELECT count(*) FROM users
    Long count()

    // -> user.save()      validate (incl. unique username SELECT), then INSERT/UPDATE users
    User save(User user)

    // =====================================================================================
    // DYNAMIC FINDERS
    // =====================================================================================

    // findBy + Username -> SELECT ... FROM users WHERE username = ? LIMIT 1   (used by login)
    User findByUsername(String username)
}
