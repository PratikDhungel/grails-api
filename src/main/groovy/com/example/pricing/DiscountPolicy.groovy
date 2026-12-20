package com.example.pricing

/**
 * A promotion: "given a list price, how much do we take off?"
 *
 * The STRATEGY pattern: each promotion is an object with the same method, and the caller picks
 * one at runtime (from ?promo=...) instead of writing:
 *
 *   if (promo == 'STUDENT')      discount = price * 0.20
 *   else if (promo == 'SAVE5')   discount = min(5, price)
 *   else if ...                  // grows forever, and every new promo edits this code
 *
 * With the interface, a new promotion = a NEW class (or a new instance), no existing code edited.
 * That's the OPEN/CLOSED principle: open for extension, closed for modification.
 *
 * ≈ TypeScript:
 *   interface DiscountPolicy { code: string; description: string; discountFor(price: Money): Money }
 */
interface DiscountPolicy {

    /** e.g. 'STUDENT' - what clients send as ?promo= */
    String getCode()

    /** Human-readable, e.g. '20% off for students' */
    String getDescription()

    /** The amount to subtract. Must never exceed listPrice (the final price can't go below zero). */
    Money discountFor(Money listPrice)
}
