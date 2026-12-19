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

        get "/api/authors"(controller: 'author', action: 'index')
        get "/api/authors/$id"(controller: 'author', action: 'show')
        post "/api/authors"(controller: 'author', action: 'save')
        put "/api/authors/$id"(controller: 'author', action: 'update')
        delete "/api/authors/$id"(controller: 'author', action: 'delete')
        // nested resources: $authorId instead of $id, so the action's parameter name says what it is
        get "/api/authors/$authorId/books"(controller: 'author', action: 'books')
        get "/api/authors/$authorId/summary"(controller: 'author', action: 'summary')

        // ---- Generated defaults: generic routes for ANY controller ----------------------------
        // e.g. GET /book/1 -> BookController.show(1). We'll replace these with explicit routes later.
        delete "/$controller/$id(.$format)?"(action:"delete")
        get "/$controller(.$format)?"(action:"index")
        get "/$controller/$id(.$format)?"(action:"show")
        post "/$controller(.$format)?"(action:"save")
        put "/$controller/$id(.$format)?"(action:"update")
        patch "/$controller/$id(.$format)?"(action:"patch")
        "/"(controller: 'application', action:'index')
        "500"(view:'/error')
        "404"(view:'/notFound')

    }
}
