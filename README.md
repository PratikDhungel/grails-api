# Bookstore API: Grails 7 + PostgreSQL (learning project)

A small REST API built step by step to learn **Grails** on the JVM with **PostgreSQL**, coming from a
**JavaScript / Node + Express** background. Everything runs in **Docker**. You don't need Grails, Gradle
or Postgres installed on your machine.

> Status: **Steps 1–5 done.** Full CRUD REST API for authors and books on Postgres, running in Docker.
> Next: JSON views (clean errors, N+1 fix). See the [Roadmap](#roadmap).

## API

| Method | Path | Success | Errors |
|---|---|---|---|
| GET | `/api/books?max=&offset=` | 200 | |
| GET | `/api/books/:id` | 200 | 404 |
| POST | `/api/books` | 201 | 422 |
| PUT | `/api/books/:id` (send `version`) | 200 | 404, 409, 422 |
| DELETE | `/api/books/:id` | 204 | 404 |
| GET | `/api/authors?max=&offset=` | 200 | |
| GET | `/api/authors/:id` | 200 | 404 |
| POST | `/api/authors` | 201 | 422 |
| PUT | `/api/authors/:id` (send `version`) | 200 | 404, 409, 422 |
| DELETE | `/api/authors/:id` (deletes their books too) | 204 | 404 |
| GET | `/api/authors/:id/books` | 200 | 404 |
| GET | `/api/authors/:id/summary` | 200 | 404 |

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
