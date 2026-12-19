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
     * AuthInterceptor already verified the token and rejected anonymous callers (401),
     * so here we just read its result (≈ req.user in Express).
     */
    def me() {
        AuthenticatedUser current = request.getAttribute(AuthInterceptor.CURRENT_USER) as AuthenticatedUser
        respond([id: current.id, username: current.username, role: current.role.name()])
    }
}
