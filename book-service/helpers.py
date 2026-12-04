import math

from bson import ObjectId
from bson.errors import InvalidId
from flask import request

from errors import ApiError


def json_body():
    data = request.get_json(silent=True)
    if not isinstance(data, dict):
        raise ApiError(400, "A JSON object body is required")
    return data


def parse_id(value):
    """Converts a string to an ObjectId. ObjectId(None) would make a new id, so type is checked first."""
    if not isinstance(value, str):
        raise ApiError(404, "Book not found")
    try:
        return ObjectId(value)
    except InvalidId:
        raise ApiError(404, "Book not found")


def is_int(value):
    return isinstance(value, int) and not isinstance(value, bool)


def clean_text(value, field):
    if not isinstance(value, str) or not value.strip() or len(value.strip()) > 255:
        raise ApiError(400, f"{field} must be a non-empty string of at most 255 characters")
    return value.strip()


def clean_price(value):
    ok = isinstance(value, (int, float)) and not isinstance(value, bool) and math.isfinite(value)
    if not ok or value < 0 or value > 10000:
        raise ApiError(400, "price must be a number between 0 and 10000")
    return round(float(value), 2)


def clean_stock(value):
    if not is_int(value) or value < 0 or value > 100000:
        raise ApiError(400, "stock must be a whole number between 0 and 100000")
    return value
