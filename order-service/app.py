from flask import Flask

import config
import manager
import orders
from errors import register_error_handlers

MIN_INTERNAL_KEY_LENGTH = 16


def create_app():
    if len(config.INTERNAL_API_KEY) < MIN_INTERNAL_KEY_LENGTH:
        raise RuntimeError(f"INTERNAL_API_KEY must be set to at least {MIN_INTERNAL_KEY_LENGTH} characters")

    app = Flask(__name__)
    app.json.sort_keys = False
    register_error_handlers(app)
    app.register_blueprint(orders.bp)
    app.register_blueprint(manager.bp)
    return app


if __name__ == "__main__":
    create_app().run(host=config.HOST, port=config.PORT)
