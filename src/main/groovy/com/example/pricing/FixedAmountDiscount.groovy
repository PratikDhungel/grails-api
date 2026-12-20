package com.example.pricing

/**
 * "A fixed amount off", e.g. SAVE5 = 5.00 off - but never more than the price itself.
 */
class FixedAmountDiscount implements DiscountPolicy {

    final String code
    final String description
    private final Money amount

    FixedAmountDiscount(String code, String description, Money amount) {
        this.code = code
        this.description = description
        this.amount = amount
    }

    @Override
    Money discountFor(Money listPrice) {
        // a 3.00 book with SAVE5 -> 3.00 off (free), not 5.00 off (which would be a negative price)
        // `[a, b].min()` uses Money.compareTo (Comparable)
        [amount, listPrice].min()
    }
}
