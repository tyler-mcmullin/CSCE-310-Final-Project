"""Calls the book service's internal stock endpoints."""
import logging

import requests

import config
from errors import ApiError

log = logging.getLogger(__name__)

_session = requests.Session()


def _post(path, items):
    try:
        return _session.post(
            config.BOOK_SERVICE_URL + path,
            json={"items": items},
            headers={"X-Internal-Key": config.INTERNAL_API_KEY},
            timeout=5,
        )
    except requests.RequestException:
        raise ApiError(503, "Book service unavailable")


def _error_message(resp, fallback):
    try:
        return resp.json().get("error", fallback)
    except ValueError:
        return fallback


def reserve(items):
    """Takes stock for all items or none. Returns the books with their authoritative title, author and price."""
    resp = _post("/internal/stock/reserve", items)
    if resp.status_code == 200:
        return resp.json()["items"]
    if resp.status_code in (400, 404, 409):
        raise ApiError(resp.status_code, _error_message(resp, "Could not reserve stock"))
    log.error("Book service returned %s when reserving stock", resp.status_code)
    raise ApiError(503, "Book service unavailable")


def release(items):
    """Puts reserved stock back. Best effort: this runs while another error is already being handled."""
    try:
        resp = _post("/internal/stock/release", [{"bookId": i["bookId"], "quantity": i["quantity"]} for i in items])
        if resp.status_code != 200:
            log.error("Could not release stock (HTTP %s): %s", resp.status_code, items)
    except ApiError:
        log.error("Could not release stock, book service unavailable: %s", items)
