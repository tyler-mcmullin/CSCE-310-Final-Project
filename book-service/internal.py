"""Service-to-service endpoints used by the order service. Protected by X-Internal-Key, not user tokens."""
from flask import Blueprint, jsonify

import db
from auth import require_internal_key
from errors import ApiError
from helpers import is_int, json_body, parse_id

bp = Blueprint("internal", __name__, url_prefix="/internal")

MAX_ITEMS = 50
MAX_QUANTITY = 100


def parse_items():
    """Returns {ObjectId: quantity}, merging repeated books."""
    items = json_body().get("items")
    if not isinstance(items, list) or not items or len(items) > MAX_ITEMS:
        raise ApiError(400, f"items must be a list of 1 to {MAX_ITEMS} entries")
    merged = {}
    for item in items:
        if not isinstance(item, dict):
            raise ApiError(400, "Each item must be an object")
        oid = parse_id(item.get("bookId"))
        qty = item.get("quantity")
        if not is_int(qty) or not 1 <= qty <= MAX_QUANTITY:
            raise ApiError(400, f"quantity must be a whole number from 1 to {MAX_QUANTITY}")
        merged[oid] = merged.get(oid, 0) + qty
    return merged


def put_back(reserved):
    for oid, qty in reserved.items():
        db.books.update_one({"_id": oid}, {"$inc": {"stock": qty}})


@bp.post("/stock/reserve")
@require_internal_key
def reserve_stock():
    """Takes stock for every item, or for none. Returns the authoritative title, author and price of each book."""
    wanted = parse_items()
    reserved = {}
    result = []
    for oid, qty in wanted.items():
        # The stock check and the decrement are one atomic operation, so concurrent orders can't oversell.
        doc = db.books.find_one_and_update({"_id": oid, "stock": {"$gte": qty}}, {"$inc": {"stock": -qty}})
        if doc is None:
            put_back(reserved)
            existing = db.books.find_one({"_id": oid}, {"title": 1})
            if existing is None:
                raise ApiError(404, "Book not found")
            raise ApiError(409, f"Not enough copies of '{existing['title']}' in stock")
        reserved[oid] = qty
        result.append({
            "bookId": str(oid),
            "title": doc["title"],
            "author": doc["author"],
            "price": doc["price"],
            "quantity": qty,
        })
    return jsonify(items=result)


@bp.post("/stock/release")
@require_internal_key
def release_stock():
    """Undoes a reservation, for when the order could not be saved."""
    wanted = parse_items()
    put_back(wanted)
    return jsonify(released=len(wanted))
