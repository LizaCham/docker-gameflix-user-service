# GameFlix User Service

Module 4, Assignment 1: Implement and Test Login & Registration Endpoints
Eliza Cham · HCDD 412

The GameFlix User Service is the account service from my Module 3 microservices design. This build lets a player register, log in, receive a signed JSON Web Token (JWT), and use that token to read their own profile. Users are stored in MySQL, passwords are hashed with bcrypt, and the protected route is secured with Spring Security's OAuth2 Resource Server support.

NOTE: The specific docker set up I needed was for Mac Silicon and required eclipse-temurin:17-jre instead of 21-jre-alpine. this made sure I could test it on my mac, but you may have issues running the docker image if you are not on an apple silicon device. I figured that since I was testing, I could supply screenshots and messaging, but if you would like a windows or apple intel version please let me know. 

## Endpoints

| Method | Path                 | Auth       | Success                             | Failure                                               |
|--------|----------------------|------------|-------------------------------------|-------------------------------------------------------|
|  POST  | `/api/auth/register` | None       | `201 Created` + profile             | `400` invalid input, `409` email already registered   |
|  POST  | `/api/auth/login`    | None       | `200 OK` + JWT + profile            | `401` on any credential failure (one generic message) |
|  GET   | `/api/users/me`      | Bearer JWT | `200 OK` + the caller's own profile | `401` missing, invalid, or expired token              |

**Tech stack:** Spring Boot 3.5.16 (Spring Security 6, lambda-style `SecurityFilterChain`), Spring Data JPA, MySQL 8, OAuth2 Resource Server for JWT validation, Java 17 or newer.

## How to run

### Prerequisites

- JDK 17 or newer (I run it on JDK 24)
- MySQL 8 running on `localhost:3306`
- Maven does not need to be installed. The included Maven Wrapper (`mvnw` / `mvnw.cmd`) downloads it automatically.

### 1. Create the database and user

The app expects a database named **`gameflix`** and a MySQL user named **`gameflix_app`**. The automated tests use a second database, **`gameflix_test`**, so they never touch real data.

Open MySQL Workbench (or any MySQL client), connect as root, and run the following, replacing `YOUR_APP_PASSWORD` with a password you choose:

```sql
CREATE DATABASE IF NOT EXISTS gameflix;
CREATE DATABASE IF NOT EXISTS gameflix_test;
CREATE USER IF NOT EXISTS 'gameflix_app'@'localhost' IDENTIFIED BY 'YOUR_APP_PASSWORD';
GRANT ALL PRIVILEGES ON gameflix.* TO 'gameflix_app'@'localhost';
GRANT ALL PRIVILEGES ON gameflix_test.* TO 'gameflix_app'@'localhost';
FLUSH PRIVILEGES;
```

The same script is in `db/setup.sql`. The app connects as its own limited user instead of root, so the root password never appears in the project.

### 2. Add your secrets locally

Secrets are never committed. Copy the example file and fill it in:

```
cp application.properties.example application-local.properties
```

| Key                          | Value                                                                              |
|------------------------------|------------------------------------------------------------------------------------|
| `spring.datasource.password` | The `gameflix_app` password from step 1                                            |
| `gameflix.jwt.secret`        | A Base64 key of at least 32 random bytes, generated with `openssl rand -base64 32` |

`application-local.properties` is listed in `.gitignore`. As an alternative, the same values can be supplied as the environment variables `SPRING_DATASOURCE_PASSWORD` and `GAMEFLIX_JWT_SECRET`. The app refuses to start if the JWT secret is missing or shorter than 256 bits.

### 3. Start the service

```
./mvnw spring-boot:run          # macOS / Linux
mvnw.cmd spring-boot:run        # Windows
```

It can also be started from VS Code with the Run button on `GameflixUserServiceApplication`. The service is ready when the log shows `Started GameflixUserServiceApplication`, and it listens on `http://localhost:8080`.

### 4. Run the tests

```
./mvnw test
```

Or use the Testing (beaker) panel in VS Code and choose Run All Tests.

## Running with Docker

The service can also run as two Docker containers, one for the Spring Boot app and one for MySQL 8.0, started together by Docker Compose. Compose creates a private network, keeps the database in a named volume, waits for MySQL's health check to pass, and only then starts the app.

| File | Purpose |
|------|---------|
| `Dockerfile` | Copies the built JAR from `target/` into an `eclipse-temurin:17-jre` image. Java 17 matches `pom.xml`, and the non-Alpine image is published for both Apple Silicon and Intel Macs. |
| `.dockerignore` | Keeps `.env`, `application-local.properties`, `.git` and IDE files out of the build. `target/` stays in because the Dockerfile needs the JAR. |
| `compose.yaml` | Defines the `mysql` and `app` services, the `mysql_data` volume, the `app-net` network and the MySQL health check. |
| `.env` | Classroom-only database passwords, host ports and the JWT secret. Git-ignored. |
| `.env.example` | Placeholder copy of `.env` that is safe to commit. |

### How it connects

