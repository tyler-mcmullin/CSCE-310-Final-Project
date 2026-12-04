from pymongo import MongoClient

import config

_client = MongoClient(config.MONGO_HOST, config.MONGO_PORT, serverSelectionTimeoutMS=3000)
_db = _client[config.MONGO_DB]

books = _db.books
reviews = _db.reviews
