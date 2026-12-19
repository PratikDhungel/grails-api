package com.example.security

import com.nimbusds.jose.JOSEException
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.MACSigner
import com.nimbusds.jose.crypto.MACVerifier
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import grails.config.Config
import grails.core.support.GrailsConfigurationAware

import java.text.ParseException

/**
 * Creates and verifies JWTs (JSON Web Tokens).
 *
 * A JWT is three base64url parts joined by dots:   HEADER.PAYLOAD.SIGNATURE
 *   header    {"alg":"HS256"}                              - how it's signed
 *   payload   {"sub":"2","username":"editor","role":...}   - the "claims" (NOT encrypted - anyone can read them!)
 *   signature HMAC-SHA256(header + "." + payload, secret)  - proves WE issued it and nobody changed it
 *
 * Changing one character of the payload (e.g. "role":"READER" -> "ADMIN") breaks the signature,
 * and only someone with the secret can produce a valid one.
 *
 * Node equivalent (`jsonwebtoken` package):
 *   jwt.sign({ sub, username, role }, secret, { algorithm: 'HS256', expiresIn: '60m', issuer })
 *   jwt.verify(token, secret, { algorithms: ['HS256'], issuer })
 *
 * GrailsConfigurationAware: Grails calls setConfiguration(...) at startup with application.yml's values
 * (an interface = a contract: "implement this method and Grails will call it").
 */
class TokenService implements GrailsConfigurationAware {

    private static final String ISSUER = 'bookstore-api'

    private byte[] secret
    private int expiresInMinutes

    @Override
    void setConfiguration(Config config) {
        secret = config.getRequiredProperty('app.jwt.secret').getBytes('UTF-8')
        expiresInMinutes = config.getProperty('app.jwt.expiresInMinutes', Integer, 60)
        if (secret.length < 32) {
            // fail at STARTUP rather than on the first login
            throw new IllegalStateException('app.jwt.secret must be at least 32 bytes for HS256')
        }
    }

    int getExpiresInSeconds() { expiresInMinutes * 60 }

    /** User -> signed token string "eyJ...eyJ...sig" */
    String createToken(User user) {
        Date now = new Date()
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(user.id.toString())          // "sub": who the token is about
                .issuer(ISSUER)                       // "iss": who issued it
                .claim('username', user.username)     // custom claims - readable by anyone, so no secrets here
                .claim('role', user.role.name())
                .issueTime(now)                       // "iat"
                .expirationTime(new Date(now.time + expiresInSeconds * 1000L))   // "exp"
                .jwtID(UUID.randomUUID().toString())  // "jti": unique id (useful for revocation lists)
                .build()

        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims)
        jwt.sign(new MACSigner(secret))
        jwt.serialize()
    }

    /**
     * Token string -> who it belongs to, or null if it is malformed, tampered with, expired or not ours.
     * Returning null (instead of throwing) lets callers simply answer 401.
     */
    AuthenticatedUser verify(String token) {
        if (!token) return null
        try {
            SignedJWT jwt = SignedJWT.parse(token)

            // Only accept the algorithm WE use. Classic attack: a token with "alg":"none" (no signature)
            // or a different algorithm, hoping a careless verifier accepts it.
            if (jwt.header.algorithm != JWSAlgorithm.HS256) return null
            if (!jwt.verify(new MACVerifier(secret))) return null            // signature check

            JWTClaimsSet claims = jwt.JWTClaimsSet
            if (claims.issuer != ISSUER) return null
            if (claims.expirationTime == null || claims.expirationTime.before(new Date())) return null   // expired

            new AuthenticatedUser(
                    id: claims.subject as Long,
                    username: claims.getStringClaim('username'),
                    role: Role.valueOf(claims.getStringClaim('role'))
            )
        } catch (ParseException | JOSEException | IllegalArgumentException ignored) {
            null   // not a JWT at all / bad signature format / unknown role name
        }
    }
}
