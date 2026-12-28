# Expense Tracker

A hands-on Spring Boot and Java expense tracker project.

## Run locally

Create the MySQL database and tables before starting: `ddl-auto=validate` checks the existing schema.

Set the password in the same terminal that starts the application. On macOS with zsh, this prompts without displaying the password or saving it in shell command history:

```zsh
read -s "DB_PASSWORD?MySQL password: "
export DB_PASSWORD
./mvnw spring-boot:run
```

Use your actual MySQL password. Exporting an environment variable makes it available to programs launched from that terminal. It lasts for that terminal session.

Also set your database connection in that terminal before starting (all three database variables are required):

```zsh
export DB_USERNAME='your_mysql_user'
export DB_URL='jdbc:mysql://localhost:3306/expense_tracker'
```

When launching from IntelliJ, put `DB_PASSWORD` in **Run → Edit Configurations → your application's Environment variables** instead. A separately launched IDE does not inherit variables exported in a terminal. Keep passwords out of shared run configuration files. Spring Boot does not automatically load a plain `.env` file.

The main class is `vbs.com.expensetracker.ExpenseTrackerApplication`. If an existing IDE run configuration uses the old package name, select this class again.

API routes start with `/api`; the application listens on port `8099`.

## HTTP responses

Controllers return `ResponseEntity`: create = 201, read/update = 200, delete = 204.
Services return DTOs and throw exceptions for failures.
`GlobalExceptionHandler` converts errors into `ProblemDetail` JSON:

- 400: invalid input or malformed JSON; validation failures include an `errors` map.
- 404: missing category, subcategory, or expense.
- 409: duplicate category or database constraint conflict.

## Accounts and session authentication

Apply `db/migrations/001_create_app_user.sql` once to your existing MySQL database before starting. This is a manual migration: `ddl-auto=validate` does not execute SQL files. For example, replace the user/database below with yours:

```sh
mysql -u your_mysql_user -p your_database < db/migrations/001_create_app_user.sql
```

The `app_user` table stores ID, name, unique normalized email, password hash, and a UTC creation timestamp. Registration lowercases email and hashes passwords with Spring Security's delegating encoder (currently BCrypt). Passwords must contain 12–72 characters and at most 72 UTF-8 bytes; passwords are never trimmed. API responses contain only `id`, `name`, `email`, and `createdAt`.

| Endpoint | Purpose | Success |
|---|---|---|
| `GET /api/auth/csrf` | Obtain a CSRF token and session | 200 |
| `POST /api/auth/register` | Register using JSON fields `name`, `email`, `password` | 201 |
| `POST /api/auth/login` | Log in using JSON fields `email`, `password` | 200 |
| `POST /api/auth/logout` | Invalidate the session | 204 |
| `GET /api/users/me` | Read the current authenticated user's public profile | 200 |

Registration does not automatically log in. Duplicate emails return 409, invalid input returns 400, and incorrect login credentials return the same 401 message for unknown emails and wrong passwords. Protected API requests without authentication return 401; missing or invalid CSRF tokens return 403.

For a browser frontend on the same origin:

1. Fetch `/api/auth/csrf`. Keep the session cookie; the response contains `headerName`, `parameterName`, and `token`.
2. Send the token in the returned header on every POST, PUT, PATCH, and DELETE, including registration and login.
3. After successful login, fetch `/api/auth/csrf` again. Login rotates the session ID and invalidates the old CSRF token.
4. Subsequent requests use the HttpOnly `JSESSIONID` cookie. No bearer token or password needs to be stored in browser storage.
5. Logout with POST plus the current CSRF token. Fetch a new CSRF token before another registration/login attempt.

For example, after registration:

