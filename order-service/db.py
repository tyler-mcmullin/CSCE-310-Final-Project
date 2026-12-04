import threading
from contextlib import contextmanager

from mysql.connector import pooling

import config

_pool = None
_pool_lock = threading.Lock()


def _get_pool():
    global _pool
    with _pool_lock:
        if _pool is None:
            _pool = pooling.MySQLConnectionPool(
                pool_name="orders",
                pool_size=10,
                host=config.MYSQL_HOST,
                port=config.MYSQL_PORT,
                database=config.MYSQL_DATABASE,
                user=config.MYSQL_USER,
                password=config.MYSQL_PASSWORD,
                # Autocommit keeps reads from holding a stale snapshot. Writes that must be atomic
                # call start_transaction() explicitly.
                autocommit=True,
                time_zone="+00:00",
            )
        return _pool


@contextmanager
def connection():
    """Borrows a pooled connection and returns it when the block ends."""
    conn = _get_pool().get_connection()
    try:
        yield conn
    finally:
        conn.close()
