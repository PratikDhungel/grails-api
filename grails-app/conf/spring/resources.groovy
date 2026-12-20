import com.example.pricing.DiscountCatalog
import com.example.pricing.FixedAmountDiscount
import com.example.pricing.Money
import com.example.pricing.PercentageDiscount
import com.example.security.policy.AuthorPolicy
import com.example.security.policy.BookPolicy

/**
 * Manual Spring bean registration.
 *
 * Services/controllers become beans automatically (Grails conventions). Classes in src/main/groovy
 * do NOT - if we want them injected, we register them here.
 *
 *   beanName(Class)               ->  new Class()
 *   beanName(Class, arg1, arg2)   ->  new Class(arg1, arg2)      (constructor arguments)
 *
 * Each becomes ONE singleton instance, injectable by name:  `Policy<Book> bookPolicy`
 *
 * ≈ a hand-written container in Node:
 *   const container = { bookPolicy: new BookPolicy(), authorPolicy: new AuthorPolicy() }
 */
beans = {
    // ---- authorization policies (A4) ----
    bookPolicy(BookPolicy)
    authorPolicy(AuthorPolicy)

    // ---- promotions (B2): one bean per promo code ----
    // Same class, different data -> different promotions. A new promo = one new line here.
    studentDiscount(PercentageDiscount, 'STUDENT', '20% off for students', 20.0)
    blackFridayDiscount(PercentageDiscount, 'BLACKFRIDAY', '50% off everything', 50.0)
    save5Discount(FixedAmountDiscount, 'SAVE5', '5.00 off any book', Money.of(5))

    // autowire 'constructor': Spring sees DiscountCatalog(List<DiscountPolicy>) and passes
    // EVERY bean of type DiscountPolicy - the three above. (≈ "inject all implementations")
    discountCatalog(DiscountCatalog) { bean ->
        bean.autowire = 'constructor'
    }
}