Inside a container, `localhost` means that container itself, so the app cannot reach MySQL at `localhost:3306`. `application.properties` now reads its datasource settings in the `${ENV_VARIABLE:local default}` form, and `compose.yaml` sets `SPRING_DATASOURCE_URL` to `jdbc:mysql://mysql:3306/gameflix`, where `mysql` is the Compose service name. Running locally without Docker, the defaults still point at `localhost:3306`, so the original setup above keeps working. Compose also passes `GAMEFLIX_JWT_SECRET`, since the app refuses to start without a signing key.

### Run it

1. Start Docker Desktop and wait for **Engine running**.
2. Build the JAR: `./mvnw clean package -DskipTests` (or the Maven sidebar in VS Code with the goal `clean package -DskipTests`). Tests are skipped because they use the local `gameflix_test` database.
3. Start both containers: `docker compose up --build -d` (or right-click `compose.yaml` → **Compose Up** in VS Code).
4. Check `docker compose ps`: `mysql` should be healthy and `app` running.
5. Use the Postman collection as before; it already targets `http://localhost:8080`.
6. To see the data, connect MySQL Workbench to `127.0.0.1`, port **3307**, user `gameflix_app`, with the `MYSQL_PASSWORD` from `.env`. The Docker database is separate from the local MySQL on port 3306.

`docker compose down` removes the containers but keeps the database volume. `docker compose down -v` also deletes the volume and every stored user, so it is only for a deliberate reset.

## Schema

The schema follows the USERS entity from my Module 3 ERD. Hibernate creates the table automatically, and the same definition is committed in `db/schema.sql`. Output of `SHOW CREATE TABLE users;`:

```sql
CREATE TABLE `users` (
  `user_id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `display_name` varchar(100) NOT NULL,
  `email` varchar(255) NOT NULL,
  `password_hash` varchar(255) NOT NULL,
  `subscription_tier` varchar(20) NOT NULL,
  PRIMARY KEY (`user_id`),
  UNIQUE KEY `uk_users_email` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
```

- **`password_hash VARCHAR(255)`** is sized for the hash, not the password. A `{bcrypt}`-prefixed hash is 68 characters, so a `VARCHAR(60)` column would silently truncate it and every login would fail.
- **`UNIQUE KEY uk_users_email`** enforces email uniqueness in the database itself. The `409` response comes from catching this constraint violation, not from a "does this email exist?" query, because two simultaneous registrations could both pass that check before either one inserts.
- **`subscription_tier`** defaults to `FREE` as a placeholder, since the GameFlix business model is still undecided.
- Column names follow my ERD (`user_id`, `password_hash`), so my database proof query is `SELECT user_id, email, password_hash FROM users;` rather than the assignment's `SELECT id, email, password FROM users;`.

## Password hashing

I chose **bcrypt**, stored through Spring's `DelegatingPasswordEncoder`, so every hash records its algorithm as a prefix (`{bcrypt}$2a$12$...`) and the service can migrate to Argon2id later without breaking existing logins. bcrypt is an adaptive algorithm from the OWASP list that adds a random salt to every password automatically. I set the work factor to **12**, above the OWASP minimum of 10 and four times the work of Spring's default, which keeps a login under a second for a player but makes each offline guess four times more expensive for an attacker.

Because bcrypt only reads the first 72 bytes of input, passwords are limited to 64 characters (enforced as a `400`). No plaintext password is ever stored, returned in a response, or written to a log; the request objects even redact the password from their `toString()` output.

## `ddl-auto` setting

The app uses **`spring.jpa.hibernate.ddl-auto=update`**. It creates the `users` table on the first run and keeps the data between runs, which I needed to produce my test evidence. `create-drop` would wipe the table every time the app restarts. The automated tests are the one exception: they use `create-drop` on the separate `gameflix_test` database, so each test run starts clean without touching real data.

## JWT design and token lifetime

**Lifetime: 30 minutes** (`exp` = `iat` + 1800 seconds). A JWT cannot be cancelled before it expires, so a short lifetime limits how long a stolen token is useful. This build has no refresh-token flow, so 30 minutes sits in the middle of the 15 to 60 minute range from the module: short enough to limit damage, long enough that players are not constantly logged out mid-session.

- **Signing:** HS256 with a 256-bit secret read from `application-local.properties` or an environment variable, never from source code.
- **Validation:** Spring Security's OAuth2 Resource Server with my own `JwtDecoder` bean (no hand-written filter). It verifies the signature, accepts HS256 only (blocking `alg: none` and algorithm confusion), requires `exp`, and rejects any token whose `iss` is not `gameflix-user-service` or whose `aud` does not include `gameflix-api`.
- **Payload:** only `sub` (the user_id), `iss`, `aud`, `iat`, `exp`, `jti`, and `scope`. There is no email, password, or hash, because the payload is Base64URL-encoded, not encrypted, and anyone holding the token can read it.
- **Authorization:** `/api/users/me` requires the `user` scope, and the profile is looked up from the token's `sub`, so a user can only ever see their own profile.

## Error handling and security notes

- **Generic login failure:** an unknown email, a wrong password, and a missing field all return the same `401` with the message `Invalid email or password`. For unknown emails the service still runs a bcrypt check against a dummy hash, so response timing does not reveal which emails are registered either.
- **Consistent errors:** every error uses one JSON shape (`timestamp`, `status`, `error`, `message`, `path`), and unexpected errors never leak details to the client.
- **CORS:** only `http://localhost:5173` (the planned React front end) is allowed, configurable through `gameflix.cors.allowed-origins`. The app refuses to start if `*` is configured.
- **CSRF:** disabled because the token travels in the `Authorization` header rather than a cookie, so a malicious site cannot make the browser attach it.

