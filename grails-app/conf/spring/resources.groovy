import com.example.security.policy.AuthorPolicy
import com.example.security.policy.BookPolicy

/**
 * Manual Spring bean registration.
 *
 * Services/controllers become beans automatically (Grails conventions). Classes in src/main/groovy
 * do NOT - if we want them injected, we register them here.
 *
 *   beanName(Class)  ->  one singleton instance, injectable by name:  `Policy<Book> bookPolicy`
 *
 * ≈ a hand-written container in Node:
 *   const container = { bookPolicy: new BookPolicy(), authorPolicy: new AuthorPolicy() }
 */
beans = {
    bookPolicy(BookPolicy)
    authorPolicy(AuthorPolicy)
}
