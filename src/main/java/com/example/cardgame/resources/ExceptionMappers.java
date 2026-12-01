package com.example.cardgame.resources;

import com.example.cardgame.exceptions.ConflictException;
import com.example.cardgame.exceptions.ResourceNotFoundException;
import io.dropwizard.jersey.errors.LoggingExceptionMapper;
import io.dropwizard.jersey.validation.JerseyViolationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import org.glassfish.jersey.server.ParamException;

import java.util.List;
import java.util.stream.Collectors;

/** Maps request and validation errors to HTTP status codes with an ErrorResponse body. */
public final class ExceptionMappers {
    public record ErrorResponse(int code, String message) {
    }

    private ExceptionMappers() {
    }

    public static List<Object> all() {
        return List.of(new ResourceNotFoundMapper(), new ConflictMapper(),
                new QueryParamMapper(), new ValidationMapper(),
                new LoggingExceptionMapper<Throwable>() {
                });
    }

    static Response error(int status, String message) {
        return Response.status(status).type(MediaType.APPLICATION_JSON_TYPE)
                .entity(new ErrorResponse(status, message)).build();
    }

    public static class ResourceNotFoundMapper implements ExceptionMapper<ResourceNotFoundException> {
        @Override
        public Response toResponse(ResourceNotFoundException e) {
            return error(404, e.getMessage());
        }
    }

    public static class ConflictMapper implements ExceptionMapper<ConflictException> {
        @Override
        public Response toResponse(ConflictException e) {
            return error(409, e.getMessage());
        }
    }

    /** A query parameter that can't be converted, e.g. ?count=abc. JAX-RS would otherwise return 404. */
    public static class QueryParamMapper implements ExceptionMapper<ParamException.QueryParamException> {
        @Override
        public Response toResponse(ParamException.QueryParamException e) {
            return error(400, "Invalid value for " + e.getParameterName());
        }
    }

    public static class ValidationMapper implements ExceptionMapper<JerseyViolationException> {
        @Override
        public Response toResponse(JerseyViolationException e) {
            String message = e.getConstraintViolations().stream()
                    .map(v -> lastNode(v.getPropertyPath().toString()) + " " + v.getMessage())
                    .sorted()
                    .collect(Collectors.joining(", "));
            return error(400, message);
        }

        /** "create.query param name" becomes "name". */
        private static String lastNode(String path) {
            return path.substring(path.lastIndexOf('.') + 1).replaceFirst("^\\w+ param ", "");
        }
    }
}