## Test evidence

Screenshots of the working output are in the accompanying Word document. I used both evidence options:

- **Automated:** `src/test/java/com/gameflix/userservice/AuthFlowIntegrationTest.java` runs `@SpringBootTest` with MockMvc against a real MySQL database. All **21 tests pass**, including extra failure paths (expired token, wrong audience, missing `exp`, `alg: none`, and CORS from an unapproved origin).
- **Postman:** `postman/GameFlix-User-Service.postman_collection.json`, with annotated screenshots of each request, response body, and status code.

| # | Required case                                 | Expected    | Postman request               | Automated test                   |
|---|-----------------------------------------------|-------------|-------------------------------|----------------------------------|
| 1 | Successful registration                       | `201`       | 1. Register (success)         | `[Required 1]`                   |
| 2 | Duplicate email rejected                      | `409`       | 2. Register (duplicate email) | `[Required 2]`                   |
| 3 | Successful login returns a token              | `200` + JWT | 3. Login (success)            | `[Required 3]`                   |
| 4 | Login with wrong password                     | `401`       | 4. Login (wrong password)     | `[Required 4]`                   |
| 5 | Protected call with valid token               | `200`       | 5. Get /me (valid token)      | `[Required 5]`                   |
| 6 | Protected call with missing or tampered token | `401`       | 6a and 6b                     | `[Required 6a]`, `[Required 6b]` |

**Database proof:** after registering, `SELECT user_id, email, password_hash FROM users;` shows values beginning with `{bcrypt}$2a$12$`, confirming the stored value is a hash and not the password. The accounts in the screenshots use throwaway passwords.

## Changes from the Module 3 design

These are deliberate changes from my Module 3 Assignment 2 endpoint design:

- **Endpoint paths.** `POST /users` became `POST /api/auth/register`, `POST /users/login` became `POST /api/auth/login`, and `GET /users/:id` became `GET /api/users/me`. The `/me` route identifies the caller from the token instead of an ID in the URL, which removes any chance of requesting someone else's profile, and grouping the unauthenticated routes under `/api/auth` keeps the security rules simple.
- **Registration no longer returns a JWT.** My Module 3 design logged players in immediately after signing up. Now the client logs in after registering, so tokens are issued in exactly one place.
- **Google and Facebook login is deferred.** This build supports email and password only. The `USER_IDENTITIES` and `USER_PREFERENCES` tables from my ERD are not built yet and will return when social login and interface customization are implemented.
- **Status codes added.** `400` for invalid input and `409` for a duplicate email were added beyond the original `200`, `201`, `401`, and `404`.

## AI use

For this process, I had some extra help from Claude with installing Docker properly. it was easier than expected but I have a mac so I wanted to make sure I did it correctly
  there were a couple of settings to make sure it ran correctly on my mac (I have silicon) and that it would run on windows as well, so it helped me understand that I needed a different file for the imaging to work on multiple devices. 
    From what I knew, I thought it had to be different on each device type (my internship does that and I might tell them theres another way)
I also had it help me set up the compose.yaml file to ensure it was set up properly for the application to run on my computer ( I have a fear of breaking my computer so I like to check it wont blow up)
It also helped me connect Docker to MySQL (because its been a second since the SQL class and I've only set up my one local connection before) 



## Project structure

```
gameflix-user-service/
├── pom.xml
├── mvnw, mvnw.cmd, .mvn/                     Maven Wrapper
├── application.properties.example            secret keys with placeholder values
├── Dockerfile, .dockerignore                 container image for the app
├── compose.yaml                              app + MySQL stack
├── .env.example                              Docker settings with placeholder values (.env is git-ignored)
├── db/
│   ├── setup.sql                             creates databases and the app user
│   └── schema.sql                            users table definition
├── postman/
│   └── GameFlix-User-Service.postman_collection.json
└── src/
    ├── main/java/com/gameflix/userservice/
    │   ├── auth/       register and login endpoints, AuthService
    │   ├── user/       User entity, repository, /me endpoint
    │   ├── config/     SecurityConfig, JwtConfig, PasswordConfig
    │   ├── security/   TokenService, JSON 401 entry point
    │   └── error/      error responses and exception handling
    ├── main/resources/application.properties   non-secret settings
    └── test/                                    MockMvc integration tests
```
