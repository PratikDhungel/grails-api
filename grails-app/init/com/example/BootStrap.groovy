package com.example

import com.example.security.PasswordService
import com.example.security.Role
import com.example.security.User
import com.example.security.UserService
import grails.util.Environment
import grails.validation.ValidationException
import groovy.util.logging.Slf4j

/**
 * BootStrap runs ONCE at startup, after every Spring bean exists and is wired,
 * and before the app accepts HTTP requests. ≈ a seed script run at server start.
 */
@Slf4j
class BootStrap {

    // Injected by name, same as in a service.
    CatalogService catalogService
    AuthorService authorService
    BookService bookService
    UserService userService
    PasswordService passwordService

    def init = { servletContext ->
        log.info "[lifecycle] BootStrap.init - all beans are ready"

        if (Environment.current != Environment.DEVELOPMENT) {
            return     // seed data is for local development only
        }
        // Each seed checks its own table, so adding a new seed later doesn't depend on the others.
        seedUsers()
        seedCatalog()
        linkAuthorAccounts()
    }

    /**
     * Development accounts, one per role. Passwords are hashed with BCrypt before saving.
     * (Hard-coded dev passwords are fine for local seed data - never for real environments.)
     */
    private void seedUsers() {
        [
            [username: 'admin',  password: 'admin123',  role: Role.ADMIN],
            [username: 'editor', password: 'editor123', role: Role.EDITOR],
            [username: 'reader', password: 'reader123', role: Role.READER],
            [username: 'ursula', password: 'ursula123', role: Role.AUTHOR],   // linked to an Author below
        ].each { Map u ->
            // per-user check (not "table empty?"), so adding a user here later also works on an existing DB
            if (userService.findByUsername(u.username as String)) return    // `return` in a closure = `continue`
            userService.save(new User(
                username: u.username,
                passwordHash: passwordService.hash(u.password as String),   // never store the raw password
                role: u.role
            ))
            log.info "Created user '${u.username}' with role ${u.role}"
        }
    }

    private void seedCatalog() {
        if (authorService.count() > 0) return

        log.info "===== Seeding catalog ====="
        catalogService.createAuthorWithBooks(
            [name: 'Ursula K. Le Guin', email: 'ursula@example.com'],
            [
                [title: 'A Wizard of Earthsea', isbn: '978-0553383041', price: 9.99, publishedYear: 1968],
                [title: 'The Left Hand of Darkness', isbn: '978-0441478125', price: 12.50, publishedYear: 1969],
            ]
        )
        catalogService.createAuthorWithBooks(
            [name: 'Ted Chiang', email: 'ted@example.com'],
            [[title: 'Exhalation', isbn: '978-1101947883', price: 15.00, publishedYear: 2019]]
        )

        // ---- DEMO: a transaction that fails halfway and rolls back -----------------------
        // The author is valid and gets INSERTed, then the 2nd book fails validation
        // (negative price, malformed ISBN). Expect: ROLLBACK, and NO 'Bad Example' author in the DB.
        log.info "===== Rollback demo ====="
        try {
            catalogService.createAuthorWithBooks(
                [name: 'Bad Example', email: 'bad@example.com'],
                [
                    [title: 'Valid Book', isbn: '978-0000000001', price: 5.00],
                    [title: 'Invalid Book', isbn: 'nope', price: -1],
                ]
            )
        } catch (ValidationException e) {
            log.warn "Rollback demo failed as expected: ${e.errors.allErrors.size()} validation error(s) " +
                     "-> ${e.errors.fieldErrors*.field}"
        }

        log.info "===== Result: ${authorService.count()} authors, ${bookService.count()} books ====="
        log.info "Summary for author 1: ${catalogService.authorSummary(1L)}"
    }

    /** Link the 'ursula' account to the Ursula K. Le Guin author (only if not linked yet). */
    private void linkAuthorAccounts() {
        Author ursula = authorService.findByEmail('ursula@example.com')
        User account = userService.findByUsername('ursula')
        if (ursula && account && ursula.user == null) {
            ursula.user = account          // plain assignment works; only DATA BINDING is blocked (bindable: false)
            authorService.save(ursula)     // UPDATE authors SET user_id = ? ...
            log.info "Linked user 'ursula' to author '${ursula.name}'"
        }
    }

    def destroy = {
        log.info "[lifecycle] BootStrap.destroy - app shutting down"
    }
}
