# Bookstore API: Grails 7 + PostgreSQL (learning project)

A small REST API built step by step to learn **Grails** on the JVM with **PostgreSQL**, coming from a
**JavaScript / Node + Express** background. Everything runs in **Docker**. You don't need Grails, Gradle
or Postgres installed on your machine.

> Status: **Steps 1–6, Auth (JWT + roles + ownership) and OOP examples done.** Full CRUD REST API for authors
> and books on Postgres, running in Docker.
> Before an interview, read [OOP interview reference](#oop-interview-reference) and
> [Authentication and authorization](#authentication-and-authorization). Next: Liquibase (see the [Roadmap](#roadmap)).

## API

Send `Authorization: Bearer <token>` (from `POST /api/login`) for anything that isn't public.
Missing or invalid token = **401**; logged in but not allowed = **403**.

| Method | Path | Who | Success | Errors |
|---|---|---|---|---|
| POST | `/api/login` `{"username","password"}` | public | 200 `{token,...}` | 401 |
| GET | `/api/me` | any logged-in user | 200 | 401 |
| GET | `/api/books?max=&offset=` | public | 200 | |
| GET | `/api/books/:id` | public | 200 | 404 |
| GET | `/api/books/:id/price?promo=STUDENT` | public | 200 | 400, 404 |
| POST | `/api/books` | EDITOR+, or AUTHOR for own author | 201 | 401, 403, 422 |
| PUT | `/api/books/:id` (send `version`) | EDITOR+, or AUTHOR for own book | 200 | 401, 403, 404, 409, 422 |
| DELETE | `/api/books/:id` | ADMIN | 204 | 401, 403, 404 |
| GET | `/api/authors?max=&offset=` | public | 200 | |
| GET | `/api/authors/:id` | public | 200 | 404 |
| POST | `/api/authors` | EDITOR+ | 201 | 401, 403, 422 |
| PUT | `/api/authors/:id` (send `version`) | EDITOR+, or AUTHOR for own profile | 200 | 401, 403, 404, 409, 422 |
| DELETE | `/api/authors/:id` (deletes their books too) | ADMIN | 204 | 401, 403, 404 |
| GET | `/api/authors/:id/books` | public | 200 | 404 |
| GET | `/api/authors/:id/summary` | public | 200 | 404 |

Promo codes: `STUDENT` (20%), `BLACKFRIDAY` (50%), `SAVE5` (5.00 off, never below 0).

---

## Quick start

```bash
docker compose up -d            # start Postgres + the Grails app (first run downloads deps, ~3-5 min)
docker compose logs -f app      # wait for: "Grails application running at http://localhost:8080"

curl localhost:8080/                 # Grails welcome JSON
curl localhost:8080/actuator/health  # {"status":"UP"}
```

| Task | Command |
|---|---|
| Stop everything | `docker compose down` |
| Stop and **wipe the database** | `docker compose down -v` |
| Open a psql shell | `docker compose exec db psql -U bookstore -d bookstore` |
| Connect from a GUI (DBeaver, IntelliJ) | `localhost:5434`, db/user/password `bookstore` |
| Run tests | `docker compose run --rm app ./gradlew test` |

**Dev accounts** (seeded by `BootStrap`, development only):

| Username / password | Role | Can |
|---|---|---|
| `admin` / `admin123` | ADMIN | everything, including DELETE |
| `editor` / `editor123` | EDITOR | create/update any book or author |
| `ursula` / `ursula123` | AUTHOR | create/update only Ursula K. Le Guin's books and profile |
| `reader` / `reader123` | READER | read only (same as anonymous, plus `/api/me`) |

```bash
TOKEN=$(curl -s -X POST localhost:8080/api/login -H 'Content-Type: application/json' \
  -d '{"username":"editor","password":"editor123"}' | python3 -c 'import sys,json;print(json.load(sys.stdin)["token"])')
curl -X PUT localhost:8080/api/books/1 -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"price": 10.99}'
```

---

## Tech stack

| Layer | Version | Node / JS equivalent |
|---|---|---|
| Language: **Groovy** | 4.0 | JavaScript (dynamic, closures, `?.`, GStrings ≈ template literals) |
| Framework: **Grails** | 7.1.8 | NestJS / AdonisJS (or Rails): convention over configuration |
| Engine: **Spring Boot** | 3.5 | Express + a dependency-injection container |
| ORM: **GORM** (on **Hibernate**) | – | Prisma / Sequelize |
| Runtime: **JVM** (Eclipse Temurin JDK) | 17 | Node.js / V8 |
| Build and dependencies: **Gradle** (via wrapper) | 8.14 | npm + `package.json` |
| Database: **PostgreSQL** | 16 | same |
| Migrations: **Liquibase** (database-migration plugin) | – | Knex / Prisma migrations |
| Tests: **Spock** + **Testcontainers** | – | Jest + testcontainers-node |

---

## How the setup was done (and why)

### Step 1: Generate the project skeleton
- Generated from the official **Grails Forge** API, the service behind `start.grails.org` (now
  `grails.apache.org/start`), so **no Grails CLI was installed locally**:
  ```bash
  curl -o app.zip "https://prev.grails.org/create/rest_api/com.example.bookstore?features=postgres,database-migration&jdkVersion=JDK_17"
  ```
- **Profile `rest_api`:** no server-rendered HTML (GSP) or asset pipeline. Responses are JSON, rendered by JSON views (`.gson`).
- **Features:** `postgres` (JDBC driver + HikariCP pool), `database-migration` (Liquibase). Testcontainers and Spock come with it.
- **Why Grails 7.1.8 and not the newest 8.x?** Grails 7 (Groovy 4, Spring Boot 3, Java 17) is the mature line
  that existing company codebases are most likely to run. Grails 8 (Groovy 5, Spring Boot 4, Java 21+) is very new.

### Step 2: Run everything in Docker ([compose.yaml](compose.yaml))
- There is **no official Grails Docker image**, and none is needed. A Grails app is a normal Gradle project, so a
  plain **JDK 17 container** running the project's **Gradle wrapper** (`./gradlew bootRun`) does everything
  the Grails CLI would.
- Services:
  - **`db`**: `postgres:16-alpine`, with a health check and a named volume (`pgdata`) so data survives restarts.
  - **`app`**: `eclipse-temurin:17-jdk`, which:
    - mounts the source folder, so **Spring Boot DevTools** restarts the app on file save (≈ `nodemon`);
    - caches Gradle downloads in a volume (≈ a shared `node_modules` cache);
    - waits for the DB health check before starting.
- Ports:
  - **`5434`** on the host maps to Postgres. 5432 and 5433 were already used by other local projects.
  - **`8080`** is the API.

### Config changes ([application.yml](grails-app/conf/application.yml))
- The datasource reads **environment variables with defaults**:
  `jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5434}/${DB_NAME:bookstore}`.
  This is the equivalent of `process.env.DB_HOST || 'localhost'`.
  - Inside Docker, compose sets `DB_HOST=db`, `DB_PORT=5432`.
  - On the host (`./gradlew bootRun` without Docker), the defaults point at `localhost:5434`.
- **`dbCreate`** controls whether Hibernate manages the schema:
  - `development: update` lets Hibernate create and alter tables from domain classes (≈ `prisma db push`). Good for iterating.
  - `production: none` means Hibernate never touches the prod schema; **Liquibase migrations** own it.
- **IDs** ([application.groovy](grails-app/conf/application.groovy)): `grails.gorm.default.mapping = { id generator: 'identity' }`
  gives every table its own Postgres sequence (`authors_id_seq`, `books_id_seq`) instead of GORM's default single
  shared `hibernate_sequence`. It lives in a `.groovy` config file because it's a closure, which YAML can't express.
- The **test** environment ([application-test.yml](src/test/resources/application-test.yml)) uses Testcontainers
  (`jdbc:tc:postgresql:...`), which starts a throwaway Postgres in Docker for each test run.

---

## Concept notes (for a JS developer)

### The stack, layer by layer
```
Your code (.groovy)                    ≈ your .js/.ts files
Grails       (conventions)             ≈ NestJS / AdonisJS
Spring Boot  (engine underneath)       ≈ Express + a DI container
JVM          (runs everything)         ≈ Node.js runtime (V8)
Gradle       (build + dependencies)    ≈ npm + package.json
```

### JVM, JRE and JDK
- **JVM:** the engine that runs bytecode, does JIT compilation, garbage collection and threads. ≈ **V8**.
- **JRE:** the JVM plus the standard library. Enough to *run* apps. ≈ the `node` binary with its built-in modules.
- **JDK:** the JRE plus the compiler and tools. Needed to *build*. ≈ Node + build tooling (`tsc`, ...).
- **SDKMAN** is the version manager for Java (≈ **nvm**). Here, Docker image tags pin the version instead.

### How Node and JVM apps compile and run
```
Node:  app.js ──node──► V8 parses ─► bytecode ─► interpreter ─(hot code)─► JIT → machine code
       (everything happens at run time)

JVM:   BUILD: .groovy/.java ──groovyc/javac──► .class bytecode ──► app.jar
       RUN:   java -jar app.jar ─► JVM loads bytecode ─► interpreter ─(hot code)─► JIT → machine code
```
- **JIT (Just-In-Time compilation):** start by interpreting, detect frequently-run ("hot") code, and compile that
  to optimized machine code while the app runs. **Both V8 and the JVM do this.**
- On the JVM, compiling **ahead of time** means type and typo errors surface at build time, the same `.jar` runs on
  any OS, and only bytecode ships.

| | Node | JVM |
|---|---|---|
| Startup | milliseconds | seconds (this app ≈ 10 s) |
| Memory | lighter | heavier (reserves a heap, e.g. `-Xmx1024M`) |
| Concurrency | **one thread + event loop**, `async/await` | **real threads**, typically one thread per request |
| CPU-heavy work | blocks the event loop | fine, since other threads keep serving |

Because Tomcat gives each request its own thread from a pool, Grails code **blocks synchronously** (no `await`):
```groovy
def show(Long id) {
    def book = Book.get(id)   // this thread waits for the DB; other requests use other threads
    respond book
}
```

### Groovy for JS developers
```groovy
def msg   = "Hello ${name}"          // `Hello ${name}`
def user  = [name: "A", age: 3]      // { name: "A", age: 3 }
nums.collect { it * 2 }              // nums.map(n => n * 2)
nums.findAll { it > 1 }              // nums.filter(n => n > 1)
user?.address?.city                  // same as JS
def x = value ?: "default"           // value || "default"
```

### Gradle ≈ npm
| Gradle | npm |
|---|---|
| `build.gradle` → `dependencies {}` | `package.json` → `dependencies` |
| `testImplementation` | `devDependencies` |
| `runtimeOnly` (e.g. the Postgres driver) | needed at run time only |
| Maven Central | npm registry |
| `./gradlew bootRun` / `test` / `bootJar` | `npm run dev` / `npm test` / `npm run build` |
| `gradlew` (the wrapper) downloads the pinned Gradle version | ≈ `npx` with a pinned version |

A **JAR** is a zip of compiled bytecode plus dependencies. `java -jar app.jar` runs the whole app.

### Why Grails?
- It's **"Rails for the JVM"**: convention over configuration on top of Spring Boot. Put `BookController.groovy`
  in `controllers/` and it is an endpoint; put `Book.groovy` in `domain/` and it is a table.
- You get the full Java and Spring ecosystem, JVM performance, multithreading and stability, and Groovy is far less verbose than Java.
- It's widely used in long-lived **enterprise, ERP and fintech** systems.
- Trade-offs:
  - a smaller community than Spring Boot or Node;
  - a lot of runtime "magic" (e.g. dynamic finders like `Book.findAllByTitle`);
  - major-version upgrades can be painful.

### Grails conventions ≈ Express and NestJS
| Grails | Express | NestJS |
|---|---|---|
| `UrlMappings.groovy` | `app.get('/books/:id', fn)` | `@Get(':id')` |
| `controllers/BookController` | route handler functions | `@Controller` class |
| `services/BookService` | whatever module you choose | `@Injectable()` service |
| Spring DI (autowire by name) | `require` by hand | Nest DI container |
| `domain/Book` + GORM | raw `pg` / Knex | Prisma / TypeORM |
| `static constraints` | Joi / Zod middleware | `class-validator` DTOs |
| `application.yml` environments | `.env` + `NODE_ENV` | `ConfigModule` |
| `init/BootStrap.groovy` | a seed script | `onModuleInit` |

- **Prisma**, in short: an ORM for Node. You describe tables in `schema.prisma`, it generates SQL migrations and a
  typed client (`prisma.book.findMany({ where, include })`), so you work with objects instead of SQL strings.
  **GORM** plays the same role, and the domain class *is* the model.
- **NestJS**, in short: structure on top of Express, inspired by Spring. It adds modules, controllers, injectable
  services and decorators. Going from Express to Grails is the same jump as going from Express to NestJS, plus a new language and runtime.

### Why dependency injection?
With plain `require`, modules hard-wire their dependencies:
```js
const pool = require('./db');            // hard to swap, hard to test (needs jest.mock)
```
With **DI**, a class *declares* what it needs and something else *provides* it:
```js
class BookService { constructor(db, emailService) { ... } }
new BookService(realPool, realEmail);            // production
new BookService(fakeDb, { notify: jest.fn() });  // tests: just pass fakes
```
Spring's **IoC container** does this wiring for every class automatically:
```groovy
class BookController {
    BookService bookService   // declared, then injected by Spring (matched by property NAME in Grails)
}
```

### The Spring container lifecycle
**At startup**, before the first request is accepted:
1. **Discovery.** Spring finds bean *definitions* (recipes, nothing created yet) from:
   - **Grails conventions:** classes in `grails-app/controllers`, `services`, ...
   - **Spring Boot auto-configuration:** e.g. the Postgres driver and HikariCP are on the classpath, so a `dataSource` bean is built from `application.yml`.
   - **Explicit registration** in [resources.groovy](grails-app/conf/spring/resources.groovy).
2. **Dependency graph.** Spring works out the creation order itself:
   `bookController → bookService → dataSource`. Circular dependencies fail at startup.
3. **Instantiate and inject.** Beans are created leaves-first and dependencies are injected.
   - Grails autowires **by name**: class `BookService` becomes bean `bookService`.
   - A field named `bookSvc` would stay `null`.
4. **Post-processing (wrapping).** Beans can be wrapped to add behaviour, e.g. `@Transactional`
   adds BEGIN / COMMIT / ROLLBACK around methods (≈ a JS `Proxy`).
   - Plain Spring uses runtime proxies, so a method calling another method *on the same class* bypasses the wrapper
     (a classic gotcha).
   - Grails' `@Transactional` rewrites the method at compile time instead, so it doesn't have that problem.
5. **Init callbacks.** `@PostConstruct` runs on each bean, then `BootStrap.init` runs once (seed data).
6. **Traffic.** Only now does Tomcat listen on `:8080`. If anything above fails, the app refuses to start
   (unlike Express, where problems often surface on the first request).

**At shutdown** (SIGTERM):
1. Tomcat stops accepting requests and finishes the in-flight ones.
2. `BootStrap.destroy` runs, then each bean's `@PreDestroy`.
3. Beans are destroyed in **reverse** creation order, so the DB pool closes **last**.

**Scopes:** beans are **singletons** by default, meaning one instance shared by *all request threads*. Other scopes
are `prototype`, `request` and `session`. So **services must be stateless**: hold dependencies in fields, never per-request data.
```groovy
class BookService {
    EmailService emailService      // ✅ dependency: fine
    Book currentBook               // ❌ shared across concurrent requests, a race condition
    def process(Long id) {
        def book = Book.get(id)    // ✅ local variable: one per thread
    }
}
```

### Database layers
```
Book.findAllByTitleLike("%Groovy%")
  → GORM        (friendly ORM API)            ≈ Prisma client
  → Hibernate   (Java ORM engine)
  → JDBC        (standard DB interface)
  → PostgreSQL driver                         ≈ `pg`
  → HikariCP    (connection pool)             ≈ pg `Pool`
```

### Request flow
```
GET /book/1
  → Tomcat (embedded server)              ≈ Node http server
  → UrlMappings                           ≈ Express router
  → BookController.show(1)                ≈ route handler
  → bookService (injected)                ≈ service layer
  → GORM → Hibernate → JDBC → Postgres
  → respond book → _book.gson → JSON      ≈ res.json(serialize(book))
```

---

## Authentication and authorization

**Authentication** = *who are you?* (login, token). **Authorization** = *what may you do?* (roles, ownership).

### The flow
```
POST /api/login {"username","password"}
  → find user → BCrypt check → sign a JWT → {"token":"eyJ...","expiresIn":3600}

Every later request:  Authorization: Bearer eyJ...
  → AuthInterceptor.before()   verify token → request.currentUser (≈ req.user)
                               role check      → 401 / 403, or continue
  → Controller                 load record → Policy: "is it yours?" → 403, or do the work
```

| Piece | File | Express equivalent |
|---|---|---|
| Password hashing | [PasswordService](grails-app/services/com/example/security/PasswordService.groovy) | `bcrypt.hash` / `bcrypt.compare` |
| JWT create/verify | [TokenService](grails-app/services/com/example/security/TokenService.groovy) | `jsonwebtoken` `sign` / `verify` |
| Login endpoint | [AuthController](grails-app/controllers/com/example/security/AuthController.groovy) | `router.post('/login')` |
| Runs before every `/api/**` | [AuthInterceptor](grails-app/controllers/com/example/security/AuthInterceptor.groovy) | `app.use('/api', authMiddleware)` |
| "Is it yours?" | [policy/](src/main/groovy/com/example/security/policy/) | a `canEdit(user, book)` helper |

### Key facts to say out loud
- **BCrypt, not SHA/MD5**: it's deliberately slow and salted, so stolen hashes are expensive to crack.
- **A JWT is signed, not encrypted.** Anyone can base64-decode the payload, so never put secrets in it.
  The signature only proves *we* issued it and *nobody changed it*.
- **Never let the token choose the algorithm.** We only accept HS256 (this blocks the `alg: none` attack).
- **Same 401 for "unknown user" and "wrong password"**, and BCrypt runs either way (same timing),
  so attackers can't discover which usernames exist.
- **401 vs 403**: 401 = "I don't know who you are" (log in). 403 = "I know who you are, and no."
- **Stateless trade-off**: JWTs need no session store and scale easily, but you **can't revoke** one
  before it expires. Fixes: short expiry + refresh tokens, or a denylist of token ids (`jti`).
- **Two layers of authorization**: *role* (RBAC) can be checked before loading anything (interceptor);
  *ownership* needs the record, so it's checked after loading it (policy in the controller).
- **Mass assignment**: binding copies any JSON field onto the object. `bindable: false` on `Author.user`
  stops `{"user": 1}` from linking someone else's account.
- **Allow-list your routes**: the generated `/$controller/$id` routes reached the same controllers
  *without* `/api`, skipping the interceptor. We removed them.

---

## OOP interview reference

A quick review sheet. Each concept has a **simple definition**, a **tiny example**, and **where it is in this codebase**.

### Class vs object
- **Class** = the blueprint. **Object** (instance) = a thing built from it.
- One class, many objects: `PercentageDiscount` is one class; `STUDENT` (20%) and `BLACKFRIDAY` (50%)
  are two objects of it ([resources.groovy](grails-app/conf/spring/resources.groovy)).

```groovy
class Dog { String name; void bark() { println "$name: woof" } }   // blueprint
def rex = new Dog(name: 'Rex')                                    // object
rex.bark()
```

---

### The 4 pillars

#### 1. Encapsulation: hide the data, expose safe methods
> "Bundle the data with the methods that use it, and control access so the object can never be put into an invalid state."

```groovy
class BankAccount {
    private BigDecimal balance = 0                   // hidden: nobody can set it directly
    void deposit(BigDecimal amt) {
        if (amt <= 0) throw new IllegalArgumentException('must be positive')
        balance += amt                               // the ONLY way to change it, and it's validated
    }
    BigDecimal getBalance() { balance }              // read-only access
}
```
JS: `#balance` private fields, or variables hidden in a closure.

**In this codebase**
- [Money](src/main/groovy/com/example/pricing/Money.groovy): a private, final amount; a private constructor; `Money.of()` rejects negative values. An invalid Money can't exist.
- [PasswordService](grails-app/services/com/example/security/PasswordService.groovy): the BCrypt encoder is private. Callers only see `hash()` and `matches()`.
- [AuthenticatedUser](src/main/groovy/com/example/security/AuthenticatedUser.groovy): `@Immutable`, so it can't change after it's created.
- `Author.user` has `bindable: false`, so request JSON can't set it.

#### 2. Abstraction: show *what* it does, hide *how*
> "Expose a simple contract and hide the implementation details behind it. The caller depends on the contract, not the details."

```groovy
interface PaymentGateway { void charge(Money amount) }    // WHAT
class StripeGateway implements PaymentGateway { ... }     // HOW (hidden)
// the checkout code only knows PaymentGateway: switching to PayPal doesn't touch it
```
JS/TS: a TypeScript `interface`. In plain JS, any object with the right methods (duck typing).

**In this codebase**
- `BookController` declares `Policy<Book> bookPolicy`, the interface. It never mentions `BookPolicy`.
- `DiscountPolicy`: the controller calls `discountFor(price)` without knowing which promo class it has.
- `BookService` is an interface; GORM writes the implementation.

#### 3. Inheritance: reuse a parent's code (IS-A)
> "A subclass gets the parent's fields and methods and can add to or change them. Use it only for a true 'is-a' relationship."

```groovy
class Animal { void eat() { println 'eating' } }
class Dog extends Animal { void bark() { println 'woof' } }
new Dog().eat()          // inherited from Animal
```
JS: exactly the same `extends`. Java and Groovy allow **one** parent class, but many interfaces.

**In this codebase**
- `BookPolicy extends OwnershipPolicy`: it writes only `isOwner()` and inherits `canCreate`, `canUpdate` and `isStaff`.
- `BookController extends BaseApiController`: it inherits `notFound()`, `forbidden()`, `conflict()` and the rest, which removed about 40 duplicated lines.

**Say this too:** "Prefer **composition over inheritance**." Deep hierarchies are fragile, because a change in the parent breaks the children. A controller **has** a policy (injected) rather than **being** one.

#### 4. Polymorphism: same call, different behavior
> "One interface, many implementations. The method that actually runs is decided at runtime by the real object, not the variable's type."

```groovy
interface Shape { double area() }
class Circle implements Shape { double r;    double area() { Math.PI * r * r } }
class Square implements Shape { double side; double area() { side * side } }

List<Shape> shapes = [new Circle(r: 1), new Square(side: 2)]
shapes.each { println it.area() }    // same call, different code. No if/else on the type.
```

**In this codebase**
- `discountCatalog.forCode(promo).discountFor(price)` runs `PercentageDiscount`, `FixedAmountDiscount` or `NoDiscount` code, depending on the promo. The controller has no if/else per promo ([BookController.price](grails-app/controllers/com/example/BookController.groovy)).
- `policy.canCreate(...)` means "staff OR owner" for books, but "staff only" for authors, because `AuthorPolicy` overrides it.
- `BaseApiController.conflict()` calls `resourceName()`, which gives "Book" or "Author" depending on the subclass.

---

### Overriding vs overloading

| | **Overriding** | **Overloading** |
|---|---|---|
| What | a subclass **replaces** a parent method (same name, same parameters) | **same name, different parameters** |
| Decided | at **runtime**, by the object | by the **arguments** you pass |
| Also called | runtime polymorphism | compile-time polymorphism |
| Here | `AuthorPolicy.canCreate` replaces `OwnershipPolicy.canCreate` | `notFound()` and `notFound(String message)` in [BaseApiController](src/main/groovy/com/example/web/BaseApiController.groovy) |
| JS | yes (normal method shadowing) | **no**; you check `if (arg === undefined)` instead |

```groovy
class Printer {
    void print(String s) { println "text: $s" }     // overloads: same name,
    void print(int n)    { println "number: $n" }   // different parameters
}
class FancyPrinter extends Printer {
    @Override
    void print(String s) { println "*** $s ***" }   // override: replaces the parent's version
}
```

---

### Interface vs abstract class

| | **Interface** | **Abstract class** |
|---|---|---|
| Contains code? | no (only `default` methods since Java 8) | yes, real methods and fields |
| `new` it? | no | no |
| How many per class? | **many** (`implements A, B`) | **one** (`extends X`) |
| Means | "**can do**" (a capability) | "**is a kind of**" (a shared base) |
| Here | [Policy](src/main/groovy/com/example/security/policy/Policy.groovy), [DiscountPolicy](src/main/groovy/com/example/pricing/DiscountPolicy.groovy) | [OwnershipPolicy](src/main/groovy/com/example/security/policy/OwnershipPolicy.groovy), [BaseApiController](src/main/groovy/com/example/web/BaseApiController.groovy) |

**Rule of thumb:** use an interface for the contract, and an abstract class when the implementations share real code.

---

### Keywords cheat sheet

| Keyword | Meaning | Example here |
|---|---|---|
| `abstract class` | half-finished class; can't be created with `new`; meant to be extended | `OwnershipPolicy` |
| `abstract` method | no body; every subclass **must** write it, or it won't compile | `isOwner()`, `resourceName()` |
| `interface` | contract only: method signatures | `Policy<T>`, `DiscountPolicy` |
| `extends` / `implements` | inherit from a class / promise to fulfil an interface | `BookPolicy extends OwnershipPolicy` |
| `@Override` | "I'm replacing a parent method". The compiler errors on typos (≈ TS `override`) | every policy method |
| `public` | anyone can use it (Groovy's default) | controller actions |
| `protected` | this class **and subclasses** only | `isStaff()`, `forbidden()` |
| `private` | this class only | `errorResponse()`, `Money.amount` |
| `static` | belongs to the **class**, one shared copy, no object needed | `AuthInterceptor.CURRENT_USER`, `Money.of()` |
| `final` | can't be changed: a variable can't be reassigned (≈ `const`), a class can't be extended, a method can't be overridden | `final class Money` |
| `<T>` generics | a type parameter, the same as TypeScript | `Policy<Book>` |
| `trait` (Groovy) | a reusable chunk of methods, mixed into many classes (≈ JS mixin) | [CurrentUserAware](src/main/groovy/com/example/security/CurrentUserAware.groovy) |
| `super` | call the parent's version of an overridden method | e.g. `super.canUpdate(user, book)` inside an override (not used here yet) |

Groovy quirk: `private` and `protected` are **not enforced at runtime** (other code *can* still call them dynamically). Java enforces them.

---

### Program to an interface, not an implementation
```groovy
Policy<Book> bookPolicy      // ✅ depend on the contract
BookPolicy   bookPolicy      // works, but ties the controller to one class
```
Why: you can swap the implementation in one place (`resources.groovy`), fake it in tests
(`[canUpdate: { u, b -> true }] as Policy<Book>`), and the controller can only call what the contract offers.

---

### Singleton
> "A class that allows only one instance, with a global access point: a private constructor, a static instance and a static `getInstance()`."

```groovy
class AppConfig {
    private static final AppConfig INSTANCE = new AppConfig()   // created once, when the class loads
    private AppConfig() {}                                      // nobody else can `new` it
    static AppConfig getInstance() { INSTANCE }
}
// Groovy shortcut: @Singleton class AppConfig { }  → AppConfig.instance
```
- **Downsides:** it's global state, its dependencies are hidden, and it's hard to replace in tests (often called an anti-pattern).
- **Spring "singleton scope" is different:** the **container** creates one instance per bean and **injects** it. The class itself is normal. Services, controllers and policies here are singleton beans.
- **Either way: keep it stateless.** One instance serves every request thread at the same time.
- Here: `@Singleton` [NoDiscount](src/main/groovy/com/example/pricing/NoDiscount.groovy) (fine, because it has no state).

---

### Value object and immutability
- **Value object:** equal when the *values* match, not the reference. `Money.of(5) == Money.of(5)`.
- **Immutable:** can't change after it's created; operations return a **new** object (like JS strings).
- Why: it's safe to share between threads and there's no surprising change at a distance.
- Here: [Money](src/main/groovy/com/example/pricing/Money.groovy), [AuthenticatedUser](src/main/groovy/com/example/security/AuthenticatedUser.groovy).
- **Never use `double` for money:** `0.1 + 0.2 = 0.30000000000000004`. Use `BigDecimal`, or integer cents.

---

### Design patterns used here

| Pattern | One line | Where |
|---|---|---|
| **Strategy** | swap algorithms by swapping objects | `DiscountPolicy`, `Policy<T>` |
| **Template method** | the parent fixes the steps; the child fills one in | `OwnershipPolicy.canUpdate` → `isOwner` |
| **Null object** | "nothing" is a real object that does nothing, so there are no null checks | `NoDiscount` |
| **Singleton** | one instance | `@Singleton NoDiscount`, Spring beans |
| **Factory method** | a named static method instead of `new` | `Money.of()` |
| **Dependency injection** | receive dependencies instead of creating them | every service and controller field |
| **Middleware / chain** | checks that run before every handler | `AuthInterceptor` |

---

### SOLID in one line each
| | Principle | Here |
|---|---|---|
| **S** | Single responsibility: one reason to change | `PasswordService` only hashes; `TokenService` only does JWTs |
| **O** | Open/closed: add features by **adding** code, not editing it | a new promo = a new bean; `DiscountCatalog` never changes |
| **L** | Liskov substitution: a subclass must work wherever the parent is expected | any `Policy<Book>` works in `BookController` |
| **I** | Interface segregation: small, focused interfaces | `Policy` has just `canCreate` and `canUpdate` |
| **D** | Dependency inversion: depend on abstractions | controllers depend on `Policy<T>`, not `BookPolicy` |

---

### Quick-fire answers
- **What is OOP?** Organizing code as objects that bundle data with behavior. The four pillars are encapsulation, abstraction, inheritance and polymorphism.
- **Abstraction vs encapsulation?** Abstraction is *what* you expose (a simple contract). Encapsulation is *how* you protect the internals (access control). Abstraction is about design; encapsulation is about hiding.
- **Can you create an abstract class with `new`?** No. Only its concrete subclasses.
- **Can a class extend two classes?** Not in Java or Groovy (single inheritance). It can implement many interfaces, or use many Groovy traits.
- **Why `@Override`?** The compiler checks that you're really replacing a parent method, which catches typos.
- **Static vs instance method?** Static belongs to the class and can't use instance fields. An instance method runs on one object.
- **What makes a class immutable?** Private final fields, no setters, a final class, and operations that return new objects.
- **Composition vs inheritance?** Has-a vs is-a. Prefer composition: it's more flexible and less coupled.

---

## Project structure

```
grails-app/
  conf/application.yml     config + environments (≈ .env + NODE_ENV)
  conf/spring/resources.groovy  explicitly registered Spring beans
  controllers/             HTTP endpoints + UrlMappings.groovy (routes)
  domain/                  GORM entities → database tables
  services/                business logic, transactions (injectable singletons)
  views/*.gson             JSON response templates
  migrations/              Liquibase changelogs
  init/                    Application.groovy (main), BootStrap.groovy (startup/seed)
  controllers/.../security/AuthInterceptor.groovy   JWT check + role rules for /api/** (≈ Express middleware)
src/main/groovy/           plain classes, NOT Grails artefacts (no conventions; register in resources.groovy to inject)
  com/example/security/    Role, AuthenticatedUser, CurrentUserAware trait, policy/ (ownership rules)
  com/example/pricing/     Money, DiscountPolicy + implementations, DiscountCatalog
  com/example/web/         BaseApiController (shared controller helpers)
src/test/                  Spock unit tests
src/integration-test/      Spock integration tests (real DB via Testcontainers)
build.gradle               dependencies + build (≈ package.json)
gradle.properties          grailsVersion and JVM settings
compose.yaml               Postgres + dev app container
```

---

## Roadmap

- [x] **1.** Generate the Grails 7 REST API skeleton (Forge, `postgres` + `database-migration`)
- [x] **2.** Docker Compose: Postgres 16 + a JDK 17 dev container, env-based datasource config
- [x] **3.** Domain classes: `Author` / `Book`, constraints, one-to-many relationship
- [x] **4.** Services: GORM Data Services, `@Transactional`, seed data + rollback demo in `BootStrap`, SQL logging
- [x] **5.** Controllers + `UrlMappings`: CRUD endpoints, validation errors (422), 404s
  - [x] Book CRUD: `GET/POST /api/books`, `GET/PUT/DELETE /api/books/:id` (pagination, 201/204/404/409/422)
  - [x] Author CRUD (`DELETE` cascades to books) + nested `GET /api/authors/:id/books` and `/summary`
- [x] **6.** JSON views (`.gson`) to shape responses
  - [x] Clean error format `{"errors":[{field, rejectedValue, message}]}`; status decided by the controller; friendlier messages
  - [x] `_book.gson` / `_author.gson` templates (embedded author summary, `version` exposed for PUT)
  - [x] Fix the N+1 on book lists: `@Join('author')` in `BookService.findAll` (26 queries -> 1 for 50 books)
- [x] **Auth**: authentication and authorization
  - [x] A1. `User` + `Role` + BCrypt `PasswordService`, seeded dev accounts
  - [x] A2. `POST /api/login` → HS256 JWT (`TokenService`, nimbus-jose-jwt); no user-enumeration (same 401 + timing)
  - [x] A3. `AuthInterceptor`: token check + role rules, 401 vs 403; removed the generic routes (they bypassed `/api/**`)
  - [x] A4. Ownership: `AUTHOR` role, `Author.user` (`bindable: false`), `Policy` / `OwnershipPolicy` / `BookPolicy` / `AuthorPolicy`
- [x] **OOP** examples
  - [x] B1. `BaseApiController` (abstract class, abstract method, overloading, protected/private helpers)
  - [x] B2. Promo pricing: `Money` value object, `DiscountPolicy` strategies, `NoDiscount` null object (`@Singleton`)
  - [x] B3. [OOP interview reference](#oop-interview-reference)
- [ ] Command objects for POST bodies (whitelist fields → no mass assignment; 400 on malformed JSON)
- [ ] **7.** Liquibase migrations, switch `dbCreate` to `none`
- [ ] **8.** Tests: Spock unit tests + integration tests with Testcontainers
- [ ] **9.** Production Dockerfile (multi-stage build → runnable JAR)

---

## References

- [Grails 7.1.8 User Guide](https://grails.apache.org/docs/7.1.8/guide/index.html) ·
  [API Reference](https://grails.apache.org/docs/7.1.8/api/index.html) ·
  [Grails Guides](https://guides.grails.org/index.html)
- [JSON Views](https://grails.apache.org/docs/7.1.8/guide/theWebLayer.html)
- [Database Migration plugin](https://grails.apache.org/docs/7.1.8/grails-data/hibernate5/manual/index.html#databaseMigration) ·
  [Liquibase](https://docs.liquibase.com/home.html)
- [Testcontainers](https://java.testcontainers.org/)
- [Spring Boot DevTools](https://docs.spring.io/spring-boot/reference/using/devtools.html)
