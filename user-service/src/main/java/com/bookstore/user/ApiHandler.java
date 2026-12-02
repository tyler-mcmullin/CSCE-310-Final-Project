package com.bookstore.user;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.Map;

/** Base handler: enforces the HTTP method and turns exceptions into JSON error responses. */
abstract class ApiHandler implements HttpHandler {
    private final String method;

    ApiHandler(String method) {
        this.method = method;
    }

    @Override
    public final void handle(HttpExchange ex) throws IOException {
        try {
            if (!method.equals(ex.getRequestMethod())) {
                ex.getResponseHeaders().set("Allow", method);
                throw new ApiException(405, "Method not allowed");
            }
            process(ex);
        } catch (ApiException e) {
            Http.send(ex, e.status(), Map.of("error", e.getMessage()));
        } catch (Exception e) {
            e.printStackTrace();
            Http.send(ex, 500, Map.of("error", "Internal server error"));
        } finally {
            ex.close();
        }
    }

    protected abstract void process(HttpExchange ex) throws Exception;
}
