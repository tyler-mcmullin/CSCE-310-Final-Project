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
```

The services and clients will be added in later phases.
