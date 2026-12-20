package com.example.pricing

import groovy.transform.EqualsAndHashCode

import java.math.RoundingMode

/**
 * An amount of money that is ALWAYS valid: never null, never negative, always exactly 2 decimals.
 *
 * ENCAPSULATION in its purest form - the rules live inside the class, so an invalid Money
 * simply cannot exist anywhere in the app:
 *   - the field is private and final          -> nobody can change it after creation (immutable)
 *   - the constructor is private              -> the only way in is Money.of(...), which validates
 *   - every operation returns a NEW Money     -> like JS strings: "a".toUpperCase() doesn't change "a"
 *
 * A "VALUE OBJECT": two Money(9.99) are equal because their VALUE is equal (@EqualsAndHashCode),
 * not because they're the same object - like comparing numbers, not object references.
 *
 * Why not just BigDecimal everywhere? Nothing stops a BigDecimal from being -3.14159.
 * And never double/float for money: 0.1 + 0.2 == 0.30000000000000004 (same in JS!).
 *
 * JS equivalent:
 *   class Money {
 *     #amount
 *     static of(v) { if (v < 0) throw ...; return new Money(Math.round(v * 100) / 100) }
 *     minus(o) { return Money.of(this.#amount - o.#amount) }   // returns a NEW object
 *   }
 */
@EqualsAndHashCode(includeFields = true)   // includeFields: `amount` is a private FIELD, not a property (see below)
final class Money implements Comparable<Money> {
//  └ final class: can't be extended - a subclass could break the rules (e.g. make it mutable)

    static final Money ZERO = new Money(BigDecimal.ZERO)

    // Groovy terminology: `BigDecimal amount` (no modifier) = a PROPERTY -> Groovy generates getAmount()/setAmount().
    // `private final BigDecimal amount` = a plain FIELD: no generated accessors; we write the getter ourselves
    // (below) and there is no setter at all.
    private final BigDecimal amount

    /** private: callers must go through of(), so validation can't be skipped. */
    private Money(BigDecimal amount) {
        this.amount = amount.setScale(2, RoundingMode.HALF_UP)   // 9.999 -> 10.00, 9.994 -> 9.99
    }

    /**
     * STATIC FACTORY METHOD - the public way to create a Money (≈ Money.of(9.99) instead of `new`).
     * Unlike a constructor it has a name, can validate first, and could return a cached instance.
     */
    static Money of(Number value) {
        if (value == null) throw new IllegalArgumentException('amount is required')
        // via toString(): new BigDecimal(0.1 as double) would be 0.1000000000000000055511...
        BigDecimal amount = new BigDecimal(value.toString())
        if (amount < 0) throw new IllegalArgumentException("Money can't be negative: ${amount}")
        new Money(amount)
    }

    /** Read-only access (a getter, no setter). */
    BigDecimal getAmount() { amount }

    // ---- OPERATOR OVERLOADING ----------------------------------------------------------------
    // Groovy maps operators to method names:  a + b -> a.plus(b),  a - b -> a.minus(b),  a * b -> a.multiply(b)
    // So `price - discount` works on Money objects. (JS has no operator overloading.)

    Money plus(Money other)  { of(amount + other.amount) }

    /** Throws if the result would be negative - the class protects its own rule. */
    Money minus(Money other) { of(amount - other.amount) }

    Money multiply(BigDecimal factor) { of(amount * factor) }   // `*` -> multiply (NOT times: that is the 3.times { } loop)

    /** Comparable -> enables <, >, min(), max(), sorting:  discount > price  calls compareTo. */
    @Override
    int compareTo(Money other) { amount <=> other.amount }

    @Override
    String toString() { amount.toPlainString() }
}
