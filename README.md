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

Optional overrides:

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
