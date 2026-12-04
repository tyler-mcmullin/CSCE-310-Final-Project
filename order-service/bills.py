import logging

from flask import render_template

import config

log = logging.getLogger(__name__)


def render_bill(order):
    return render_template("bill.html", order=order)


def save_bill(order):
    """Writes bills/order_<id>.html. Returns the file name, or None if it could not be written."""
    name = f"order_{order['id']}.html"
    try:
        config.BILLS_DIR.mkdir(parents=True, exist_ok=True)
        (config.BILLS_DIR / name).write_text(render_bill(order), encoding="utf-8")
        return name
    except OSError:
        log.exception("Could not save the bill for order %s", order["id"])
        return None
