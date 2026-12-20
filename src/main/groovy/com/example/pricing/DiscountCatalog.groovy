package com.example.pricing

/**
 * All available promotions, looked up by code. Registered as a bean in resources.groovy.
 *
 * Spring gives the constructor EVERY bean that implements DiscountPolicy (autowire = 'constructor'):
 * adding a promotion = registering one more bean - this class never changes (open/closed again).
 *
 * ≈ JS:
 *   const byCode = new Map(policies.map(p => [p.code, p]))
 *   const forCode = code => code ? byCode.get(code.toUpperCase()) : NO_DISCOUNT
 */
class DiscountCatalog {

    private final Map<String, DiscountPolicy> byCode

    DiscountCatalog(List<DiscountPolicy> policies) {
        // collectEntries ≈ Object.fromEntries(policies.map(p => [p.code, p])) ; asImmutable = Object.freeze
        byCode = policies.collectEntries { [(it.code.toUpperCase()): it] }.asImmutable()
    }

    /**
     * No code -> NoDiscount (null object).  Unknown code -> null (the controller answers 400).
     * The caller never knows which CLASS it gets back - only that it's a DiscountPolicy.
     */
    DiscountPolicy forCode(String code) {
        code ? byCode[code.toUpperCase()] : NoDiscount.instance
    }

    Set<String> getCodes() { byCode.keySet() }
}
