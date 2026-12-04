"""Reads orders from MySQL and shapes them as JSON.

Customer name and email are joined from the users table, so bills and the manager's list show who ordered.
SQL text here is built only from fixed fragments. Every value is passed as a bound parameter.
"""

ORDER_SELECT = (
    "SELECT o.id, o.user_id, o.total, o.status, o.created_at, u.username, u.email "
    "FROM orders o JOIN users u ON u.id = o.user_id"
)


def item_json(row):
    price = float(row["price"])
    return {
        "bookId": row["book_id"],
        "title": row["title"],
        "author": row["author"],
        "price": price,
        "quantity": row["quantity"],
        "lineTotal": round(price * row["quantity"], 2),
    }


def order_json(row):
    return {
        "id": row["id"],
        "userId": row["user_id"],
        "username": row["username"],
        "email": row["email"],
        "status": row["status"],
        "total": float(row["total"]),
        "createdAt": row["created_at"].isoformat() + "Z",
        "items": [item_json(i) for i in row["items"]],
    }


def _attach_items(cur, rows):
    if not rows:
        return
    ids = [r["id"] for r in rows]
    placeholders = ",".join(["%s"] * len(ids))
    cur.execute(
        "SELECT order_id, book_id, title, author, price, quantity FROM order_items "
        f"WHERE order_id IN ({placeholders}) ORDER BY id",
        ids,
    )
    by_order = {}
    for item in cur.fetchall():
        by_order.setdefault(item["order_id"], []).append(item)
    for row in rows:
        row["items"] = by_order.get(row["id"], [])


def fetch_order(cur, order_id):
    cur.execute(ORDER_SELECT + " WHERE o.id = %s", (order_id,))
    row = cur.fetchone()
    if row is None:
        return None
    _attach_items(cur, [row])
    return order_json(row)


def fetch_orders(cur, where_sql, params, limit):
    """Newest first. where_sql is a fixed fragment such as 'WHERE o.user_id = %s'."""
    cur.execute(f"{ORDER_SELECT} {where_sql} ORDER BY o.created_at DESC, o.id DESC LIMIT %s", (*params, limit))
    rows = cur.fetchall()
    _attach_items(cur, rows)
    return [order_json(r) for r in rows]
