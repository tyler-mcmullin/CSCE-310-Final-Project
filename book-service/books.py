import re
from datetime import datetime, timezone

from flask import Blueprint, g, jsonify, request
from pymongo import ReturnDocument
from pymongo.errors import DuplicateKeyError

import db
from auth import require_auth
from errors import ApiError
from helpers import clean_price, clean_stock, clean_text, is_int, json_body, parse_id

bp = Blueprint("books", __name__)

MAX_LIMIT = 100
UPDATABLE_FIELDS = {"title", "author", "price", "stock"}


def book_json(doc):
    return {
        "id": str(doc["_id"]),
        "title": doc["title"],
        "author": doc["author"],
        "price": doc["price"],
        "stock": doc["stock"],
        "avgRating": round(doc.get("avg_rating", 0.0), 2),
        "ratingCount": doc.get("rating_count", 0),
    }


def review_json(doc):
    return {
        "id": str(doc["_id"]),
        "userId": doc["user_id"],
        "username": doc["username"],
        "rating": doc["rating"],
        "comment": doc["comment"],
        "createdAt": doc["created_at"].isoformat() + "Z",
    }


@bp.get("/books")
@require_auth()
def search_books():
    """Case-insensitive substring match against title and author. An empty q lists all books."""
    q = request.args.get("q", "").strip()
    limit = max(1, min(request.args.get("limit", 50, type=int), MAX_LIMIT))

    query = {}
    if q:
        pattern = {"$regex": re.escape(q[:100]), "$options": "i"}
        query = {"$or": [{"title": pattern}, {"author": pattern}]}

    cursor = db.books.find(query).collation({"locale": "en", "strength": 2}).sort("title", 1).limit(limit)
    results = [book_json(doc) for doc in cursor]
    return jsonify(count=len(results), books=results)


@bp.get("/books/<book_id>")
@require_auth()
def get_book(book_id):
    oid = parse_id(book_id)
    doc = db.books.find_one({"_id": oid})
    if doc is None:
        raise ApiError(404, "Book not found")
    reviews = db.reviews.find({"book_id": oid}).sort("created_at", -1).limit(100)
    return jsonify(book=book_json(doc), reviews=[review_json(r) for r in reviews])


@bp.post("/books")
@require_auth("manager")
def add_book():
    data = json_body()
    for field in ("title", "author", "price", "stock"):
        if field not in data:
            raise ApiError(400, f"{field} is required")
    doc = {
        "title": clean_text(data["title"], "title"),
        "author": clean_text(data["author"], "author"),
        "price": clean_price(data["price"]),
        "stock": clean_stock(data["stock"]),
        "avg_rating": 0.0,
        "rating_count": 0,
    }
    doc["_id"] = db.books.insert_one(doc).inserted_id
    return jsonify(book_json(doc)), 201


@bp.put("/books/<book_id>")
@require_auth("manager")
def update_book(book_id):
    oid = parse_id(book_id)
    data = json_body()
    unknown = set(data) - UPDATABLE_FIELDS
    if unknown:
        raise ApiError(400, "Unknown field(s): " + ", ".join(sorted(unknown)))
    if not data:
        raise ApiError(400, "Provide at least one of: " + ", ".join(sorted(UPDATABLE_FIELDS)))

    changes = {}
    if "title" in data:
        changes["title"] = clean_text(data["title"], "title")
    if "author" in data:
        changes["author"] = clean_text(data["author"], "author")
    if "price" in data:
        changes["price"] = clean_price(data["price"])
    if "stock" in data:
        changes["stock"] = clean_stock(data["stock"])

    doc = db.books.find_one_and_update({"_id": oid}, {"$set": changes}, return_document=ReturnDocument.AFTER)
    if doc is None:
        raise ApiError(404, "Book not found")
    return jsonify(book_json(doc))


@bp.post("/books/<book_id>/reviews")
@require_auth("customer")
def add_review(book_id):
    oid = parse_id(book_id)
    data = json_body()

    rating = data.get("rating")
    if not is_int(rating) or not 1 <= rating <= 5:
        raise ApiError(400, "rating must be a whole number from 1 to 5")
    comment = data.get("comment", "")
    if not isinstance(comment, str) or len(comment) > 1000:
        raise ApiError(400, "comment must be a string of at most 1000 characters")

    if db.books.find_one({"_id": oid}, {"_id": 1}) is None:
        raise ApiError(404, "Book not found")

    review = {
        "book_id": oid,
        "user_id": g.user["userId"],
        "username": g.user["username"],
        "rating": rating,
        "comment": comment.strip(),
        "created_at": datetime.now(timezone.utc).replace(tzinfo=None),
    }
    try:
        review["_id"] = db.reviews.insert_one(review).inserted_id
    except DuplicateKeyError:
        raise ApiError(409, "You have already reviewed this book")

    stats = list(db.reviews.aggregate([
        {"$match": {"book_id": oid}},
        {"$group": {"_id": None, "avg": {"$avg": "$rating"}, "count": {"$sum": 1}}},
    ]))[0]
    db.books.update_one({"_id": oid}, {"$set": {"avg_rating": round(stats["avg"], 2), "rating_count": stats["count"]}})

    return jsonify(review_json(review)), 201
