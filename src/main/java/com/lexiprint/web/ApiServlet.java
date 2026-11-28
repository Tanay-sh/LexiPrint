package com.lexiprint.web;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.lexiprint.exception.DuplicateWordException;
import com.lexiprint.exception.ValidationException;
import com.lexiprint.exception.WordNotFoundException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Map;

/**
 * Base class for every API servlet. Subclasses override get/post/put/delete and
 * just return an object; this class turns it (or an exception) into JSON.
 */
public abstract class ApiServlet extends HttpServlet {
    private static final Gson GSON = new Gson();

    protected Object get(HttpServletRequest request) throws Exception { return null; }
    protected Object post(HttpServletRequest request) throws Exception { return null; }
    protected Object put(HttpServletRequest request) throws Exception { return null; }
    protected Object delete(HttpServletRequest request) throws Exception { return null; }

    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response) throws IOException {
        int status = 200;
        Object result;
        try {
            request.setCharacterEncoding("UTF-8");
            result = switch (request.getMethod()) {
                case "GET" -> get(request);
                case "POST" -> post(request);
                case "PUT" -> put(request);
                case "DELETE" -> delete(request);
                default -> null;
            };
            if (result == null) {
                status = 405;
                result = error("Method not allowed", status);
            }
        } catch (ValidationException e) {
            status = 400;
            result = error(e.getMessage(), status);
        } catch (JsonParseException e) {
            status = 400;
            result = error("The request body is not valid JSON", status);
        } catch (WordNotFoundException e) {
            status = 404;
            result = error(e.getMessage(), status);
        } catch (DuplicateWordException e) {
            status = 409;
            result = error(e.getMessage(), status);
        } catch (Exception e) {
            log("Request failed", e);   // details go to the console, not to the browser
            status = 500;
            result = error("Server error - see the console", status);
        }
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(GSON.toJson(result));
    }

    private static Object error(String message, int status) {
        return Map.of("error", message, "status", status);
    }

    protected static <T> T body(HttpServletRequest request, Class<T> type) throws IOException {
        // Insisting on this type stops other websites from posting forms to our localhost API.
        String contentType = request.getContentType();
        if (contentType == null || !contentType.startsWith("application/json")) {
            throw new ValidationException("Send JSON with Content-Type: application/json");
        }
        T value = GSON.fromJson(request.getReader(), type);
        if (value == null) {
            throw new ValidationException("Empty request body");
        }
        return value;
    }

    /** "/api/words/apple" gives "apple"; "/api/words" gives null. */
    protected static String pathWord(HttpServletRequest request) {
        String path = request.getPathInfo();
        return path == null || path.length() < 2 ? null : path.substring(1);
    }

    protected static String param(HttpServletRequest request, String name, String fallback) {
        String value = request.getParameter(name);
        return value == null || value.isBlank() ? fallback : value;
    }

    protected static int intParam(HttpServletRequest request, String name, int fallback) {
        try {
            return Integer.parseInt(param(request, name, String.valueOf(fallback)));
        } catch (NumberFormatException e) {
            throw new ValidationException(name + " must be a number");
        }
    }
}
