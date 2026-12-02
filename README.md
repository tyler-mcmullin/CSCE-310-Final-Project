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
```

The book service, order service and clients will be added in later phases.
