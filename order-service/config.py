import os
from pathlib import Path

from dotenv import load_dotenv

PROJECT_ROOT = Path(__file__).resolve().parents[1]
load_dotenv(PROJECT_ROOT / ".env")

MYSQL_HOST = os.getenv("MYSQL_HOST", "127.0.0.1")
MYSQL_PORT = int(os.getenv("MYSQL_PORT", "3307"))
MYSQL_DATABASE = os.getenv("MYSQL_DATABASE", "bookstore")
MYSQL_USER = os.getenv("MYSQL_USER", "")
MYSQL_PASSWORD = os.getenv("MYSQL_PASSWORD", "")

USER_SERVICE_URL = "http://{}:{}".format(
    os.getenv("USER_SERVICE_HOST", "127.0.0.1"),
    os.getenv("USER_SERVICE_PORT", "8081"),
)
BOOK_SERVICE_URL = "http://{}:{}".format(
    os.getenv("BOOK_SERVICE_HOST", "127.0.0.1"),
    os.getenv("BOOK_SERVICE_PORT", "5001"),
)

HOST = os.getenv("ORDER_SERVICE_HOST", "127.0.0.1")
PORT = int(os.getenv("ORDER_SERVICE_PORT", "5002"))

INTERNAL_API_KEY = os.getenv("INTERNAL_API_KEY", "")

# A relative BILLS_DIR is relative to the project root, so it is the same whichever folder the service starts in.
_bills_dir = Path(os.getenv("BILLS_DIR", "bills"))
BILLS_DIR = _bills_dir if _bills_dir.is_absolute() else PROJECT_ROOT / _bills_dir
