from functools import wraps

import requests
from flask import g, request

import config
from errors import ApiError

# shared session reuses the connection to the user service between requests.
_session = requests.Session()


def _bearer_token():
    header = request.headers.get("Authorization", "")
    if header[:7].lower() != "bearer ":
        return None
    return header[7:].strip() or None


def _validate(token):
    try:
        resp = _session.get(
            config.USER_SERVICE_URL + "/validate",
            headers={"Authorization": "Bearer " + token},
            timeout=3,
        )
    except requests.RequestException:
        raise ApiError(503, "Authentication service unavailable")
    if resp.status_code == 200:
        return resp.json()
    if resp.status_code == 401:
        raise ApiError(401, "Invalid or expired token")
    raise ApiError(503, "Authentication service unavailable")


def require_auth(*roles):
    """Requires a valid token and route specified role"""

    def decorator(fn):
        @wraps(fn)
        def wrapper(*args, **kwargs):
            token = _bearer_token()
            if token is None:
                raise ApiError(401, "Missing token")
            user = _validate(token)
            if roles and user["role"] not in roles:
                raise ApiError(403, "Your role is not allowed to do this")
            g.user = user
            return fn(*args, **kwargs)

        return wrapper

    return decorator
