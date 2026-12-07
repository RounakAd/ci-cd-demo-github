<div align="center">

# TaskFlow

**A Spring Boot REST API with a bundled UI, wired end-to-end for CI/CD with GitHub Actions and Docker.**

No database. No external services. Clone it, run it, and watch a real pipeline build, test, measure coverage, and publish container images.

</div>

---

## About this document

This README is written as a **tutorial manual**, not as a reference card. It assumes you have written some Java and used a terminal, but have **never set up CI/CD**. Every workflow file, every Dockerfile and every Maven configuration in this repository is explained line by line, in the order you would naturally read it.

If you are in a hurry:

| I want to... | Go to |
| --- | --- |
| Understand what the app does | [Section 1](#1-what-this-app-is) |
| Run it on my machine | [Section 2](#2-how-to-run-it-locally) |
| Set up CI on every pull request | [Section 3](#3-ci-with-github-actions) |
| Enforce 90% test coverage in CI | [Section 4](#4-tests-and-coverage-with-github-actions) |
| Build and push a Docker image automatically | [Section 5](#5-build-and-push-a-docker-image-with-github-actions) |
| Add my own endpoint | [Section 6](#6-extending-the-project) |
| Fix something that broke | [Section 7](#7-troubleshooting-index) |

---

## Table of contents

- **[About this document](#about-this-document)**
- **[1. What this app is](#1-what-this-app-is)**
  - [1.1 In one paragraph](#11-in-one-paragraph)
  - [1.2 What you can actually do with it](#12-what-you-can-actually-do-with-it)
  - [1.3 Architecture](#13-architecture)
  - [1.4 Technology stack](#14-technology-stack)
  - [1.5 Project structure](#15-project-structure)
  - [1.6 REST API reference](#16-rest-api-reference)
  - [1.7 Why there is no database](#17-why-there-is-no-database)
  - [1.8 Configuration reference](#18-configuration-reference)
- **[2. How to run it locally](#2-how-to-run-it-locally)**
  - [2.1 Prerequisites](#21-prerequisites)
  - [2.2 Quick start - backend and UI together](#22-quick-start---backend-and-ui-together)
  - [2.3 Run the backend only](#23-run-the-backend-only)
  - [2.4 Run the UI only, against a running backend](#24-run-the-ui-only-against-a-running-backend)
  - [2.5 Docker: one container, API and UI together](#25-docker-one-container-api-and-ui-together)
  - [2.6 Docker: the full stack with Docker Compose](#26-docker-the-full-stack-with-docker-compose)
  - [2.7 Docker: backend only](#27-docker-backend-only)
  - [2.8 Run the UI container against a local backend](#28-run-the-ui-container-against-a-local-backend)
  - [2.9 Ports at a glance](#29-ports-at-a-glance)
- **[3. CI with GitHub Actions](#3-ci-with-github-actions)**
  - [3.1 What CI actually is](#31-what-ci-actually-is)
  - [3.2 The vocabulary you need](#32-the-vocabulary-you-need)
  - [3.3 Anatomy of a workflow file](#33-anatomy-of-a-workflow-file)
  - [3.4 Walkthrough of `ci.yml`](#34-walkthrough-of-ciyml)
  - [3.5 Turn it on](#35-turn-it-on)
  - [3.6 Reading a run like a developer](#36-reading-a-run-like-a-developer)
  - [3.7 Make the checks mandatory](#37-make-the-checks-mandatory)
  - [3.8 Customising the pipeline](#38-customising-the-pipeline)
  - [3.9 CI minutes](#39-ci-minutes)
- **[4. Tests and coverage with GitHub Actions](#4-tests-and-coverage-with-github-actions)**
  - [4.1 The test strategy in this repository](#41-the-test-strategy-in-this-repository)
  - [4.2 Run the tests locally](#42-run-the-tests-locally)
  - [4.3 How JaCoCo works](#43-how-jacoco-works)
  - [4.4 The 90% gate](#44-the-90-gate)
  - [4.5 Where the coverage numbers appear](#45-where-the-coverage-numbers-appear)
  - [4.6 When the gate fails](#46-when-the-gate-fails)
  - [4.7 Optional: a coverage badge](#47-optional-a-coverage-badge)
- **[5. Build and push a Docker image with GitHub Actions](#5-build-and-push-a-docker-image-with-github-actions)**
  - [5.1 Image versus container](#51-image-versus-container)
  - [5.2 The Dockerfile, explained](#52-the-dockerfile-explained)
  - [5.3 The UI image and the reverse proxy](#53-the-ui-image-and-the-reverse-proxy)
  - [5.4 Build and run the images locally](#54-build-and-run-the-images-locally)
  - [5.5 Registries: GHCR and Docker Hub](#55-registries-ghcr-and-docker-hub)
  - [5.6 Docker Hub account and access token](#56-docker-hub-account-and-access-token)
  - [5.7 Add the two secrets to GitHub, click by click](#57-add-the-two-secrets-to-github-click-by-click)
  - [5.8 Walkthrough of `docker-publish.yml`](#58-walkthrough-of-docker-publishyml)
  - [5.9 Pull and run the published image](#59-pull-and-run-the-published-image)
  - [5.10 Deploying to a server](#510-deploying-to-a-server)
  - [5.11 Image size and build time](#511-image-size-and-build-time)
  - [5.12 Docker Hub: rotating and troubleshooting the secrets](#512-docker-hub-rotating-and-troubleshooting-the-secrets)
- **[6. Extending the project](#6-extending-the-project)**
  - [6.1 Add a new endpoint](#61-add-a-new-endpoint)
  - [6.2 Swap the in-memory store for a real database](#62-swap-the-in-memory-store-for-a-real-database)
  - [6.3 Add another workflow](#63-add-another-workflow)
  - [6.4 Conventions used in this codebase](#64-conventions-used-in-this-codebase)
- **[7. Troubleshooting index](#7-troubleshooting-index)**
  - [Local runs](#local-runs)
  - [CI](#ci)
  - [Docker](#docker)
  - [Published image](#published-image)
- **[8. License and credits](#8-license-and-credits)**

---

## 1. What this app is

### 1.1 In one paragraph

**TaskFlow** is a small task-management REST API written in Java with Spring Boot. It lets you create tasks, list and filter them, move them through a lifecycle (to do → in progress → done → archived), and read a dashboard of statistics. It stores everything **in memory**, so it needs no database: `java -jar` and it is running. On top of the API there is a single-page web UI (plain HTML, CSS and JavaScript) that is packaged inside the same jar, so one command gives you both the API and a working interface.

The point of the project is not task management. The point is that **every piece of a modern delivery pipeline is already in place and documented**: a Maven build, a test suite with a hard coverage gate, two GitHub Actions workflows, a multi-stage Dockerfile, a separate nginx image for the frontend, and a compose file that runs the whole stack.

### 1.2 What you can actually do with it

![TaskFlow UI](docs/ui-screenshot.png)

Open the UI and you can:

* see five live KPIs (total, to do, in progress, done, overdue) computed by `GET /api/v1/tasks/stats`
* create a task with a title, description, priority, due date and assignee
* filter by status with one click, filter by priority, and search titles and descriptions
* page through results six at a time
* move a task to the next status using a dropdown that only offers **legal** transitions
* delete a task
* watch the health pill in the header turn green when `/actuator/health` reports `UP`

### 1.3 Architecture

The application is a classic three-layer Spring Boot app. There is no database and no message broker, which is exactly why it is a good first CI/CD project: **the only moving parts are the code and the pipeline**.

```
                       ┌──────────────────────────────────────────┐
  Browser  ───────────►│  Static UI (ui/index.html + css + js)    │
                       │  served by Spring Boot from the jar,     │
                       │  or by nginx in the split deployment     │
                       └───────────────────┬──────────────────────┘
                                           │ fetch() JSON over HTTP
                                           ▼
                       ┌──────────────────────────────────────────┐
                       │  TaskController      /api/v1/tasks/**    │  ← HTTP layer
                       │  MetaController      /api/v1/meta        │    status codes,
                       │  GlobalExceptionHandler                  │    validation, DTOs
                       └───────────────────┬──────────────────────┘
                                           ▼
                       ┌──────────────────────────────────────────┐
                       │  TaskService                             │  ← business rules
                       │  defaults, state machine, filters,       │    (the only place
                       │  pagination, statistics                  │     with real logic)
                       └───────────────────┬──────────────────────┘
                                           ▼
                       ┌──────────────────────────────────────────┐
                       │  TaskRepository (interface)              │  ← storage
                       │  InMemoryTaskRepository                  │    ConcurrentHashMap
                       │  (swap this for JPA/Mongo later)         │    + AtomicLong
                       └──────────────────────────────────────────┘
```

Two design decisions are worth noticing because they are what make the project testable and swappable:

1. **The service depends on the `TaskRepository` interface, not on the implementation.** Replacing the in-memory store with a real database means writing one new class. Nothing else changes. See [6.2](#62-swap-the-in-memory-store-for-a-real-database).
2. **The domain object is immutable** (a Java `record`). Updates are "copy with one field changed", so a request can never leave a task half-updated, and the object is safe to share between the Tomcat threads that handle concurrent requests.

### 1.4 Technology stack

| Layer | Choice | Version | Why this one |
| --- | --- | --- | --- |
| Language | Java | 17 (LTS) | Spring Boot 4 baseline; `release 17` bytecode even when a newer JDK runs the build |
| Framework | Spring Boot | 4.2.0 | Modular starters, embedded Tomcat, Actuator |
| JSON | Jackson 3 | via `spring-boot-starter-webmvc` | Boot 4 default (`tools.jackson` packages); dates are ISO-8601 strings |
| Build | Maven | 3.10.2 via wrapper | The wrapper means CI and developers use the same Maven version |
| Validation | Jakarta Bean Validation | via `spring-boot-starter-validation` | Declarative rules on request bodies and query parameters |
| Tests | JUnit 5, Mockito, AssertJ, MockMvc | via `spring-boot-starter-test` + `spring-boot-starter-webmvc-test` | Boot 4 splits each technology's test support into its own module |
| Coverage | JaCoCo | 0.8.16 | Generates the report **and** fails the build below the threshold |
| Frontend | Vanilla HTML/CSS/JS | none | No build step, so nginx can serve the folder as-is |
| Container | Docker, multi-stage | - | ~190 MB runtime image (JRE 25 alpine), non-root user |
| Reverse proxy | nginx | 1.27 alpine | Serves the UI and proxies `/api` to the backend |
| CI/CD | GitHub Actions | - | Free for public repos, first-class Docker support |

### 1.5 Project structure

Every file is commented, including the configuration files. This is the map:

```
CICD_Project_Demo/
│
├── pom.xml                          # Maven build: dependencies, JaCoCo gate, packaging
├── mvnw, mvnw.cmd, .mvn/            # Maven wrapper (no local Maven installation needed)
│
├── Dockerfile                       # Backend image: multi-stage, non-root, healthcheck
├── docker-compose.yml               # Full stack: API (:8080) + nginx UI (:8081)
├── docker-compose.backend.yml       # API only, built without the UI
├── docker/
│   └── ui/
│       ├── Dockerfile               # Frontend image: nginx + static files
│       └── nginx.conf               # Serves the UI and proxies /api to the backend
│
├── .github/
│   ├── workflows/
│   │   ├── ci.yml                   # Build + test + coverage + smoke test + image build
│   │   └── docker-publish.yml       # Push images to GHCR and Docker Hub, optional deploy
│   └── scripts/
│       └── coverage-summary.py      # Turns the JaCoCo XML into a job-summary table
│
├── src/main/java/com/example/taskflow/
│   ├── TaskFlowApplication.java     # @SpringBootApplication entry point
│   ├── api/
│   │   ├── TaskController.java      # 7 endpoints under /api/v1/tasks
│   │   ├── MetaController.java      # GET /api/v1/meta (name, version, uptime)
│   │   ├── GlobalExceptionHandler.java  # exception -> HTTP status mapping
│   │   └── dto/                     # Request/response records + validation annotations
│   ├── bootstrap/TaskDataSeeder.java    # 4 sample tasks at startup (switchable)
│   ├── config/
│   │   ├── AppProperties.java       # Typed config: app.info.*, app.cors.*, app.seed-data
│   │   ├── ApplicationConfig.java   # Clock bean (makes time testable)
│   │   └── WebConfig.java           # CORS for cross-origin UI deployments
│   ├── domain/
│   │   ├── Task.java                # Immutable record + copy helpers
│   │   ├── TaskStatus.java          # Enum + lifecycle state machine
│   │   └── TaskPriority.java        # Enum
│   ├── exception/                   # TaskNotFoundException, InvalidTaskStateException
│   ├── repository/
│   │   ├── TaskRepository.java      # Storage abstraction
│   │   └── InMemoryTaskRepository.java  # ConcurrentHashMap implementation
│   └── service/
│       ├── TaskService.java         # All business rules
│       └── PageResult.java          # Framework-free pagination
│
├── src/main/resources/application.yml   # Port, Actuator, Jackson, app.* settings, logging
│
├── src/test/java/com/example/taskflow/
│   ├── TaskFlowApplicationTests.java         # Context loads
│   ├── domain/TaskStatusTest.java            # State machine matrix
│   ├── domain/TaskTest.java                  # Immutability and copy semantics
│   ├── repository/InMemoryTaskRepositoryTest.java
│   ├── service/TaskServiceTest.java          # Business rules, filters, stats
│   ├── service/PageResultTest.java           # Pagination edge cases
│   ├── api/TaskControllerTest.java           # HTTP contract with a mocked service
│   ├── api/GlobalExceptionHandlerTest.java   # The 500 fallback
│   ├── api/dto/DtoTest.java                  # Response mapping
│   ├── config/AppPropertiesTest.java         # Configuration binding
│   ├── bootstrap/TaskDataSeederTest.java     # Seeder is idempotent
│   └── integration/TaskApiIntegrationTest.java  # Real HTTP, real server
│
├── ui/                              # Single source of truth for the frontend
│   ├── index.html
│   ├── css/styles.css
│   └── js/{config.js, api.js, app.js}
│
├── .dockerignore                    # Keeps target/, .git/ and secrets out of the image
├── .gitattributes                   # LF line endings for CI/Docker, CRLF for *.cmd
└── .gitignore
```

Note how `ui/` is **not** inside `src/main/resources`. The Maven build copies it into `static/` when packaging ([pom.xml](pom.xml), profile `include-ui`), and the nginx image copies the same folder into its web root. One copy of the frontend, two ways to serve it.

### 1.6 REST API reference

Base path: `/api/v1`. All request and response bodies are JSON. Timestamps are ISO-8601 in UTC.

| # | Method | Path | What it does | Success | Failure modes |
| --- | --- | --- | --- | --- | --- |
| 1 | `GET` | `/api/v1/tasks` | List tasks with optional filters and pagination | `200` | `400` invalid filter or page |
| 2 | `GET` | `/api/v1/tasks/{id}` | Fetch one task | `200` | `404`, `400` non-numeric id |
| 3 | `POST` | `/api/v1/tasks` | Create a task | `201` + `Location` | `400` validation |
| 4 | `PUT` | `/api/v1/tasks/{id}` | Replace the editable fields | `200` | `400`, `404` |
| 5 | `PATCH` | `/api/v1/tasks/{id}/status` | Change the lifecycle status | `200` | `400`, `404`, `409` illegal transition |
| 6 | `DELETE` | `/api/v1/tasks/{id}` | Delete a task | `204` | `404` |
| 7 | `GET` | `/api/v1/tasks/stats` | Dashboard aggregates | `200` | - |
| 8 | `GET` | `/api/v1/meta` | App name, version, Java version, uptime | `200` | - |
| 9 | `GET` | `/actuator/health` | Liveness probe used by Docker and CI | `200` | `503` if down |

#### Query parameters for `GET /api/v1/tasks`

| Parameter | Type | Default | Notes |
| --- | --- | --- | --- |
| `status` | `TODO`, `IN_PROGRESS`, `DONE`, `ARCHIVED` | all | Unknown value returns `400` |
| `priority` | `LOW`, `MEDIUM`, `HIGH`, `CRITICAL` | all | Unknown value returns `400` |
| `q` | text | none | Case-insensitive, matches title **or** description |
| `page` | integer ≥ 0 | `0` | Negative values return `400` |
| `size` | integer 1..100 | `10` | Capped to protect the server from `?size=100000` |

Filters combine with AND. Results are ordered by id.

#### Every status code the API can return

| Code | When | Example |
| --- | --- | --- |
| `200` | Successful read or update | `GET /api/v1/tasks/1` |
| `201` | Resource created (with `Location`) | `POST /api/v1/tasks` |
| `204` | Deleted, no body | `DELETE /api/v1/tasks/1` |
| `400` | Validation failed, bad parameter, malformed JSON | `POST` with `{"title":""}` |
| `404` | Unknown task id, or unknown URL | `GET /api/v1/tasks/999` |
| `405` | Wrong HTTP verb for that URL | `PATCH /api/v1/tasks` |
| `409` | Illegal lifecycle transition | `ARCHIVED → TODO` |
| `415` | Body is not JSON | `POST` with `text/plain` |
| `500` | Unexpected server error (never leaks internals) | a bug |

All of them — including `405` and `415`, which are easy to forget — are produced by one class, [`GlobalExceptionHandler`](src/main/java/com/example/taskflow/api/GlobalExceptionHandler.java), and all of them return the same JSON shape.

#### Example requests

Create a task:

```bash
curl -i -X POST http://localhost:8080/api/v1/tasks \
  -H 'Content-Type: application/json' \
  -d '{
        "title": "Ship the release",
        "description": "Tag and publish the container image",
        "priority": "HIGH",
        "assignee": "Soumili",
        "dueDate": "2026-12-20"
      }'
```

```http
HTTP/1.1 201 Created
Location: http://localhost:8080/api/v1/tasks/1
Content-Type: application/json

{
  "id": 1,
  "title": "Ship the release",
  "description": "Tag and publish the container image",
  "status": "TODO",
  "priority": "HIGH",
  "assignee": "Soumili",
  "dueDate": "2026-12-20",
  "overdue": false,
  "allowedNextStatuses": ["IN_PROGRESS", "DONE", "ARCHIVED"],
  "createdAt": "2026-12-07T10:00:00Z",
  "updatedAt": "2026-12-07T10:00:00Z"
}
```

Move it forward:

```bash
curl -X PATCH http://localhost:8080/api/v1/tasks/1/status \
  -H 'Content-Type: application/json' -d '{"status":"IN_PROGRESS"}'
```

Try an illegal move (the task is already archived in this example):

```bash
curl -i -X PATCH http://localhost:8080/api/v1/tasks/1/status \
  -H 'Content-Type: application/json' -d '{"status":"TODO"}'
```

```http
HTTP/1.1 409 Conflict

{
  "timestamp": "2026-12-07T10:02:11.512Z",
  "status": 409,
  "error": "Conflict",
  "message": "Cannot change status from ARCHIVED to TODO. Allowed from ARCHIVED: []",
  "path": "/api/v1/tasks/1/status",
  "details": ["allowed: []"]
}
```

Send an invalid body:

```bash
curl -i -X POST http://localhost:8080/api/v1/tasks \
  -H 'Content-Type: application/json' -d '{"title":""}'
```

```http
HTTP/1.1 400 Bad Request

{
  "timestamp": "2026-12-07T10:03:44.101Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed for 1 field(s)",
  "path": "/api/v1/tasks",
  "details": ["title: title must not be blank"]
}
```

#### The lifecycle state machine

```
   TODO ──────────► IN_PROGRESS ──────────► DONE ──────────► ARCHIVED
    │                    │                   │
    │                    └──────────────────►│
    └───────────────────────────────────────►│
    ◄────────────────────┘ (reopen)
```

Legal transitions are defined in one place — [`TaskStatus.ALLOWED_TRANSITIONS`](src/main/java/com/example/taskflow/domain/TaskStatus.java). `ARCHIVED` is terminal. The API returns `allowedNextStatuses` on every task so the UI never has to duplicate this logic.

### 1.7 Why there is no database

Three reasons, all deliberate:

1. **A CI/CD tutorial should not require you to install Postgres.** The pipeline you are learning about is identical whether the data lives in a `HashMap` or in Oracle. Introducing a database would add a service container, health waits and credentials to every discussion.
2. **Tests stay fast and deterministic.** No Testcontainers, no flaky "database not ready" failures, no cleanup between tests. The whole suite runs in well under a minute.
3. **The seam is already there.** `TaskRepository` is an interface with six methods. Swapping in JPA is a one-class change ([6.2](#62-swap-the-in-memory-store-for-a-real-database)).

The trade-off is real and worth stating plainly: **data is lost when the process stops, and two replicas do not share state.** That is fine for a demo, and unacceptable for production. The README does not pretend otherwise.

### 1.8 Configuration reference

Everything configurable lives in [`application.yml`](src/main/resources/application.yml) and can be overridden by an environment variable, a profile file or a CLI argument — in that order of precedence.

| Setting | Env var | Default | What it does |
| --- | --- | --- | --- |
| `server.port` | `SERVER_PORT` | `8080` | HTTP port |
| `app.seed-data` | `APP_SEED_DATA` | `true` | Insert 4 sample tasks at startup |
| `app.info.name` | - | `TaskFlow API` | Name returned by `/api/v1/meta` |
| `app.info.version` | - | `1.0.0` | Version shown in the UI footer |
| `app.cors.allowed-origins` | - | localhost:3000/5173/8081/5500 | Origins allowed to call `/api/**` cross-origin |
| `logging.level.com.example.taskflow` | `LOG_LEVEL_APP` | `INFO` | Set to `DEBUG` for verbose application logs |
| `server.shutdown` | - | `graceful` | Let in-flight requests finish on `SIGTERM` |

Two ways to override without touching a file:

```bash
# Environment variable (the Docker way)
docker run -e SERVER_PORT=9090 -e APP_SEED_DATA=false -p 9090:9090 taskflow-api:1.0.0

# CLI argument (the local way)
./mvnw spring-boot:run -Dspring-boot.run.arguments="--server.port=9090 --app.seed-data=false"
```

---

## 2. How to run it locally

### 2.1 Prerequisites

| Tool | Version | Check with | Needed for |
| --- | --- | --- | --- |
| JDK | 17 or newer | `java -version` | Running and building |
| Maven | *not needed* | - | The `./mvnw` wrapper downloads it |
| Docker Desktop | 20.10+ | `docker --version` | The container sections only |
| Docker Compose | v2 | `docker compose version` | The compose sections only |
| curl | any | `curl --version` | Verifying the API by hand |

The Maven wrapper (`mvnw`, `mvnw.cmd`, `.mvn/`) pins Maven 3.9.9 and downloads it on first use, so your machine's Maven version can never differ from CI's. This is the same reason the `pom.xml` pins the Spring Boot version.

### 2.2 Quick start - backend and UI together

This is the fastest path. Spring Boot serves the API **and** the UI from one process.

```bash
git clone https://github.com/<your-username>/CICD_Project_Demo.git
cd CICD_Project_Demo

./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run
```

Wait for `Started TaskFlowApplication in 1.8 seconds`, then open:

* **UI** → <http://localhost:8080>
* **API** → <http://localhost:8080/api/v1/tasks>
* **Health** → <http://localhost:8080/actuator/health>

Stop it with `Ctrl+C`.

Prefer a jar? Build once, run anywhere:

```bash
./mvnw clean package            # produces target/taskflow-api-1.0.0.jar
java -jar target/taskflow-api-1.0.0.jar
```

### 2.3 Run the backend only

Sometimes you want an API without the frontend — for example to prove that the two layers are independent, or to point a different client at it.

```bash
./mvnw spring-boot:run -DskipUi=true
```

`-DskipUi=true` activates the `backend-only` Maven profile, which stops copying `ui/` into `static/`. The API works exactly as before; `GET /` now returns 404. That 404 is the proof that the UI is really not there.

To build a jar with the same property:

```bash
./mvnw clean package -DskipUi=true
java -jar target/taskflow-api-1.0.0.jar
```

### 2.4 Run the UI only, against a running backend

Useful when you are iterating on CSS or JavaScript and do not want to restart Spring Boot for every change.

**Terminal 1** — start the API:

```bash
./mvnw spring-boot:run
```

**Terminal 2** — serve the static folder on another port:

```bash
cd ui
npx --yes serve . -l 3000        # or: python -m http.server 3000
```

Now open <http://localhost:3000>. The UI is on a *different origin* than the API, so this is the case where CORS matters:

1. open [`ui/js/config.js`](ui/js/config.js) and set `apiBaseUrl: "http://localhost:8080"`;
2. the origin `http://localhost:3000` is already in `app.cors.allowed-origins`, so the preflight succeeds;
3. if you use a different port, add it to that list in [`application.yml`](src/main/resources/application.yml) and restart the backend.

> Forgot step 1? The browser console shows `CORS policy` errors and the UI shows "Cannot reach the API". That is the most common frontend mistake in a split deployment — see [7](#7-troubleshooting-index).

### 2.5 Docker: one container, API and UI together

```bash
# Build (first build downloads dependencies; later builds reuse cached layers)
docker build -t taskflow-api:1.0.0 .

# Run
docker run --rm -p 8080:8080 --name taskflow taskflow-api:1.0.0
```

Open <http://localhost:8080> — the UI is served from inside the jar, exactly like the `java -jar` case.

Check the health status Docker itself uses:

```bash
docker inspect --format='{{.State.Health.Status}}' taskflow
# healthy
```

### 2.6 Docker: the full stack with Docker Compose

This is the **split deployment**: two containers, two images, one network. The UI is served by nginx on port 8081 and nginx proxies `/api` to the backend container.

```bash
docker compose up --build
```

| URL | Served by | Notes |
| --- | --- | --- |
| <http://localhost:8081> | nginx container | The UI. Its `/api/*` calls are proxied to the backend |
| <http://localhost:8080> | Spring Boot container | The API directly, and the UI too (it is bundled) |

Useful commands:

```bash
docker compose ps                      # what is running
docker compose logs -f api             # follow the backend log
docker compose exec api sh             # shell inside the backend container
docker compose down                    # stop and remove
```

Notice in [`docker-compose.yml`](docker-compose.yml) that `web` declares `depends_on: api: condition: service_healthy`. Compose therefore waits for `/actuator/health` to return `UP` before starting nginx. Without that, the first page load would race the backend and show an error.

### 2.7 Docker: backend only

```bash
docker compose -f docker-compose.backend.yml up --build
```

This builds the image with `WITH_UI=false`, so the jar contains no `static/` folder:

```bash
curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8080/          # 404  (no UI)
curl -s http://localhost:8080/api/v1/tasks | head -c 200                 # 200  (API works)
```

### 2.8 Run the UI container against a local backend

If you want the nginx image but not the API container:

```bash
# 1. backend on the host
./mvnw spring-boot:run

# 2. UI container, telling it that "api" means "my host"
docker build -f docker/ui/Dockerfile -t taskflow-ui:1.0.0 .
docker run --rm -p 8081:80 --add-host api:host-gateway taskflow-ui:1.0.0
```

`--add-host api:host-gateway` is the piece people forget: `nginx.conf` proxies to `http://api:8080`, and inside a plain `docker run` there is no DNS entry called `api`. The flag maps that name to the host, where your `./mvnw spring-boot:run` is listening.

### 2.9 Ports at a glance

| Scenario | API | UI |
| --- | --- | --- |
| `./mvnw spring-boot:run` | 8080 | 8080 (same process) |
| `java -jar` | 8080 | 8080 |
| UI dev server + local API | 8080 | 3000 |
| `docker run taskflow-api` | 8080 | 8080 |
| `docker compose up` | 8080 | 8081 |
| `docker compose -f docker-compose.backend.yml up` | 8080 | - |

Port 8080 already taken? `-p 9090:8080` for Docker, `--server.port=9090` for the jar.

---

## 3. CI with GitHub Actions

### 3.1 What CI actually is

**Continuous Integration** means: every time somebody pushes code, a machine that is not your laptop builds it and runs its tests, and tells you whether it is safe to merge. Nothing more mystical than that.

Why it matters, in one sentence: *a test that only runs on your machine is a test that will be skipped exactly when it matters.* CI makes the check mandatory, visible and reproducible — the runner starts from a clean image, so "it worked on my machine because I had an old jar in `target/`" becomes impossible.

**Continuous Delivery/Deployment (CD)** is the next step: if CI passes, build an artifact (here: a container image), publish it, and optionally deploy it. That is [Section 5](#5-build-and-push-a-docker-image-with-github-actions).

### 3.2 The vocabulary you need

| Term | Meaning in this repository |
| --- | --- |
| **Workflow** | One YAML file in `.github/workflows/`. Here: `ci.yml` and `docker-publish.yml` |
| **Event / trigger** | What starts a workflow: a push, a pull request, a tag, a schedule, a manual click |
| **Job** | A group of steps that run on **one** runner. Jobs run in parallel unless you declare `needs:` |
| **Step** | One command or one reusable action inside a job. Steps run in order and share the workspace |
| **Runner** | The fresh virtual machine that executes a job. `ubuntu-latest` here |
| **Action** | A reusable step published by GitHub or the community, e.g. `actions/checkout@v7` |
| **Artifact** | A file a job uploads so you can download it from the run page (coverage HTML, test reports, the jar) |
| **Cache** | Saved directories between runs, keyed by a hash. Here: `~/.m2` and Docker layers |
| **Secret** | An encrypted value stored in the repository settings, injected at runtime, never printed |
| **Matrix** | Running the same job several times with different parameters. Here: one build for the api image, one for the ui image |
| **Concurrency** | A group that ensures only one run per branch is active, so old pushes get cancelled |
| **Required check** | A job that branch protection forces to pass before a pull request can merge |

### 3.3 Anatomy of a workflow file

Every workflow has the same skeleton. Read this once and the rest of the file becomes obvious:

```yaml
name: Human readable name shown in the Actions tab

on:                  # 1. WHEN does it run?
  push:
    branches: [main]

permissions:         # 2. WHAT is it allowed to do with the repo?
  contents: read

env:                 # 3. Shared variables for all jobs
  JAVA_VERSION: '17'

jobs:                # 4. WHAT does it do?
  build:             #    job id (used by `needs:`)
    runs-on: ubuntu-latest
    steps:           #    each step is a command or an action
      - uses: actions/checkout@v7
      - run: echo "hello"
```

Three habits that prevent 90% of YAML pain:

* **Indentation is syntax.** Two spaces, never tabs. A misplaced `-` silently changes meaning.
* **Quote nothing you do not have to, but always quote `${{ }}` expressions used inside strings.**
* **Validate before pushing.** GitHub shows a red X on the file if the YAML is invalid; you can also run `python -c "import yaml,sys;yaml.safe_load(open('.github/workflows/ci.yml'))"` locally.

### 3.4 Walkthrough of `ci.yml`

Open [`.github/workflows/ci.yml`](.github/workflows/ci.yml) next to this section.

**Triggers.** The workflow runs on pushes to `main`/`develop`, on pull requests targeting those branches, and on demand:

```yaml
on:
  push:
    branches: [main, develop]
    paths-ignore: ['**.md', 'docs/**']    # a README typo does not need a 6 minute build
  pull_request:
    branches: [main, develop]
  workflow_dispatch: {}
```

`paths-ignore` is a small optimisation with a real benefit: documentation changes stop consuming CI minutes, and the checks list stays meaningful.

**Concurrency.** Pushing three commits in a row normally starts three runs; the first two are already obsolete:

```yaml
concurrency:
  group: ci-${{ github.ref }}
  cancel-in-progress: true
```

**Job 1 — `build-and-test`.** Seven things happen, and each one exists for a reason:

| Step | Why it is there |
| --- | --- |
| `actions/checkout@v7` | Without it the runner has an empty directory |
| `actions/setup-java@v6` with `cache: maven` | Installs JDK 17 and caches `~/.m2`; the cache key is derived from `pom.xml`, so dependencies download only when the POM changes |
| `mvn -B -ntp verify` | **The core step.** Compile, test, coverage report, coverage gate. If any part fails, the job fails |
| `coverage-summary.py` | Converts `jacoco.xml` into a table on the run summary page ([Section 4.5](#45-where-the-coverage-numbers-appear)) |
| `upload-artifact` × 3 | Coverage HTML, test reports and the jar stay downloadable for 7–14 days |
| Smoke test | Boots the packaged jar and calls real endpoints |
| `docker-build` job | Builds the three images to prove the Dockerfiles still work |

The `-B` flag means batch mode (no ANSI progress bars, readable logs) and `-ntp` means "no transfer progress" (no thousand-line download log). Both are pure log hygiene.

**Why a smoke test after the tests pass?** Because they answer different questions. `mvn verify` proves the classes work; the smoke test proves *the artifact* works — that the jar has a manifest, that `application.yml` made it into the jar, that the UI resources were copied, that the port is right. It has caught more real-world breakage than any unit test.

```yaml
- name: Smoke test the packaged jar
  run: |
    set -euo pipefail
    JAR=$(find target -maxdepth 1 -name 'taskflow-api-*.jar' ! -name '*.original' | head -1)
    java -jar "$JAR" --server.port=8085 --app.seed-data=false > app.log 2>&1 &
    # poll /actuator/health for up to 60s, then POST / PATCH / GET real requests
```

Note the `! -name '*.original'`: Spring Boot's repackage step leaves the pre-repackage jar next to the executable one, and running that one produces a confusing `no main manifest attribute` error. The `find` filters it out.

**Job 2 — `docker-build`.** It declares `needs: build-and-test`, so it only starts when the tests are green. There is no point building an image for code that fails its own tests.

```yaml
- uses: docker/build-push-action@v6
  with:
    push: false                        # CI validates only
    cache-from: type=gha,scope=api     # reuse layers from previous runs
    cache-to: type=gha,mode=max,scope=api
```

### 3.5 Turn it on

1. **Push the repository to GitHub** (Actions is enabled automatically for every repo). This folder already carries one initial commit, so if you are working in place you only need the last two commands with your own URL; a downloaded copy needs all of them:

   ```bash
   git init
   git add .
   git commit -m "feat: TaskFlow API with CI/CD"
   git branch -M main
   git remote add origin https://github.com/<your-username>/CICD_Project_Demo.git
   git push -u origin main
   ```

2. **Open the Actions tab.** The first run starts within seconds. A workflow only appears in the sidebar after it has run at least once, or if you open it by name.

3. **Watch it.** Click the run → click `build-and-test` → each step expands into its log.

4. **Download something.** Scroll to the bottom of the run page: `jacoco-report`, `surefire-reports` and `taskflow-api-jar` are attached as artifacts.

5. **Read the summary.** The run page's top section shows the coverage table that `coverage-summary.py` wrote — no download needed.

### 3.6 Reading a run like a developer

| Symptom | Where to look | Typical cause |
| --- | --- | --- |
| Red X on `build-and-test` in ~40 s | The `mvn verify` step | Compilation error, or a test assertion |
| Red X in ~10 s | The `checkout` step | The workflow file references a branch that does not exist |
| Red X only on pull requests | The trigger block | `pull_request` targets `main` but your PR targets `develop` |
| Yellow dot forever | The run page | A step is waiting on input, or the runner is queued |
| Green, but no artifacts | The upload steps | A step earlier used `if: always()` incorrectly, or the path is wrong |

Click the failing step and read **from the bottom up**: Maven prints the summary last, and the actual `expected X but was Y` is usually within the final 30 lines.

### 3.7 Make the checks mandatory

CI that nobody is forced to pass is decoration. Two clicks:

1. Repository → **Settings** → **Branches** → **Add branch protection rule** (or *Rulesets* on newer repos).
2. Branch name pattern: `main`. Enable:
   * **Require a pull request before merging**
   * **Require status checks to pass before merging** → search for `Build, test and coverage` and `Docker image builds`
   * **Require branches to be up to date before merging** (optional, stricter)

From then on, a red pipeline physically blocks the merge button. This is the single most valuable five minutes in this whole document.

### 3.8 Customising the pipeline

| Goal | Change |
| --- | --- |
| Use Java 21 | `env.JAVA_VERSION: '21'` in `ci.yml` **and** `<java.version>21</java.version>` in `pom.xml`, plus the image tags in the `Dockerfile` |
| Also run on `feature/**` branches | add `- 'feature/**'` to `push.branches` |
| Run nightly | add `schedule: [{ cron: '0 2 * * *' }]` (02:00 UTC daily) |
| Skip CI for a commit | put `[skip ci]` in the commit message |
| Speed up Maven | the `cache: maven` in `setup-java` already does most of it; `mvn -o` (offline) helps only after a warm cache |
| Add a linter | add a step `mvn -B checkstyle:check` after `verify`, and add the plugin to `pom.xml` |
| Split tests from packaging | replace `mvn verify` with `mvn test` + `mvn package -DskipTests`, in two steps |

### 3.9 CI minutes

Public repositories get unlimited Actions minutes on standard runners. Private repositories get a monthly quota (2,000 minutes on the free plan), and a full run of this pipeline takes roughly **4–6 minutes** with a warm Maven cache. Two habits keep it cheap:

* `concurrency.cancel-in-progress` stops obsolete runs.
* `paths-ignore` stops documentation-only runs.

---

## 4. Tests and coverage with GitHub Actions

### 4.1 The test strategy in this repository

Coverage is a **means**, not a goal. The way to reach 90% without writing meaningless assertions is to test each layer at the level where it is cheapest to test. This project uses four levels:

| Level | Class | What it proves | Speed |
| --- | --- | --- | --- |
| **Unit** | `TaskStatusTest`, `TaskTest`, `PageResultTest`, `TaskServiceTest`, `DtoTest` | The rules: state machine, defaults, normalisation, filters, pagination maths, statistics | milliseconds, no Spring |
| **Repository** | `InMemoryTaskRepositoryTest` | The store behaves like a store: ordering, upsert, delete semantics, id sequence | milliseconds |
| **Slice** | `TaskControllerTest` | The HTTP contract: status codes, headers, JSON shape, validation messages, CORS | ~2 s, no database |
| **Integration** | `TaskApiIntegrationTest` | Everything together over real HTTP: create → read → update → transition → stats → delete | ~3 s, real Tomcat |
| **Bootstrap** | `TaskFlowApplicationTests`, `AppPropertiesTest`, `TaskDataSeederTest`, `GlobalExceptionHandlerTest` | The wiring: context loads, config binds, seeder is idempotent, the 500 fallback does not leak internals | ~2 s |

That is **12 test classes** covering 8 endpoints, every error path (400, 404, 405, 409, 415, 500) and the whole lifecycle matrix.

### 4.2 Run the tests locally

```bash
./mvnw test              # tests only, no coverage gate
./mvnw verify            # tests + JaCoCo report + coverage gate  <-- what CI runs
```

Run a single class:

```bash
./mvnw test -Dtest=TaskServiceTest
./mvnw test -Dtest='TaskControllerTest#listReturnsPage'
```

See the human-readable coverage report:

```bash
./mvnw verify
# then open target/site/jacoco/index.html in a browser
```

On Windows the file is at `target\site\jacoco\index.html`.

### 4.3 How JaCoCo works

JaCoCo is not a plugin that "measures coverage" by magic. It works in four steps, and knowing them makes the configuration obvious:

1. **Instrument.** `jacoco:prepare-agent` adds `-javaagent:.../jacocoagent.jar` to the JVM that runs the tests (that is what `@{argLine}` in the Surefire configuration is for).
2. **Record.** While tests execute, the agent writes which probes were hit to `target/jacoco.exec`. A probe is a small marker inserted at every branch and every line.
3. **Report.** `jacoco:report` reads the `.exec` file plus the compiled classes and produces HTML, XML and CSV in `target/site/jacoco/`.
4. **Check.** `jacoco:check` compares the numbers against your thresholds and **fails the build** if they are too low.

Step 4 is the part that turns coverage from a nice chart into an actual gate. From [`pom.xml`](pom.xml):

```xml
<execution>
    <id>coverage-check</id>
    <phase>verify</phase>
    <goals><goal>check</goal></goals>
    <configuration>
        <rules>
            <rule>
                <element>BUNDLE</element>
                <limits>
                    <limit><counter>LINE</counter><value>COVEREDRATIO</value>
                           <minimum>${coverage.line.minimum}</minimum></limit>
                    <limit><counter>BRANCH</counter><value>COVEREDRATIO</value>
                           <minimum>${coverage.branch.minimum}</minimum></limit>
                </limits>
            </rule>
        </rules>
        <excludes>
            <exclude>com/example/taskflow/TaskFlowApplication.class</exclude>
        </excludes>
    </configuration>
</execution>
```

When the gate fails, the build fails with a message like:

```
Rule violated for bundle taskflow-api: lines covered ratio is 0.88, but expected minimum is 0.90
```

### 4.4 The 90% gate

| Counter | Threshold | Where |
| --- | --- | --- |
| Lines | **90%** | `<coverage.line.minimum>` in `pom.xml` |
| Branches | **85%** | `<coverage.branch.minimum>` in `pom.xml` |

Two knobs, one place. To tighten them, change the properties — never the `<minimum>` values inline, so there is a single source of truth:

```xml
<coverage.line.minimum>0.95</coverage.line.minimum>
<coverage.branch.minimum>0.90</coverage.branch.minimum>
```

Two deliberate exclusions, both defensible:

* **`TaskFlowApplication`** — the class contains only `main()`, which can only be "covered" by starting a real server. Excluding a bootstrap class is standard practice; excluding business logic is not.
* **Nothing else.** Every controller, service, DTO and repository method is measured.

Branch coverage is the harder number, and it is the one that actually finds bugs. It asks: *for every `if`, did the tests take both paths?* This repository reaches it by testing behaviour, not by chasing a percentage — for example `TaskServiceTest.overdueOnlyForOpenTasks` covers all five combinations of (due date past/future/null) × (status open/closed).

### 4.5 Where the coverage numbers appear

**Locally:** `target/site/jacoco/index.html` — a clickable tree, drill down to the exact red line.

**In CI, three places:**

1. **The job summary.** The step `Publish coverage summary` runs [`coverage-summary.py`](.github/scripts/coverage-summary.py), which parses `jacoco.xml` and writes a Markdown table to `$GITHUB_STEP_SUMMARY`. On this repository it currently reads:

   | Metric | Covered | Total | Coverage | Gate |
   | --- | ---: | ---: | ---: | :---: |
   | Lines | 324 | 326 | **99.4%** | OK (min 90%) |
   | Branches | 82 | 82 | **100.0%** | OK (min 85%) |

   The two uncovered lines are inside the `main()` method of `TaskFlowApplication`, which the gate excludes on purpose. Your exact counts can differ by a line or two between JDKs; the gate, not the percentage, is what CI enforces.

2. **The `jacoco-report` artifact.** Download it, unzip, open `index.html` — the same report you see locally.

3. **The build itself.** A failed `jacoco:check` turns the whole job red, which is what blocks a merge once branch protection is on.

The script is ~120 lines of standard-library Python: no third-party action, nothing to trust but the code you can read. It also writes `line_coverage` and `branch_coverage` as step outputs, so a later step could use them (for a badge, a Slack message, a release note).

### 4.6 When the gate fails

Read the report, do not guess. The HTML report lists the missed lines per class, and the "Missed Branches" column shows exactly which condition was never false.

The three usual causes:

| Cause | Fix |
| --- | --- |
| A new `if` with only one path tested | Add the missing case to the existing test class — usually two lines |
| A new endpoint with no test | Copy an existing `@Test` in `TaskControllerTest`, change the URL and the assertion |
| An exception handler never triggered | Use `assertThatThrownBy` in a service test, or a standalone MockMvc like `GlobalExceptionHandlerTest` |

Practical workflow:

```bash
./mvnw verify                                  # see which counter failed
# open target/site/jacoco/index.html -> red lines
./mvnw test -Dtest=TaskServiceTest             # iterate on one class
./mvnw verify                                  # confirm the gate passes
```

Do **not** lower the threshold to make a build green. Lowering the gate is how a team ends up with 40% coverage and a green pipeline. If a specific class genuinely cannot be tested (generated code, a `main` method), exclude that class explicitly and say why in a comment — as this project does for `TaskFlowApplication`.

### 4.7 Optional: a coverage badge

A badge is a one-line README addition, but it needs a service that knows your numbers. With [Codecov](https://about.codecov.io/):

```yaml
- name: Upload coverage to Codecov
  uses: codecov/codecov-action@v4
  with:
    files: target/site/jacoco/jacoco.xml
    token: ${{ secrets.CODECOV_TOKEN }}   # from codecov.io after linking the repo
```

Then `![coverage](https://codecov.io/gh/<owner>/<repo>/branch/main/graph/badge.svg)` in the README. The CI badge itself needs no service:

```markdown
![CI](https://github.com/<owner>/<repo>/actions/workflows/ci.yml/badge.svg)
```

---

## 5. Build and push a Docker image with GitHub Actions

### 5.1 Image versus container

* An **image** is an immutable file system snapshot plus metadata (entrypoint, environment, healthcheck). `taskflow-api:1.0.0`.
* A **container** is a running process created from that image. `docker run taskflow-api:1.0.0`.
* A **registry** stores images so other machines can pull them. `ghcr.io` (GitHub) and `docker.io` (Docker Hub).

The pipeline in this section produces two images from one commit and pushes them to both registries.

### 5.2 The Dockerfile, explained

Open [`Dockerfile`](Dockerfile). It has two stages.

**Stage 1 — build.** A full JDK and Maven compile the code:

```dockerfile
FROM maven:3.10.0-eclipse-temurin-27 AS build
WORKDIR /workspace

COPY pom.xml ./
RUN mvn -B -ntp dependency:go-offline      # <-- the important line

COPY src ./src
COPY ui ./ui
RUN mvn -B -ntp clean package -DskipTests
```

The builder runs JDK 27, but `<release>17</release>` in `pom.xml` makes it emit Java 17 bytecode — the same bytecode a JDK 17 build produces. The runtime image below is a Java 25 JRE, which runs a Java 17 class file unchanged. Newer tooling, same target.

Why copy `pom.xml` and download dependencies *before* copying the sources? Because Docker caches each layer by the checksum of its inputs. As long as `pom.xml` is unchanged, the dependency layer is reused even when every Java file changed. Editing one controller then rebuilds in ~15 seconds instead of ~6 minutes. This is the single most effective Docker optimisation for JVM projects.

`-DskipTests` deserves a comment: the tests already ran in CI, and running them again inside the image build would double the pipeline time for no extra signal. If you prefer a self-verifying image, delete the flag.

**Stage 2 — runtime.** A JRE-only image that contains nothing but the jar:

```dockerfile
FROM eclipse-temurin:25-jre-alpine AS runtime
RUN addgroup -S app && adduser -S -G app app
WORKDIR /app
COPY --from=build --chown=app:app /workspace/app.jar /app/app.jar
USER app
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
    CMD wget -q -O - http://127.0.0.1:8080/actuator/health | grep -q '"status":"UP"' || exit 1
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
```

The `COPY` deliberately names one file instead of using a wildcard: `spring-boot:repackage` leaves two jars in `target/` (the executable one and `taskflow-api-1.0.0.jar.original`), so `COPY target/taskflow-api-*.jar` would match both and fail with *destination is not a directory*. Stage 1 therefore renames the executable jar to `/workspace/app.jar` first.

Five decisions worth understanding:

| Decision | Why |
| --- | --- |
| **Two stages** | The builder is ~600 MB; the runtime is ~190 MB. Only the jar crosses over |
| **JRE, not JDK** | The container has no compiler, which removes a class of attacks and saves ~200 MB |
| **Non-root user** | A compromised process inside a root container has far more power. `USER app` costs one line |
| **`HEALTHCHECK`** | `docker ps` shows `healthy`, compose can wait for it, and an orchestrator can restart a stuck container |
| **`exec java`** | Without `exec`, `sh` stays PID 1 and does not forward `SIGTERM`, so `docker stop` kills the JVM instead of shutting it down gracefully |

The `--start-period=40s` matters in practice: Spring Boot needs a few seconds to boot, and without a grace period the healthcheck would mark a perfectly good container as unhealthy on a slow machine.

### 5.3 The UI image and the reverse proxy

The frontend is its own image ([`docker/ui/Dockerfile`](docker/ui/Dockerfile)): nginx plus the static files. There is no Node, no build step, no `npm install`.

```dockerfile
FROM nginx:1.27-alpine
COPY docker/ui/nginx.conf /etc/nginx/conf.d/default.conf
COPY ui/ /usr/share/nginx/html/
```

[`docker/ui/nginx.conf`](docker/ui/nginx.conf) does three things: serves the files, proxies `/api/**` to `http://api:8080`, and adds a few headers (`X-Content-Type-Options`, `X-Frame-Options`, gzip). Because the browser only ever talks to nginx, the frontend and backend are on the **same origin** — so no CORS configuration is needed in this topology at all.

Two details that look small and are not:

* `location /api/ { proxy_pass http://api:8080; }` — with no URI after the host, nginx forwards the original path *and query string* untouched.
* `index.html` is served with `Cache-Control: no-store`. Without it, users keep an old UI after a deploy and report "bugs" you already fixed.

### 5.4 Build and run the images locally

```bash
# Backend, UI bundled
docker build -t taskflow-api:1.0.0 .
docker run --rm -p 8080:8080 taskflow-api:1.0.0

# Backend, API only
docker build -t taskflow-api:slim --build-arg WITH_UI=false .
docker run --rm -p 8080:8080 taskflow-api:slim

# Frontend
docker build -f docker/ui/Dockerfile -t taskflow-ui:1.0.0 .
docker run --rm -p 8081:80 --add-host api:host-gateway taskflow-ui:1.0.0

# Both, wired together
docker compose up --build
```

Compare the sizes — this is the payoff of the multi-stage build:

```bash
docker images | grep taskflow
```

### 5.5 Registries: GHCR and Docker Hub

| | GHCR (`ghcr.io`) | Docker Hub (`docker.io`) |
| --- | --- | --- |
| Authentication | Built-in `GITHUB_TOKEN` | Username + access token |
| Secrets needed | **none** | `DOCKER_USERNAME`, `DOCKER_PASSWORD` |
| Image name | `ghcr.io/<owner>/<repo>-api` | `<dockerhub-user>/taskflow-api` |
| Good for | Private repos, same-org deploys | Public distribution, `docker pull` anywhere |

This project pushes to **both**, and the Docker Hub half is optional: if the secrets are missing, that login step is skipped and the GHCR push still succeeds. That means a fresh fork of this repository works immediately without configuring anything.

### 5.6 Docker Hub account and access token

This is the part of the pipeline people most often get wrong, so it is written as a checklist. The publish workflow reads exactly **two** repository secrets:

| Secret | What it holds | Where the workflow uses it |
| --- | --- | --- |
| `DOCKER_USERNAME` | Your Docker Hub account name exactly as it appears on hub.docker.com (lowercase) | `docker login --username`, and the image namespace `docker.io/<username>/taskflow-api` |
| `DOCKER_PASSWORD` | A Docker Hub **personal access token** with Read & Write permission | `docker login --password-stdin` |

Both must exist. If neither does, the Docker Hub half of the pipeline is skipped and the images still go to GHCR, so a fresh fork works without configuring anything. If only one exists, the workflow stops on its "Check Docker Hub secrets are a complete pair" step with a message naming the missing one, instead of failing later with a cryptic 401.

#### Why `DOCKER_PASSWORD` must be a token, not your password

| Reason | What it means in practice |
| --- | --- |
| Revocable | If the token leaks, revoke it and create another; your account password never changes |
| Scoped | Read & Write is enough to push; the token cannot change account settings or billing |
| 2FA-compatible | Docker Hub refuses password logins from non-interactive clients when 2FA is enabled |
| Auditable | Docker Hub shows when each token was created and last used |

GitHub masks secret values in logs as `***`, but a secret is only as safe as the places you paste it: never put the token in `pom.xml`, a Dockerfile, `application.yml`, a compose file or this README.

#### Step 1 — confirm your username

Sign in at <https://hub.docker.com>. Your username is in the top-right menu and in the URL of your profile. It is also the namespace of every image you push:

```text
docker.io/<DOCKER_USERNAME>/taskflow-api
docker.io/<DOCKER_USERNAME>/taskflow-ui
```

Keep it lowercase. Docker image names may not contain uppercase letters, and a mismatch between the secret and the real account produces `denied: requested access to the resource is denied`.

#### Step 2 — create the access token

1. Sign in at <https://hub.docker.com>, then open <https://app.docker.com/settings/personal-access-tokens> — or navigate: avatar (top right) → **Account settings** → **Personal access tokens**. Older screenshots show this under *Account settings → Security*; it is the same page.
2. Select **Generate new token**.
3. **Description**: `github-actions-taskflow`. That is what you will recognise in the token list later.
4. **Expiration date**: *None* is fine for a demo; 90 days is the better habit. An expired token makes the pipeline fail with `unauthorized`, so put the date in your calendar.
5. **Access permissions** → repository permission **Read & Write** (labelled *Repo Read & Write* in the newest UI). Read-only can pull but not push; Delete is more than this pipeline needs.
6. Select **Generate**, then copy the token (`dckr_pat_...`) immediately. It is displayed once and cannot be retrieved later — if you lose it, delete the token and create another.

Two prerequisites that block the button or the push:

- Your Docker Hub email must be **verified**; an unverified account cannot create a token.
- The account must own the namespace you push to: `<DOCKER_USERNAME>/taskflow-api` is created under *your* account on the first push.

#### Step 3 — prove the credentials locally

Run the same two commands the workflow runs, on your own machine. If this push works, the pipeline will work.

```bash
# 1. Log in. Paste the token when Docker asks for a password.
docker login --username <your-dockerhub-username>

# 2. Build and push the API image under your namespace.
docker build -t <your-dockerhub-username>/taskflow-api:local .
docker push <your-dockerhub-username>/taskflow-api:local
```

For scripts and CI logs, the non-interactive form is safer because the token never appears in the command line:

```bash
echo "$DOCKER_TOKEN" | docker login --username <your-dockerhub-username> --password-stdin
```

The first push creates the repository automatically on a personal account. Refresh <https://hub.docker.com/repositories> and you should see `taskflow-api` with the `local` tag. Remove the local tag afterwards if you do not want a stray tag in the list:

```bash
docker rmi <your-dockerhub-username>/taskflow-api:local
```

Now hand that pair to the workflow: [5.7 Add the two secrets to GitHub](#57-add-the-two-secrets-to-github-click-by-click).

### 5.7 Add the two secrets to GitHub, click by click

A secret is an encrypted value that lives in the repository settings and is injected into a workflow at run time. The publish workflow reads exactly two of them:

| Secret | Value you paste | Where the workflow uses it |
| --- | --- | --- |
| `DOCKER_USERNAME` | your Docker Hub username, lowercase | `docker login --username`, and the image namespace `docker.io/<username>/taskflow-api` |
| `DOCKER_PASSWORD` | the `dckr_pat_...` access token created in [5.6](#56-docker-hub-account-and-access-token) | `docker login --password-stdin` |

#### Before you start

- You need **admin** rights on the repository — the person who created it has them. Without admin the **Settings** tab is not shown at all, and nobody can add the secret on your behalf.
- Keep the username and the token from the two steps above at hand. The token is shown by Docker Hub exactly once.
- Add the secrets to **this repository**, not to your account and not to a fork.

#### The click-by-click version

1. Open the repository in a browser: `https://github.com/<owner>/<repo>`. Check the URL — you must be on the repository page, not on your personal dashboard.
2. Click **Settings** in the repository's top navigation bar. (Not the gear icon in your account menu, which opens account settings.)
3. In the left sidebar, scroll down to **Secrets and variables** and click **Actions**.
   The page has two tabs side by side: **Secrets** and **Variables**. You want **Secrets**.
4. Click the green **New repository secret** button in the top right.
   If the button instead reads *New repository variable*, you are on the **Variables** tab. A variable is stored as plain text and `${{ secrets.* }}` never reads it — this is the most common "but I added the secret" mistake.
5. In **Name** type `DOCKER_USERNAME`, uppercase, exactly as written. Names are case-sensitive.
6. In **Secret** paste your Docker Hub username. No quotes, no leading or trailing space, no newline.
7. Click **Add secret**. The page returns to the list.
8. Repeat steps 4–7 once more with **Name** `DOCKER_PASSWORD` and **Secret** set to the `dckr_pat_...` token.

The list then shows both names with an "Updated just now" note. That is all the confirmation GitHub gives: **once saved, a secret's value can never be displayed again** — only replaced or deleted. If you pasted the wrong thing, click the name, choose **Update**, and paste it again.

Nothing else has to be switched on. Repository secrets are available to every job of every workflow in the repository, and their values are masked as `***` in the logs.

#### Check from the terminal instead (optional)

The [GitHub CLI](https://cli.github.com) does the same thing and prints names only:

```bash
gh secret set DOCKER_USERNAME --body "your-dockerhub-username"
gh secret set DOCKER_PASSWORD --body "dckr_pat_xxxxxxxxxxxxxxxxxxxxx"
gh secret list                  # names and timestamps - never the values
```

`gh` targets the repository of the current directory; from elsewhere add `--repo <owner>/<repo>`.

`--body` leaves the token in your shell history and in `ps` output. Both are avoidable by reading it from a file, or by letting `gh` prompt for it:

```bash
gh secret set DOCKER_PASSWORD < ~/dockerhub-token.txt   # the file must not end with a newline
gh secret set DOCKER_PASSWORD                            # prompts; input is hidden
```

#### Trigger a run and read the logs

Publishing runs when code lands on `main` or when you push a version tag:

```bash
git tag v1.0.0 && git push origin v1.0.0     # :1.0.0, :1.0, :latest
```

You can also start it by hand: **Actions** → **Publish Docker images** → **Run workflow**. The `publish` job prints these lines when the secrets were found:

```text
Docker Hub publishing enabled for user 'your-dockerhub-username'.
Log in to Docker Hub                      (the step must not say "skipped")
docker.io/your-dockerhub-username/taskflow-api:latest
```

The `verify-image` job then asks Docker Hub for the manifest of the exact sha tag (`docker buildx imagetools inspect`), which turns "the push step was green" into "the registry really serves this image".

Both images reach both registries with the same tags:

| Git event | Tags | Docker Hub example |
| --- | --- | --- |
| push to `main` | `main`, `sha-abc1234`, `latest` | `docker.io/<user>/taskflow-api:latest` |
| tag `v1.2.3` | `1.2.3`, `1.2`, `latest` | `docker.io/<user>/taskflow-api:1.2.3` |

If the login step says **skipped**, the workflow saw an empty value — see [5.12](#512-docker-hub-rotating-and-troubleshooting-the-secrets).

#### Five reasons a secret "does not work"

| Symptom | Cause | Fix |
| --- | --- | --- |
| Login skipped, `gh secret list` shows the secret | You created a **variable**, or stored it on an **environment** | Recreate it on the **Secrets** tab at repository level |
| Login skipped although the secret is listed | You are on a fork or a copy: secrets are per repository and are never duplicated with it | Add them again in the repository that actually runs the workflow |
| `unauthorized: incorrect username or password` | The token was pasted with a trailing newline or space, or it was revoked | Update the secret; create a new token if needed |
| `denied: requested access to the resource is denied` | Token scope is Read-only, or `DOCKER_USERNAME` is not the account that owns the token | Recreate the token with **Read & Write**; fix the username |
| `malformed HTTP Authorization header` | The stored value is not a plain string: a trailing newline from a paste or from `gh secret set NAME < file`, a stray space, or the quotes around it | Re-save both secrets by hand. The workflow trims whitespace and quotes before login, so a run started after this fix succeeds, but the stored value should still be corrected |

Two more things worth knowing:

- **Pull requests from forks never receive secrets.** GitHub withholds them, so a login step cannot run there. This project's publish workflow runs only on `main` and on tags, which sidesteps the issue.
- **Environment secrets need a matching `environment:` in the job.** The `deploy` job declares `environment: production`, so `SSH_HOST`, `SSH_USER` and `SSH_KEY` may live at repository level or on that environment. The two Docker Hub secrets must be at repository level, because the `publish` job declares no environment. `ENABLE_DEPLOY`, which switches deployment on, is a **variable**, not a secret: it is a boolean flag visible in logs, and there is nothing to hide.

### 5.8 Walkthrough of `docker-publish.yml`

Open [`.github/workflows/docker-publish.yml`](.github/workflows/docker-publish.yml). Three jobs.

**Triggers.** Publishing is a release action, so it does not run on pull requests:

```yaml
on:
  push:
    branches: [main]
    tags: ['v*.*.*']       # v1.2.3 -> versioned images
  workflow_dispatch: {}
```

**Job `publish` — a matrix over two images.** The same steps run twice, once per entry:

```yaml
strategy:
  fail-fast: false
  matrix:
    image:
      - { name: api, dockerfile: ./Dockerfile }
      - { name: ui,  dockerfile: ./docker/ui/Dockerfile }
```

`fail-fast: false` means a broken UI image does not hide the API result — you see both outcomes in one run.

**Logins.** GHCR uses the built-in token. Docker Hub is conditional, using `env` in the `if` because the `secrets` context is not available in a step-level `if`:

```yaml
env:
  DOCKER_USERNAME: ${{ secrets.DOCKER_USERNAME }}
  DOCKER_PASSWORD: ${{ secrets.DOCKER_PASSWORD }}   # an access token

- name: Log in to Docker Hub
  if: env.DOCKER_USERNAME != '' && env.DOCKER_PASSWORD != ''
  uses: docker/login-action@v4
  with:
    username: ${{ env.DOCKER_USERNAME }}
    password: ${{ env.DOCKER_PASSWORD }}
```

Both halves are checked on purpose: a username without a token would make the step run and fail with a 401. A dedicated "Check Docker Hub secrets are a complete pair" step before the logins turns that into a one-line message naming the missing secret, and prints a notice when Docker Hub is simply not configured.

Between those two steps sits **Normalise Docker Hub credentials**. A secret is stored byte for byte, so a trailing newline from a paste — or quotes copied along with the token — ends up inside the value Docker uses to build `Authorization: Basic base64(user:pass)`, and Docker Hub rejects that header as `malformed HTTP Authorization header`. The step strips whitespace and quotes, warns when it had to, fails when a secret turns out to be empty, re-masks the token, and exposes the clean values as step outputs; the login and the Docker Hub image name both use those instead of the raw secrets.

Right after it, **Check the Docker Hub credentials directly** asks `auth.docker.io` for a token with the same pair and prints the HTTP status: `200` means the credentials are valid, `401` means the token is expired, revoked or belongs to a different account, and `400` means Docker Hub still could not parse the value. It also prints the length of each value, so an empty secret is visible at a glance. That replaces the daemon's single opaque sentence with a named cause.

The same two variables name the Docker Hub images, `${DOCKER_USERNAME}/taskflow-api` and `${DOCKER_USERNAME}/taskflow-ui`. When the secrets are absent the Docker Hub entry is an empty string, so the image list contains GHCR only and nothing tries to push anonymously.

**Tags.** `docker/metadata-action` derives tags from the git ref, so you never write `if tag == ...` yourself:

| Git event | Tags produced |
| --- | --- |
| push to `main` | `main`, `sha-abc1234`, `latest` |
| tag `v1.2.3` | `1.2.3`, `1.2`, `latest` |
| pull request | `pr-42` (not used here, publish does not run on PRs) |

**Build and push.** Two platforms, GHA cache, no provenance attestation:

```yaml
with:
  platforms: linux/amd64,linux/arm64
  push: true
  tags: ${{ steps.meta.outputs.tags }}
  cache-from: type=gha,scope=${{ matrix.image.name }}
  cache-to: type=gha,mode=max,scope=${{ matrix.image.name }}
```

`linux/arm64` is what makes the image run natively on Apple Silicon laptops and on ARM cloud instances. QEMU emulates the foreign architecture during the build; it is slower, which is exactly why the layer cache matters here.

**Job `verify-image`.** It pulls the image that was *just published* and runs it. When Docker Hub is configured it first asks Docker Hub for the manifest of the exact sha tag (`docker buildx imagetools inspect`), so a push that silently went nowhere still fails the pipeline. This catches the failure mode where an image builds but cannot start — a missing `ENTRYPOINT`, a port mismatch, a broken healthcheck. Publishing a broken image is worse than not publishing at all.

**Job `deploy`.** Disabled unless you opt in with a repository **variable** (not a secret) named `ENABLE_DEPLOY=true`. It needs `SSH_HOST`, `SSH_USER` and `SSH_KEY` secrets. If you do not have a server, ignore it; the pipeline is complete without it.

### 5.9 Pull and run the published image

After the first successful run on `main`:

```bash
# GHCR (public packages can be pulled anonymously; private ones need a login)
docker login ghcr.io -u <your-username>          # password: a PAT with read:packages
docker pull ghcr.io/<owner>/<repo>-api:latest

docker run --rm -p 8080:8080 ghcr.io/<owner>/<repo>-api:latest
```

```bash
# Docker Hub (public repositories need no login to pull)
docker pull <dockerhub-user>/taskflow-api:latest
docker run --rm -p 8080:8080 <dockerhub-user>/taskflow-api:latest

# The split UI image, wired to a backend on the host
docker pull <dockerhub-user>/taskflow-ui:latest
docker run --rm -p 8081:80 --add-host api:host-gateway <dockerhub-user>/taskflow-ui:latest
```

> If `docker pull` from GHCR returns `denied`, the package is private. Either log in, or make it public: **Packages** → your package → **Package settings** → **Change visibility**.

### 5.10 Deploying to a server

On the target machine, a minimal `docker-compose.yml` is enough:

```yaml
services:
  api:
    image: ghcr.io/<owner>/<repo>-api:latest     # or :1.2.3 for a pinned release
    ports: ["8080:8080"]
    environment:
      APP_SEED_DATA: "false"
    restart: unless-stopped
```

```bash
docker compose pull && docker compose up -d
```

Then set `ENABLE_DEPLOY=true` as a repository variable and the third job does exactly that over SSH after every successful publish. Rolling back is `image: ...:1.2.2` plus `docker compose up -d` — one of the practical advantages of versioned image tags.

### 5.11 Image size and build time

| Image | Approximate size | Notes |
| --- | --- | --- |
| `taskflow-api` | ~190 MB | JRE 25 alpine + Spring Boot 4 fat jar |
| `taskflow-api:slim` | ~185 MB | Same, without the UI files |
| `taskflow-ui` | ~50 MB | nginx alpine + 60 KB of static files |

If you need smaller: use `jlink` for a trimmed JRE, or build a native image with GraalVM (a much bigger change — and worth its own project).

### 5.12 Docker Hub: rotating and troubleshooting the secrets

Publishing to Docker Hub involves four moving parts — the account, the token, the secret names and the image namespace — and each one has its own error message.

| Symptom in the log | Cause | Fix |
| --- | --- | --- |
| `unauthorized: incorrect username or password` | `DOCKER_PASSWORD` holds your account password (common when 2FA is on), or the token was deleted or expired | Create a new access token and update the secret ([5.6](#56-docker-hub-account-and-access-token)) |
| `malformed HTTP Authorization header` | The secret carries a trailing newline, a space or wrapping quotes, so Docker builds an auth header Docker Hub cannot parse | Re-save it without whitespace — the workflow also trims it, see [5.7](#57-add-the-two-secrets-to-github-click-by-click) |
| `denied: requested access to the resource is denied` | The token has **Read** only, or `DOCKER_USERNAME` is not the account that owns the namespace | Regenerate the token with Read & Write; compare the secret with your profile name |
| `invalid reference format` | The username contains uppercase letters or spaces | Use the lowercase account name |
| The login step reports **skipped** | One or both secrets are missing, stored as a *variable*, or stored on an environment | Move them to **Secrets** at repository level, spelled exactly `DOCKER_USERNAME` and `DOCKER_PASSWORD` |
| `toomanyrequests: You have reached your pull rate limit` | Anonymous pulls hit Docker Hub's per-IP limit | Pull while logged in; the workflow already authenticates |
| Push succeeds but `imagetools inspect` fails | The image name in the workflow and the one being checked differ (typo or wrong namespace) | Compare the run summary with the repository name on Docker Hub |
| `repository does not exist` when pulling | The repository is private and you are not logged in | `docker login`, or make the repository public in its Docker Hub settings |

**Rotating the token** — do this on a schedule, and immediately if it leaks:

1. Create a second token in Docker Hub with the same scope.
2. Replace the secret: `gh secret set DOCKER_PASSWORD < new-token.txt`, or edit it in the UI.
3. Re-run **Publish Docker images** and confirm the login step succeeds.
4. Delete the old token in Docker Hub. Deleting it first would break the next run.

Nothing in the repository changes during a rotation; that is the point of keeping credentials in secrets.

**One token per repository.** If two projects share a token, revoking it for one breaks the other, and the audit list cannot tell you which workflow used it. Name tokens after the repository (`github-actions-taskflow`).

**Read versus Write.** Pulling public images needs no token at all. Read-only tokens are for machines that only pull; this workflow needs Write because it pushes.

**Rate limits.** Anonymous pulls are counted per IP address; authenticated pulls are counted per account with a much higher allowance. The `verify-image` job logs in before pulling, which is why CI does not suffer from shared-runner IP limits.

---

## 6. Extending the project

### 6.1 Add a new endpoint

Follow the existing pattern; each step has a test that will fail if you skip it.

1. **DTO** in `api/dto/` — a record with validation annotations, or a response record with a static `from(...)`.
2. **Service method** in `service/TaskService.java` — the business rule, plus a `@throws` Javadoc line.
3. **Controller method** in `api/TaskController.java` — one annotation, one call, correct status code.
4. **Tests**: a unit test in `TaskServiceTest`, a slice test in `TaskControllerTest`, and a line in `TaskApiIntegrationTest` if it changes the lifecycle.
5. **UI** (optional) — a method in `js/api.js`, then use it in `js/app.js`.
6. `./mvnw verify` — the coverage gate tells you if you forgot a branch.

### 6.2 Swap the in-memory store for a real database

The abstraction is already in place, which is why this is a contained change:

1. Add `spring-boot-starter-data-jpa` and a driver to `pom.xml`.
2. Turn `Task` into an `@Entity` (you lose `record` immutability — use a class with a builder).
3. Create `JpaTaskRepository extends JpaRepository<Task, Long>` and an adapter that implements `TaskRepository`.
4. Mark the adapter `@Primary` (or delete `InMemoryTaskRepository`).
5. Configure the datasource in `application.yml`; add a database service to `docker-compose.yml`.
6. Keep the integration tests fast by using H2 in-memory for tests, or Testcontainers if you want production parity.

Nothing in `TaskService`, the controllers or the DTOs has to change. That is the payoff of the interface.

### 6.3 Add another workflow

Copy `ci.yml`, change `name` and the triggers, and keep the same structure. Two rules:

* One workflow, one responsibility ("test", "publish", "nightly", "dependency update"). A 400-line workflow that does everything is impossible to debug.
* Put anything longer than five lines of shell into `.github/scripts/`, so it can be run and tested locally — exactly like `coverage-summary.py`.

### 6.4 Conventions used in this codebase

* **Every file starts with a comment explaining what it is and why it exists** — including `pom.xml`, `application.yml`, the Dockerfiles and the nginx config.
* **No magic values.** Defaults live in `application.yml` and are bound to `AppProperties`; the state machine lives in `TaskStatus`.
* **No business logic in controllers**, no HTTP concepts in the service.
* **Tests are named after behaviour**, not after methods: `overdueOnlyForOpenTasks`, not `testStats2`.
* **Errors have one shape** (`ApiError`), so clients write error handling once.

---

## 7. Troubleshooting index

### Local runs

| Symptom | Cause | Fix |
| --- | --- | --- |
| `Port 8080 was already in use` | Something else is listening | `--server.port=9090`, or stop the other process (`lsof -i :8080` / `netstat -ano \| findstr 8080`) |
| UI loads but every call fails | Backend not running, or wrong `apiBaseUrl` | Check `/actuator/health`; see [2.4](#24-run-the-ui-only-against-a-running-backend) |
| `CORS policy` error in the console | UI on a different origin that is not allowed | Add the origin to `app.cors.allowed-origins` and restart |
| `./mvnw: Permission denied` | The wrapper script is not executable | `chmod +x mvnw` (Windows: use `mvnw.cmd`) |
| `invalid target release: 17` | Maven is using an older JDK | `java -version`; set `JAVA_HOME` to a JDK 17+ |
| UI shows the sample tasks after every restart | The store is in memory | Expected — see [1.7](#17-why-there-is-no-database) |

### CI

| Symptom | Cause | Fix |
| --- | --- | --- |
| Workflow does not appear in the Actions tab | It never ran and is not on the default branch | Push it, or open Actions → the workflow by name |
| `mvn: command not found` | The step ran before `setup-java`, or used `mvn` instead of `./mvnw` | Use `./mvnw`, or keep `setup-java` first |
| `Resource not accessible by integration` on upload | Missing `permissions` | Add `permissions: contents: read` (and `packages: write` for GHCR) |
| Coverage step says "report not found" | `verify` did not run, or it failed before JaCoCo | Check the `mvn verify` step; the report only exists after tests |
| Build fails at 0.88 coverage | The gate is doing its job | [4.6](#46-when-the-gate-fails) |

### Docker

| Symptom | Cause | Fix |
| --- | --- | --- |
| `host not found in upstream "api"` | nginx started without an `api` host | Use compose, or `--add-host api:host-gateway` |
| Container is `unhealthy` | The app is still booting, or `/actuator/health` is not exposed | `docker logs <name>`; wait for `start-period` |
| `unauthorized: incorrect username or password` on push | `DOCKER_PASSWORD` holds the account password, not an access token | Create a token and update the secret — [5.6](#56-docker-hub-account-and-access-token) |
| `denied: requested access to the resource is denied` on push | Not logged in, wrong token scope, or the username is not yours | Recreate the token with Read & Write; check `DOCKER_USERNAME` — [5.12](#512-docker-hub-rotating-and-troubleshooting-the-secrets) |
| Docker Hub login step reports **skipped** | Secret missing, misspelled, or stored as a variable/environment secret | Check **Settings → Secrets and variables → Actions** |
| `exec format error` | Image built for another CPU architecture | Build with `platforms: linux/amd64,linux/arm64` |
| Rebuild takes 6 minutes every time | `pom.xml` changed, or the cache was lost | Confirm the dependency layer is cached; on CI check `cache-from` |
| `no main manifest attribute` | Running `*-1.0.0.jar.original` | Run the jar without `.original` |

### Published image

| Symptom | Cause | Fix |
| --- | --- | --- |
| `manifest unknown` | That tag was never pushed | Check the run's summary for the tag list |
| `pull access denied` for `ghcr.io/...` | Package is private | `docker login ghcr.io`, or make the package public |
| API works, UI 404 on `/` | Image built with `WITH_UI=false` | Use the default build, or serve the UI from the nginx image |

---

## 8. License and credits

Released under the MIT license — use it, fork it, teach with it.

Built with Spring Boot, JUnit 5, JaCoCo, nginx and GitHub Actions. The comments in this repository are the documentation; if something is unclear, the answer is probably one file away.

<div align="center">

**[Back to top](#taskflow)**

</div>
