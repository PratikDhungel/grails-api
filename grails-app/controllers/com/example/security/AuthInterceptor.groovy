package com.example.security

import groovy.json.JsonOutput

/**
 * Runs BEFORE every /api/** action. Grails finds it by name (*Interceptor in grails-app/controllers).
 *
 * ≈ Express middleware:
 *   app.use('/api', (req, res, next) => {
 *     req.user = verify(req.headers.authorization)
 *     if (needsLogin && !req.user)       return res.status(401).json(...)
 *     if (!req.user.hasRole(required))   return res.status(403).json(...)
 *     next()
 *   })
 *
 * before() returning true  = next()            -> the controller action runs
 * before() returning false = stop here         -> we've already written the response
 *
 * 401 Unauthorized = "who are you?"        (no token / invalid / expired)  -> log in (again)
 * 403 Forbidden    = "I know who you are, and you may not do this"     -> logging in again won't help
 */
class AuthInterceptor {

    /** Key under which the verified caller is stored on the request (≈ req.user). */
    static final String CURRENT_USER = 'currentUser'

    TokenService tokenService

    AuthInterceptor() {
        match(uri: '/api/**')       // only our API; everything else is untouched
    }

    boolean before() {
        // 1. WHO: verify the token once, for every API request (even public ones - GETs can still
        //    know who's calling). null = anonymous.
        String authHeader = request.getHeader('Authorization')
        String token = authHeader?.startsWith('Bearer ') ? authHeader.substring(7) : null
        AuthenticatedUser current = tokenService.verify(token)
        request.setAttribute(CURRENT_USER, current)

        // 2. WHAT is required for this request?
        Role required = requiredRole(request.method, request.requestURI)
        if (required == null) return true                     // public endpoint

        // 3. Enforce: authentication (401) first, then authorization (403)
        if (current == null) {
            response.setHeader('WWW-Authenticate', 'Bearer')  // standard hint: "send a Bearer token"
            return deny(401, token ? 'Invalid or expired token' : 'Authentication required')
        }
        if (!current.hasRole(required)) {
            return deny(403, "Requires role ${required.name()} or higher".toString())
        }
        true
    }

    /**
     * The access rules in ONE place (≈ a route -> permission table).
     * null = public, READER = any logged-in user, EDITOR / ADMIN = that role or higher.
     */
    private static Role requiredRole(String method, String uri) {
        if (uri == '/api/login') return null                  // must be public, or nobody could log in
        if (uri == '/api/me')    return Role.READER           // any logged-in user
        switch (method) {
            case 'GET':    return null                        // browsing the catalog is public
            case 'POST':
            case 'PUT':    return Role.AUTHOR                 // create / edit - AUTHOR+ may TRY; the controller's
                                                              // policy then checks it's THEIR record (403 if not)
            case 'DELETE': return Role.ADMIN                  // delete
            default:       return Role.ADMIN                  // anything unexpected: be strict
        }
    }

    /** Write a JSON error and stop the chain (returning false = don't call next()). */
    private boolean deny(int status, String message) {
        render(status: status, contentType: 'application/json',
               text: JsonOutput.toJson([error: status, message: message]))
        false
    }
}
