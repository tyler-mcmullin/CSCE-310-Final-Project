import os
from pathlib import Path

from dotenv import load_dotenv

load_dotenv(Path(__file__).resolve().parents[1] / ".env")

MONGO_HOST = os.getenv("MONGO_HOST", "127.0.0.1")
MONGO_PORT = int(os.getenv("MONGO_PORT", "27018"))
MONGO_DB = os.getenv("MONGO_DB", "bookstore")

USER_SERVICE_URL = "http://{}:{}".format(
    os.getenv("USER_SERVICE_HOST", "127.0.0.1"),
    os.getenv("USER_SERVICE_PORT", "8081"),
)

HOST = os.getenv("BOOK_SERVICE_HOST", "127.0.0.1")
PORT = int(os.getenv("BOOK_SERVICE_PORT", "5001"))

INTERNAL_API_KEY = os.getenv("INTERNAL_API_KEY", "")
