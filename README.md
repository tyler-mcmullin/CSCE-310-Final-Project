# CSCE 310 Final Project: Online Bookstore

A client/server online bookstore with three REST services and two JavaFX desktop clients (customer and manager).

| Component | Tech | Port | Data store |
|---|---|---|---|
| User service | Java `HttpServer` | 8081 | MySQL |
| Book service | Python Flask | 5001 | MongoDB |
| Order service | Python Flask | 5002 | MySQL |
| Customer app, manager app | JavaFX | n/a | n/a |

## Prerequisites

- Docker Desktop (running)
- JDK 21 or newer, and Maven
- Python 3.11 or newer

## Setup

### 1. Configure environment

Copy the example file and replace every `change_me...` value with your own secrets. `.env` is gitignored.

```
cp .env.example .env
```

On Windows PowerShell, use `copy .env.example .env`.

### 2. Start the databases

```
docker compose up -d
docker compose ps
```

Both containers should show `healthy`. The MySQL schema in `db/mysql/schema.sql` loads automatically on the first start, when the data volume is empty.

| Database | Host port |
|---|---|
| MySQL | 3307 |
| MongoDB | 27018 |

These avoid the default ports 3306 and 27017, in case you have native installs.

### 3. Seed the books

From the project root:

```
python3 -m venv .venv
source .venv/bin/activate        # Windows: .venv\Scripts\activate
pip install -r db/mongo/requirements.txt
python db/mongo/seed_books.py
```

Re-running the script drops and reloads the `books` and `reviews` collections.

## Starting everything at once

After the one-time setup above and creating the `.venv` in `book-service` and `order-service` (see their sections below), this starts the databases and all three services in the background (macOS and Linux):

```
scripts/start-all.sh
scripts/stop-all.sh
```

Logs go to `logs/<service>.log`. `stop-all.sh` stops the services but leaves the databases running. On Windows, follow the per-service steps below, each in its own terminal.

## Running the user service

The databases must be running first. From the `user-service` folder:

```
mvn compile exec:java
```

It listens on `http://127.0.0.1:8081`. On first start it creates the manager account from `MANAGER_USERNAME`, `MANAGER_EMAIL` and `MANAGER_PASSWORD` in `.env`. If a manager already exists, those settings are ignored, so changing them later has no effect unless you reset the database.

### Endpoints

| Endpoint | Auth | Description |
|---|---|---|
| `POST /register` | none | Create a customer account. Body: `username`, `email`, `password`. |
| `POST /login` | none | Body: `username`, `password`. Returns `token`, `userId`, `username`, `role`. |
| `POST /logout` | token | Ends the session and revokes the token. |
| `GET /validate` | token | Returns `valid`, `userId`, `username`, `role`. Used by the other services. |
| `GET /me` | token | The caller's profile. |

Send the token as `Authorization: Bearer <token>`. Tokens last `JWT_EXPIRY_MINUTES` (24 hours by default) or until logout.

Rules: usernames are 3-50 characters (letters, digits, `_`, `.`, `-`), passwords are at least 8 characters, and emails must be well formed.

## Running the book service

The databases and the user service must be running first, because the book service checks every token with the user service. From the `book-service` folder:

```
python3 -m venv .venv
source .venv/bin/activate        # Windows: .venv\Scripts\activate
pip install -r requirements.txt
python app.py
```

It listens on `http://127.0.0.1:5001`. `INTERNAL_API_KEY` in `.env` must be set (16+ characters).

### Endpoints

All endpoints need `Authorization: Bearer <token>` unless noted.

| Endpoint | Role | Description |
|---|---|---|
| `GET /books?q=<keyword>&limit=<n>` | any | Case-insensitive substring match on title and author. An empty `q` lists all books. `limit` defaults to 50 (max 100). |
| `GET /books/<id>` | any | One book plus its reviews. |
| `POST /books` | manager | Add a book. Body: `title`, `author`, `price`, `stock`. |
| `PUT /books/<id>` | manager | Update any of `title`, `author`, `price`, `stock`. |
| `POST /books/<id>/reviews` | customer | Body: `rating` (1-5), optional `comment`. One review per customer per book. |
| `POST /internal/stock/reserve` | order service | Header `X-Internal-Key`, not a user token. Body: `{"items": [{"bookId": "...", "quantity": 1}]}`. Takes stock for all items or none, and returns each book's title, author and price. |
| `POST /internal/stock/release` | order service | Same header and body. Puts reserved stock back. |

Tokens are checked against the user service on every request, so logging out takes effect immediately.

## Running the order service

The databases, user service and book service must be running first. From the `order-service` folder:

