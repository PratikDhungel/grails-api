package com.example.security

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder

/**
 * Hashes and checks passwords. The ONLY place in the app that knows we use BCrypt
 * (switching algorithms later = change this one class).
 *
 * Why BCrypt and not SHA-256/MD5?
 *   - It's deliberately SLOW (cost factor 10 = 2^10 rounds, ~50-100 ms) -> brute-forcing stolen hashes is expensive.
 *   - It adds a random SALT per password -> same password, different hash; precomputed "rainbow tables" are useless.
 *   - The salt and cost are stored INSIDE the hash string, so verifying needs no extra columns:
 *       $2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy
 *        │   │  └ 22 chars salt + 31 chars hash
 *        │   └ cost (2^10 rounds)
 *        └ algorithm version
 *
 * Node equivalent: the `bcrypt` npm package -> bcrypt.hash(pw, 10) / bcrypt.compare(pw, hash)
 */
class PasswordService {

    // One encoder for the whole app: it's thread-safe, and services are singletons.
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(10)

    // A real BCrypt hash of a random value, used when the username doesn't exist (see matches()).
    private final String dummyHash = encoder.encode(UUID.randomUUID().toString())

    /** Plain password -> BCrypt hash (a new random salt every call). ≈ bcrypt.hash(raw, 10) */
    String hash(String rawPassword) {
        encoder.encode(rawPassword)
    }

    /**
     * Does this plain password match the stored hash? ≈ bcrypt.compare(raw, hash)
     * (Re-hashes `raw` with the salt taken from `hash` and compares - in constant time,
     * so response timing doesn't leak how many characters matched.)
     */
    boolean matches(String rawPassword, String hash) {
        if (hash == null) {
            // Unknown username: STILL do a full BCrypt check (against a dummy hash) and return false.
            // Otherwise "unknown user" answers in ~1 ms and "wrong password" in ~80 ms, and an attacker
            // can tell which usernames exist just by timing the responses (user enumeration).
            encoder.matches(rawPassword ?: '', dummyHash)
            return false
        }
        rawPassword && encoder.matches(rawPassword, hash)
    }
}
