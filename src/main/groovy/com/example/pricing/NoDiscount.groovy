package com.example.pricing

/**
 * "No promotion" - used when the request has no ?promo=.
 *
 * NULL OBJECT pattern: instead of `discount == null ? price : price - discount.discountFor(price)`
 * everywhere, "no discount" is a real DiscountPolicy that takes off 0.00. Callers never special-case it.
 *
 * @Singleton (Groovy): the GoF Singleton pattern, generated for us:
 *   private constructor + `static final NoDiscount instance` + access via NoDiscount.instance
 * Fine here: it has NO state and no dependencies, so the usual singleton downsides don't apply.
 */
@Singleton
class NoDiscount implements DiscountPolicy {

    @Override
    String getCode() { 'NONE' }

    @Override
    String getDescription() { 'No promotion' }

    @Override
    Money discountFor(Money listPrice) { Money.ZERO }
}
