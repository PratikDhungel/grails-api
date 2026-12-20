package com.example

class UrlMappings {
    static mappings = {
        // ---- Our API routes (explicit, ≈ Express: router.get('/api/books', handler)) ----------
        post "/api/login"(controller: 'auth', action: 'login')
        get "/api/me"(controller: 'auth', action: 'me')

        get "/api/books"(controller: 'book', action: 'index')
        get "/api/books/$id"(controller: 'book', action: 'show')     // $id ≈ :id in Express
        post "/api/books"(controller: 'book', action: 'save')
        put "/api/books/$id"(controller: 'book', action: 'update')
        delete "/api/books/$id"(controller: 'book', action: 'delete')
        get "/api/books/$id/price"(controller: 'book', action: 'price')   // ?promo=STUDENT

        get "/api/authors"(controller: 'author', action: 'index')
        get "/api/authors/$id"(controller: 'author', action: 'show')
        post "/api/authors"(controller: 'author', action: 'save')
        put "/api/authors/$id"(controller: 'author', action: 'update')
        delete "/api/authors/$id"(controller: 'author', action: 'delete')
        // nested resources: $authorId instead of $id, so the action's parameter name says what it is
        get "/api/authors/$authorId/books"(controller: 'author', action: 'books')
        get "/api/authors/$authorId/summary"(controller: 'author', action: 'summary')

        // The generated generic routes (/$controller/$id -> e.g. DELETE /book/1) were REMOVED:
        // they reached the same controllers WITHOUT the /api prefix, so AuthInterceptor
        // (match uri '/api/**') would never run for them - an unauthenticated back door.
        // Rule: only explicitly listed routes exist.
        "/"(controller: 'application', action:'index')
        "500"(view:'/error')
        "404"(view:'/notFound')

    }
}
