package com.example.web

import com.example.security.CurrentUserAware
import grails.artefact.Artefact
import org.springframework.http.HttpStatus
import org.springframework.validation.Errors

import static org.springframework.http.HttpStatus.BAD_REQUEST
import static org.springframework.http.HttpStatus.CONFLICT
import static org.springframework.http.HttpStatus.FORBIDDEN
import static org.springframework.http.HttpStatus.NOT_FOUND
import static org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY

/**
 * Parent class of our API controllers: everything they had copy-pasted (error responses,
 * pagination limit, optimistic-lock check) lives here ONCE.
 *
 *   class BookController extends BaseApiController   ->  BookController IS-A BaseApiController
 *
 * ≈ JS:
 *   class BaseApiController { forbidden(msg) { ... } notFound() { ... } }
 *   class BookController extends BaseApiController { update() { ... this.forbidden('...') } }
 *
 * abstract           -> can't be used on its own (Grails never routes to it, `new` is a compile error)
 * @Artefact('Controller') -> classes in src/main/groovy aren't Grails artefacts, so they don't get the
 *                       controller powers (respond, render, request, bindData). This annotation adds
 *                       them, like Grails does automatically for grails-app/controllers/*Controller.
 * implements CurrentUserAware -> every subclass gets `currentUser` too.
 *
 * Every helper that writes a response returns null, so actions can stop in one line:
 *   if (!allowed) return forbidden('...')      // ≈ return res.status(403).json(...)
 */
@Artefact('Controller')
abstract class BaseApiController implements CurrentUserAware {

    /** Fields a client may never set through the JSON body. `static final` = one shared constant. */
    protected static final List<String> NEVER_BIND = ['id', 'version', 'dateCreated', 'lastUpdated']

    /**
     * ABSTRACT METHOD: no body here - every subclass MUST provide it (or it won't compile).
     * Used in messages, e.g. "Book 3 was changed by someone else".
     */
    protected abstract String resourceName()

    // ---- pagination --------------------------------------------------------------------------

    /** ?max=... with a default of 10 and a cap of 100 (protect the DB from max=1000000). */
    protected int safeMax(Integer max) {
        Math.min(max ?: 10, 100)
    }

    // ---- optimistic locking ------------------------------------------------------------------

    /** Did the client edit an older version than what's in the DB? (body.version 0, DB at 1 -> stale) */
    protected boolean isStale(Object entity, Map body) {
        body.version != null && (entity.version as Long) > (body.version as Long)
    }

    /** 409 Conflict - "someone else saved in between, reload and try again". */
    protected Object conflict(Object id, Long currentVersion) {
        errorResponse(CONFLICT,
            "${resourceName()} ${id} was changed by someone else (now version ${currentVersion}). Reload it and try again.".toString())
    }

    // ---- error responses ---------------------------------------------------------------------

    /**
     * OVERLOADING: two methods with the SAME name but DIFFERENT parameters.
     * The compiler picks one by the arguments you pass:  notFound()  vs  notFound('Author 9 not found')
     * (JS has no overloading - you'd write one function and check `if (message === undefined)`.)
     */
    protected Object notFound() {
        respond null              // Grails' default 404 body, rendered by views/notFound.gson
        null
    }

    protected Object notFound(String message) {
        errorResponse(NOT_FOUND, message)
    }

    /** 400 - the request itself is wrong (e.g. an unknown promo code). */
    protected Object badRequest(String message) {
        errorResponse(BAD_REQUEST, message)
    }

    protected Object forbidden(String message) {
        errorResponse(FORBIDDEN, message)
    }

    /** 422 + the list of validation errors (rendered by views/errors/_errors.gson). */
    protected Object unprocessable(Errors errors) {
        respond errors, status: UNPROCESSABLE_ENTITY
        null
    }

    /** PRIVATE: an implementation detail - subclasses use forbidden()/notFound()/conflict(), not this. */
    private Object errorResponse(HttpStatus status, String message) {
        respond([error: status.value(), message: message], status: status)
        null
    }
}
