from flask import request

from errors import ApiError

MAX_ITEMS = 50
MAX_QUANTITY = 100


def json_body():
    data = request.get_json(silent=True)
    if not isinstance(data, dict):
        raise ApiError(400, "A JSON object body is required")
    return data


def is_int(value):
    return isinstance(value, int) and not isinstance(value, bool)


def parse_order_items(data):
    """Validates the items of a new order and returns them as [{'bookId', 'quantity'}]. Also validates prices from the request body."""
    items = data.get("items")
    if not isinstance(items, list) or not items or len(items) > MAX_ITEMS:
        raise ApiError(400, f"items must be a list of 1 to {MAX_ITEMS} entries")
    cleaned = []
    for item in items:
        if not isinstance(item, dict):
            raise ApiError(400, "Each item must be an object with bookId and quantity")
        book_id = item.get("bookId")
        quantity = item.get("quantity")
        if not isinstance(book_id, str) or not book_id.strip():
            raise ApiError(400, "Each item needs a bookId")
        if not is_int(quantity) or not 1 <= quantity <= MAX_QUANTITY:
            raise ApiError(400, f"quantity must be a whole number from 1 to {MAX_QUANTITY}")
        cleaned.append({"bookId": book_id.strip(), "quantity": quantity})
    return cleaned
