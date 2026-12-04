from flask import jsonify
from pymongo.errors import PyMongoError
from werkzeug.exceptions import HTTPException


class ApiError(Exception):
    """An error that is reported to the client with a specific HTTP status."""

    def __init__(self, status, message):
        super().__init__(message)
        self.status = status
        self.message = message


def register_error_handlers(app):
    @app.errorhandler(ApiError)
    def handle_api_error(e):
        return jsonify(error=e.message), e.status

    @app.errorhandler(HTTPException)
    def handle_http_error(e):
        return jsonify(error=e.name), e.code

    @app.errorhandler(PyMongoError)
    def handle_db_error(e):
        app.logger.error("MongoDB error: %s", e)
        return jsonify(error="Database unavailable"), 503

    @app.errorhandler(Exception)
    def handle_unexpected(e):
        app.logger.exception("Unhandled error")
        return jsonify(error="Internal server error"), 500
