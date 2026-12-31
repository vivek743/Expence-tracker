# Expense Tracker

A hands-on Spring Boot and Java expense tracker project.

## Run locally

For a clean development reset, stop the application and run:

```sh
mysql -u your_mysql_user -p < db/reset_schema.sql
```

**This recreates the four tables in `expense_tracker` and erases all users and application data.** Register a new account afterward. Use this script only for initial setup or an intentional development reset; do not run it every time you start the app. The backend stores category names trimmed and lowercase directly in `category_name`; there is no `normalized_name` column in the fresh schema.


Spring Boot uses `ddl-auto=validate` to check the schema; it does not execute the SQL script. If the existing database is already configured, do not reset it.

Set all three database environment variables in the same terminal before starting. On macOS with zsh:

```zsh
export DB_USERNAME='your_mysql_user'
export DB_URL='jdbc:mysql://localhost:3306/expense_tracker'
read -s "DB_PASSWORD?MySQL password: "
export DB_PASSWORD
./mvnw spring-boot:run
```

Enter your actual MySQL password at the prompt. The prompt hides it and keeps it out of shell command history. Exported variables are available to programs launched from that terminal and last for that terminal session.

When launching from IntelliJ, put `DB_PASSWORD` in **Run → Edit Configurations → your application's Environment variables** instead. A separately launched IDE does not inherit variables exported in a terminal. Keep passwords out of shared run configuration files. Spring Boot does not automatically load a plain `.env` file.

The main class is `vbs.com.expensetracker.ExpenseTrackerApplication`. If an existing IDE run configuration uses the old package name, select this class again.

API routes start with `/api`; the application listens on port `8099`.

## Browser UI

Start Spring Boot with your database environment variables configured, then open **http://localhost:8099/** (or your configured server port). HTML, CSS, and JavaScript live in `src/main/resources/static/`; no Node.js, frontend build, or separate web server is needed.

The UI includes registration/sign-in, private expense creation/editing/deletion, date/category/payment/description filters, sorting, page navigation, and category/subcategory management. New accounts include editable starter categories and subcategories, so you can add an expense immediately. Amounts are displayed without a currency symbol because the backend does not currently store currency.

The browser uses the existing session cookie and obtains CSRF tokens for write requests, refreshing them after login/logout. Credentials and authentication tokens are not stored in localStorage. Static UI files are public; the business APIs remain authenticated and CSRF-protected. Private tables and form options are cleared on sign-out. Linked-category deletion errors are displayed without removing the dependent records.

## HTTP responses

Controllers return `ResponseEntity`: create = 201, read/update = 200, delete = 204.
Services return DTOs and throw exceptions for failures.
`GlobalExceptionHandler` converts errors into `ProblemDetail` JSON:

- 400: invalid input or malformed JSON; validation failures include an `errors` map.
- 404: missing category, subcategory, or expense.
- 409: duplicate category or database constraint conflict.

## Accounts and session authentication

The `app_user` table stores ID, name, unique normalized email, password hash, and a UTC creation timestamp. Registration lowercases email and hashes passwords with Spring Security's delegating encoder (currently BCrypt). Passwords must contain 12–72 characters and at most 72 UTF-8 bytes; passwords are never trimmed. API responses contain only `id`, `name`, `email`, and `createdAt`.

| Endpoint | Purpose | Success |
|---|---|---|
| `GET /api/auth/csrf` | Obtain a CSRF token and session | 200 |
| `POST /api/auth/register` | Register using JSON fields `name`, `email`, `password` | 201 |
| `POST /api/auth/login` | Log in using JSON fields `email`, `password` | 200 |
| `POST /api/auth/logout` | Invalidate the session | 204 |
| `GET /api/users/me` | Read the current authenticated user's public profile | 200 |

Successful registration creates these private starter records in the same transaction as the account:

| Category | Subcategories |
|---|---|
| food | breakfast, lunch, dinner |
| transport | public transport, fuel |
| bills | electricity, internet |
| shopping | groceries, clothing |

These are ordinary user-owned records: they can be renamed, moved, and deleted using the existing APIs/UI. Remove child subcategories before deleting their category, and move/remove linked expenses before deleting records they use. No sample expenses are created. Existing accounts are unchanged, and defaults are never re-added on login or startup. If starter creation fails, account creation rolls back too.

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

Existing expense/category APIs require login. Each user can list, create, update, and delete only their own expenses. Categories and subcategories are private too: every category has an owner and every subcategory inherits its owner through its parent category.

## Expense ownership

The backend resolves the current account from Spring Security's authenticated identity. New expenses are assigned to that account; owner IDs supplied in JSON or query parameters have no effect. Updates cannot transfer ownership.

List queries always include `owner_id = current_user_id` before optional filters, sorting, pagination, and counting. Page totals therefore include only that user's matches. Update/delete queries require both the expense ID and current owner ID; missing records and records belonging to someone else both return 404.

The reset schema requires an owner for every category and expense. Existing unassigned or inconsistent legacy records, if present in an older database, remain hidden rather than being exposed to another account.

The ownership tests use two real database accounts to verify private lists and counts, rejected cross-user updates/deletes, ignored forged owner IDs, and hidden legacy rows.

## Private categories and subcategories

The account hierarchy is `user → categories → subcategories`, with separately owned expenses referencing only that same user's categories/subcategories. List, single-record lookup, edit, and delete operations are owner-scoped. Other users' IDs return 404, including when supplied as an expense's category or subcategory. The application never accepts an owner ID from the caller.

| Operation | Endpoint | Body / parameters |
|---|---|---|
| Create category | `POST /api/categories` | `?name=Food` |
| List categories | `GET /api/categories` | None |
| Read category | `GET /api/categories/{id}` | None |
| Rename category | `PUT /api/categories/{id}` | `?name=Groceries` |
| Delete category | `DELETE /api/categories/{id}` | None |
| Create subcategory | `POST /api/subcategories` | JSON: `subCategoryName`, `categoryId` |
| List subcategories | `GET /api/subcategories` | None |
| List by category | `GET /api/subcategories/by-category/{categoryId}` | None |
| Read subcategory | `GET /api/subcategories/{id}` | None |
| Edit subcategory | `PUT /api/subcategories/{id}` | JSON: `subCategoryName`, `categoryId` |
| Delete subcategory | `DELETE /api/subcategories/{id}` | None |

Every write requires the session cookie and CSRF header. Successful edits return 200 and deletes return 204. Category names are stored trimmed and lowercase and are unique within one account, enforced with an owner/category-name database constraint; separate accounts can both create `Food`.

Subcategory names are also trimmed and stored in lowercase. They must be unique within their parent category: `Lunch`, `lunch`, and ` lunch ` are duplicates under `food`, but the same name under a different category is allowed. Creation, renaming, and moving all enforce this rule and return 409 for a duplicate. A database constraint on `(category_id, subcategory_name)` also guards simultaneous requests.

There are no cascading deletes. Deleting a category that still has subcategories or expenses returns 409. Deleting a subcategory used by expenses also returns 409. Move/delete the dependent expenses/subcategories first. An unused subcategory may move between the user's own categories; an in-use subcategory can be renamed but cannot change parent until its dependent expenses are moved/removed.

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
