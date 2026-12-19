package com.example.security

import static org.springframework.http.HttpStatus.UNAUTHORIZED

/**
 *   POST /api/login   {"username": "...", "password": "..."}  -> {"token": "eyJ...", ...}
 *   GET  /api/me      Authorization: Bearer <token>           -> who am I?
 */
class AuthController {

    static responseFormats = ['json']

    UserService userService
    PasswordService passwordService
    TokenService tokenService

    /**
     * POST /api/login
     * ≈ Express:
     *   const user = await prisma.user.findUnique({ where: { username } })
     *   if (!user || !(await bcrypt.compare(password, user.passwordHash))) return res.status(401)...
     *   res.json({ token: jwt.sign({...}, secret, { expiresIn: '60m' }) })
     */
    def login() {
        Map body = (request.JSON ?: [:]) as Map
        String username = body.username
        String password = body.password

        // dynamic finder -> SELECT ... FROM users WHERE username = ? LIMIT 1
        User user = username ? userService.findByUsername(username) : null

        // ONE check, ONE message for every failure (unknown user, wrong password, disabled account):
        // a different message per case would tell an attacker which usernames exist.
        // (passwordService.matches still runs BCrypt when user is null - same timing either way.)
        boolean passwordOk = passwordService.matches(password, user?.passwordHash)
        if (!user || !passwordOk || !user.enabled) {
            respond([error: 401, message: 'Invalid username or password'], status: UNAUTHORIZED)
            return
        }

        respond([
            token    : tokenService.createToken(user),
            tokenType: 'Bearer',                      // how to send it: "Authorization: Bearer <token>"
            expiresIn: tokenService.expiresInSeconds, // seconds until it stops working
            user     : [id: user.id, username: user.username, role: user.role.name()]
        ])
    }

    /**
     * GET /api/me
     * TEMPORARY: verifies the token BY HAND, to show each step.
     * In the next step (A3) an Interceptor does this for every request, and this action just reads the result.
     */
    def me() {
        // 1. read the header      "Authorization: Bearer eyJhbGciOi..."   (≈ req.headers.authorization)
        String header = request.getHeader('Authorization')
        // 2. strip the "Bearer " prefix
        String token = header?.startsWith('Bearer ') ? header.substring(7) : null
        // 3. verify signature + expiry + issuer -> who is it?
        AuthenticatedUser current = tokenService.verify(token)

        if (current == null) {
            respond([error: 401, message: 'Missing or invalid token'], status: UNAUTHORIZED)
            return
        }
        respond([id: current.id, username: current.username, role: current.role.name()])
    }
}
