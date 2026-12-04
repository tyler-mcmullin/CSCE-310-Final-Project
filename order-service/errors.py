from flask import jsonify
from mysql.connector import errors as mysql_errors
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

    @app.errorhandler(mysql_errors.InterfaceError)
    @app.errorhandler(mysql_errors.OperationalError)
    @app.errorhandler(mysql_errors.PoolError)
    def handle_db_unavailable(e):
        app.logger.error("MySQL unavailable: %s", e)
        return jsonify(error="Database unavailable"), 503

    @app.errorhandler(Exception)
    def handle_unexpected(e):
        app.logger.exception("Unhandled error")
        return jsonify(error="Internal server error"), 500