```
python3 -m venv .venv
source .venv/bin/activate        # Windows: .venv\Scripts\activate
pip install -r requirements.txt
python app.py
```

It listens on `http://127.0.0.1:5002`.

### Placing an order

`POST /orders` with `{"items": [{"bookId": "...", "quantity": 2}]}`. The service:

1. Asks the book service to take the stock. Prices always come from the book service, never from the client.
2. Saves the order and its items in one transaction. If that fails, the stock is put back.
3. Saves the bill as `bills/order_<id>.html` (the folder is set by `BILLS_DIR` in `.env`).

If any book is out of stock, nothing is taken and no order is created.

### Endpoints

All endpoints need `Authorization: Bearer <token>`.

| Endpoint | Role | Description |
|---|---|---|
| `POST /orders` | customer | Place an order. Returns the order with its items and total. |
| `GET /orders` | customer | The caller's own order history, newest first. |
| `GET /orders/<id>` | owner or manager | One order. Other customers get 404. |
| `GET /orders/<id>/bill` | owner or manager | The bill as a printable HTML page. |
| `GET /manager/orders` | manager | All orders, newest first. Filters: `from`, `to` (inclusive dates, `YYYY-MM-DD`, UTC), `status`, `limit`. |
| `PUT /manager/orders/<id>/status` | manager | Body: `{"status": "Paid"}` or `"Pending"`. Also rewrites the saved bill. |
| `GET /manager/reports/summary` | manager | Order count and total, paid and pending revenue. Same filters as the order list. |
| `GET /manager/reports/best-sellers` | manager | Books ranked by copies sold, with revenue. Same filters, plus `limit` (default 10). |

## Running the customer app

The databases and all three services must be running first. From the `clients` folder:

```
mvn -q install
mvn -q -f customer-app/pom.xml javafx:run
```

The first command builds the shared `client-common` library and installs it locally, so run it again after changing anything in `client-common`. The service addresses come from `.env`.

Log in with a customer account, or choose "Create an account" on the login screen. Managers can't use this app: it refuses manager accounts.

| Tab | What you can do |
|---|---|
| Catalog | Search by title or author, select one or more books, add them to the cart, read reviews and rate a book. |
| Cart | Change quantities (limited to what is in stock), then place the order. |
| My orders | Order history with the items of each order. "Open bill" shows the printable bill in your browser. |
| Profile | Account details and a summary of your orders. |

If the session ends (for example the token expires), the app returns to the login screen.

## Running the manager app

Same setup as the customer app: the databases and all three services must be running. From the `clients` folder:

```
mvn -q install
mvn -q -f manager-app/pom.xml javafx:run
```

Log in with the manager account from `.env` (`MANAGER_USERNAME` and `MANAGER_PASSWORD`). Customer accounts are refused.

| Tab | What you can do |
|---|---|
| Orders | See every customer order. Filter by payment status and date range. Select an order to see its items, mark it Paid or Pending, or open its bill. |
| Books | Search the catalog. Select a book to edit its title, author, price and copies in stock, or add a new book. |
| Reports | Order count and sales for a period (all time, today, last 7 or 30 days, this month, or custom dates), split into paid and awaiting payment, plus the best-selling books as a table and chart. |

Dates are UTC days and both ends are inclusive. Each tab reloads when you open it, so new customer orders show up.

## Common tasks

| Task | Command |
|---|---|
| Stop the databases (keep data) | `docker compose down` |
| Reset everything to a clean state | `docker compose down -v && docker compose up -d`, then re-seed the books |
| View database logs | `docker compose logs mysql` or `docker compose logs mongo` |

## Connecting with MySQL Workbench

| Field | Value |
|---|---|
| Hostname | `127.0.0.1` |
| Port | `3307` |
| Username | `bookstore_app` (or `root`) |
| Password | `MYSQL_PASSWORD` from `.env` (`MYSQL_ROOT_PASSWORD` for root) |
| Default schema | `bookstore` |

## Project layout

```
docker-compose.yml     MySQL and MongoDB containers
.env.example           Configuration template
db/mysql/schema.sql    Tables: users, sessions, orders, order_items
db/mongo/              Book seed script
user-service/          Java HttpServer: register, login, logout, validate
book-service/          Flask: search, manage books, reviews, stock
order-service/         Flask: orders, bills, status updates, reports
clients/               JavaFX desktop apps (Maven multi-module)
  client-common/       API client, models, shared styling
  customer-app/        Customer desktop app
  manager-app/         Manager desktop app
scripts/               start-all.sh and stop-all.sh
postman/               Postman collection with the security checks
docs/DEMO.md           Demo script
bills/                 Generated HTML bills (gitignored)
logs/                  Service logs from start-all.sh (gitignored)
```