```javascript
async function getCsrf() {
  const response = await fetch('/api/auth/csrf', { credentials: 'same-origin' });
  if (!response.ok) throw new Error('Could not obtain CSRF token');
  return response.json();
}

let csrf = await getCsrf();
const response = await fetch('/api/auth/login', {
  method: 'POST',
  credentials: 'same-origin',
  headers: { 'Content-Type': 'application/json', [csrf.headerName]: csrf.token },
  body: JSON.stringify({ email: 'learner@example.com', password: 'Learning-Java-123!' })
});
if (!response.ok) throw new Error('Login failed');
csrf = await getCsrf(); // Refresh after authentication before another write.
```

Sessions expire after 30 minutes of inactivity and are stored in application memory, so a restart logs users out. Cookies are HttpOnly and SameSite=Lax; set `SESSION_COOKIE_SECURE=true` when serving over HTTPS. HTTP Basic and the default development account are removed.

Existing expense/category APIs now require login. **Expense ownership is intentionally separate: authenticated users still share the existing expense data.**

## Find expenses

```http
GET /api/expenses?from=2026-12-01&to=2026-12-31&categoryId=1&paymentType=CASH&description=lunch&page=0&size=10&sort=date,desc
```

All filters are optional and combine with AND:

- `from` / `to`: inclusive expense dates in `YYYY-MM-DD` format; either can be supplied alone.
- `categoryId`: a positive category ID. A category with no matching expenses returns an empty page.
- `paymentType`: `ACCOUNT`, `CASH`, or `CARD` (case-insensitive).
- `description`: a trimmed, case-insensitive substring; blank text means no description filter. `%` and `_` are literal characters.
- `page`: zero-based page number, default `0`.
- `size`: page size from `1` to `100`, default `10`.
- `sort`: one `field,direction` pair, default `date,desc`. Fields: `date`, `amount`, `id`, `description`, `paymentType`, `categoryId`; direction: `asc` or `desc`.

Equal sort values are ordered by ID descending to make page results deterministic. "Newest" means latest expense date. Invalid parameters or a reversed date range return 400.

The GET response is now a page object instead of a plain array. Clients should read expenses from `content`:

```json
{
  "content": [],
  "page": 0,
  "size": 10,
  "totalElements": 0,
  "totalPages": 0
}
```

Filtering, sorting, and pagination run in the database. Only the requested page is loaded; a count query supplies matching totals when needed. Offset pagination can shift between requests if expenses are added or changed.

## Tests

```sh
./mvnw test
```

Tests use an isolated H2 database and do not require `DB_PASSWORD` or MySQL.

API behavior tests cover expense creation with and without a subcategory, zero and negative amounts, mismatched categories, missing expenses on update/delete, and subcategory creation from JSON. Transaction tests verify committed updates and rollback behavior.

## Continuous integration

`.github/workflows/ci.yml` runs on branch pushes, pull requests, and manual dispatch from GitHub's Actions tab. It uses Java 21 and the Maven Wrapper, with cached Maven dependencies.

Stages run in order within one job so compiled classes can be reused:

1. **Code style** — Checkstyle checks lowercase packages, Java naming conventions, unused imports, trailing whitespace, and final newlines in application and test Java files. Rules live in `config/checkstyle/checkstyle.xml`.
2. **Build** — compile the application.
3. **Test** — run all unit and integration tests using H2; no MySQL service or database secrets are needed.
4. **Package** — produce the executable Spring Boot JAR without running the tests again.
5. **Artifacts** — keep the JAR after success and diagnostic reports even after failure, for seven days.

A failed stage stops the later build stages. New commits cancel older runs for the same branch or pull request. The workflow tests and packages the application; deployment is not configured.

Run the style check locally:

```sh
./mvnw checkstyle:check
```

Run the full local build, tests, packaging, and style check:

```sh
./mvnw clean verify
```

Checkstyle is bound to Maven's `verify` phase, so the full local verification enforces the same rules as CI. It checks style without rewriting files. Once this workflow is pushed, its runs appear in the repository's **Actions** tab. To require a passing run before merging, select the **Style, build, test, and package** check in your GitHub branch rules.

Authentication implementation follows Spring Security's [session persistence guidance](https://docs.spring.io/spring-security/reference/servlet/authentication/session-management.html) and [CSRF guidance](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html).
