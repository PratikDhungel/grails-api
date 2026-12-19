package com.example

class UrlMappings {
    static mappings = {
        // ---- Our API routes (explicit, ≈ Express: router.get('/api/books', handler)) ----------
        get "/api/books"(controller: 'book', action: 'index')
        get "/api/books/$id"(controller: 'book', action: 'show')     // $id ≈ :id in Express
        post "/api/books"(controller: 'book', action: 'save')
        put "/api/books/$id"(controller: 'book', action: 'update')
        delete "/api/books/$id"(controller: 'book', action: 'delete')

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
