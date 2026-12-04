import logging
from decimal import Decimal

from flask import Blueprint, Response, g, jsonify, request

import bills
import book_client
import db
from auth import require_auth
from errors import ApiError
from helpers import json_body, parse_order_items
from repo import fetch_order, fetch_orders

log = logging.getLogger(__name__)

bp = Blueprint("orders", __name__)

CENT = Decimal("0.01")
MAX_LIMIT = 200


def _visible_order(cur, order_id):
    """The order, if the caller may see it. Customers only see their own, and get 404 for anyone else's."""
    order = fetch_order(cur, order_id)
    if order is None or (g.user["role"] == "customer" and order["userId"] != g.user["userId"]):
        raise ApiError(404, "Order not found")
    return order


@bp.post("/orders")
@require_auth("customer")
def create_order():
    wanted = parse_order_items(json_body())

    # Takes the stock and returns each book's real title, author and price.
    reserved = book_client.reserve(wanted)
    lines = [(item, Decimal(str(item["price"])).quantize(CENT)) for item in reserved]
    total = sum((price * item["quantity"] for item, price in lines), Decimal("0.00"))

    try:
        order_id = _insert_order(g.user["userId"], lines, total)
    except Exception:
        book_client.release(reserved)
        raise

    # The order now exists, so nothing below may release stock.
    with db.connection() as conn:
        cur = conn.cursor(dictionary=True)
        order = fetch_order(cur, order_id)
        bill_file = bills.save_bill(order)
        if bill_file:
            cur.execute("UPDATE orders SET bill_path = %s WHERE id = %s", (bill_file, order_id))
    return jsonify(order), 201


def _insert_order(user_id, lines, total):
    """Saves the order and its items in one transaction. Returns the new order id."""
    with db.connection() as conn:
        cur = conn.cursor()
        conn.start_transaction()
        try:
            cur.execute("INSERT INTO orders (user_id, total, status) VALUES (%s, %s, 'Pending')", (user_id, total))
            order_id = cur.lastrowid
            cur.executemany(
                "INSERT INTO order_items (order_id, book_id, title, author, price, quantity) "
                "VALUES (%s, %s, %s, %s, %s, %s)",
                [(order_id, i["bookId"], i["title"], i["author"], price, i["quantity"]) for i, price in lines],
            )
            conn.commit()
            return order_id
        except Exception:
            conn.rollback()
            raise


@bp.get("/orders")
@require_auth("customer")
def my_orders():
    """The caller's own order history, newest first."""
    limit = max(1, min(request.args.get("limit", 50, type=int), MAX_LIMIT))
    with db.connection() as conn:
        cur = conn.cursor(dictionary=True)
        orders = fetch_orders(cur, "WHERE o.user_id = %s", (g.user["userId"],), limit)
    return jsonify(count=len(orders), orders=orders)


@bp.get("/orders/<int:order_id>")
@require_auth()
def get_order(order_id):
    with db.connection() as conn:
        order = _visible_order(conn.cursor(dictionary=True), order_id)
    return jsonify(order)


@bp.get("/orders/<int:order_id>/bill")
@require_auth()
def get_bill(order_id):
    """The bill as a printable HTML page, rendered from the current order data."""
    with db.connection() as conn:
        order = _visible_order(conn.cursor(dictionary=True), order_id)
    return Response(bills.render_bill(order), mimetype="text/html")
