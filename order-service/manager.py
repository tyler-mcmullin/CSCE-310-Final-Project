from datetime import datetime, timedelta

from flask import Blueprint, jsonify, request

import bills
import db
from auth import require_auth
from errors import ApiError
from helpers import json_body
from repo import fetch_order, fetch_orders

bp = Blueprint("manager", __name__, url_prefix="/manager")

STATUSES = ("Pending", "Paid")
MAX_LIMIT = 500


def _date_param(name, end_of_day=False):
    """A YYYY-MM-DD query parameter as a datetime. An end date is inclusive, so it becomes the start of the next day."""
    raw = request.args.get(name)
    if not raw:
        return None
    try:
        day = datetime.strptime(raw, "%Y-%m-%d")
    except ValueError:
        raise ApiError(400, f"{name} must be a date like 2026-12-31")
    return day + timedelta(days=1) if end_of_day else day


def _filters():
    """Builds a WHERE clause from ?from=, ?to= (inclusive, UTC dates) and ?status=."""
    clauses, params = [], []
    start = _date_param("from")
    end = _date_param("to", end_of_day=True)
    if start:
        clauses.append("o.created_at >= %s")
        params.append(start)
    if end:
        clauses.append("o.created_at < %s")
        params.append(end)
    status = request.args.get("status")
    if status:
        if status not in STATUSES:
            raise ApiError(400, "status must be one of: " + ", ".join(STATUSES))
        clauses.append("o.status = %s")
        params.append(status)
    return ("WHERE " + " AND ".join(clauses)) if clauses else "", params


@bp.get("/orders")
@require_auth("manager")
def list_orders():
    """All orders, newest first. Optional filters: from, to, status, limit."""
    where, params = _filters()
    limit = max(1, min(request.args.get("limit", 100, type=int), MAX_LIMIT))
    with db.connection() as conn:
        orders = fetch_orders(conn.cursor(dictionary=True), where, params, limit)
    return jsonify(count=len(orders), orders=orders)


@bp.put("/orders/<int:order_id>/status")
@require_auth("manager")
def update_status(order_id):
    status = json_body().get("status")
    if status not in STATUSES:
        raise ApiError(400, "status must be one of: " + ", ".join(STATUSES))
    with db.connection() as conn:
        cur = conn.cursor(dictionary=True)
        if fetch_order(cur, order_id) is None:
            raise ApiError(404, "Order not found")
        cur.execute("UPDATE orders SET status = %s WHERE id = %s", (status, order_id))
        order = fetch_order(cur, order_id)
    bills.save_bill(order)  # keeps the printed bill's payment status current
    return jsonify(order)


@bp.get("/reports/summary")
@require_auth("manager")
def sales_summary():
    """Order count and revenue for a period. Optional filters: from, to, status."""
    where, params = _filters()
    with db.connection() as conn:
        cur = conn.cursor(dictionary=True)
        cur.execute(
            "SELECT COUNT(*) AS order_count, "
            "COALESCE(SUM(o.total), 0) AS total_revenue, "
            "COALESCE(SUM(CASE WHEN o.status = 'Paid' THEN o.total END), 0) AS paid_revenue, "
            "COALESCE(SUM(CASE WHEN o.status = 'Pending' THEN o.total END), 0) AS pending_revenue "
            f"FROM orders o {where}",
            params,
        )
        row = cur.fetchone()
    return jsonify(
        **{k: request.args.get(k) for k in ("from", "to", "status")},
        orderCount=row["order_count"],
        totalRevenue=float(row["total_revenue"]),
        paidRevenue=float(row["paid_revenue"]),
        pendingRevenue=float(row["pending_revenue"]),
    )


@bp.get("/reports/best-sellers")
@require_auth("manager")
def best_sellers():
    """Books ranked by copies sold. Optional filters: from, to, status, limit (default 10)."""
    where, params = _filters()
    limit = max(1, min(request.args.get("limit", 10, type=int), 100))
    with db.connection() as conn:
        cur = conn.cursor(dictionary=True)
        cur.execute(
            "SELECT oi.book_id, MAX(oi.title) AS title, MAX(oi.author) AS author, "
            "SUM(oi.quantity) AS copies_sold, SUM(oi.price * oi.quantity) AS revenue "
            "FROM order_items oi JOIN orders o ON o.id = oi.order_id "
            f"{where} GROUP BY oi.book_id ORDER BY copies_sold DESC, revenue DESC, title LIMIT %s",
            (*params, limit),
        )
        rows = cur.fetchall()
    books = [
        {
            "bookId": r["book_id"],
            "title": r["title"],
            "author": r["author"],
            "copiesSold": int(r["copies_sold"]),
            "revenue": float(r["revenue"]),
        }
        for r in rows
    ]
    return jsonify(count=len(books), books=books)
