package com.example.pricing

/**
 * "X% off". One class, many promotions: STUDENT (20%), BLACKFRIDAY (50%)... are just
 * different INSTANCES with different constructor arguments (see resources.groovy).
 */
class PercentageDiscount implements DiscountPolicy {

    // `final` properties: Groovy generates a getter but NO setter, and they must be set in the
    // constructor. Satisfies the interface's getCode()/getDescription().
    final String code
    final String description
    private final BigDecimal percent

    PercentageDiscount(String code, String description, BigDecimal percent) {
        // validate once, at creation -> every PercentageDiscount that exists is valid (encapsulation)
        if (percent <= 0 || percent > 100) throw new IllegalArgumentException("percent must be in (0, 100]: ${percent}")
        this.code = code
        this.description = description
        this.percent = percent
    }

    @Override
    Money discountFor(Money listPrice) {
        listPrice * (percent / 100)         // operator overloading -> listPrice.multiply(0.20)
    }
}
