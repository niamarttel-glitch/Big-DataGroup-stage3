package org.ulpgc.bigdata.common;

import io.javalin.Javalin;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Gives every HTTP request an id and records which worker handled it.
 *
 * Request id: taken from the X-Request-Id header if the caller sent one, otherwise generated.
 * Response headers: X-Request-Id, X-Worker-Id and X-Node-Host (evidence of who answered).
 * Log: one "request" event per call (except /health) with role, status and duration.
 */
public final class RequestTracing {

    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    private static final String ID_ATTRIBUTE = "trace.id";
    private static final String START_ATTRIBUTE = "trace.start";

    private RequestTracing() {
    }

    public static void install(Javalin app, NodeContext node) {
        app.before(ctx -> {
            String id = ctx.header(REQUEST_ID_HEADER);
            if (id == null || id.isBlank()) {
                id = UUID.randomUUID().toString();
            }
            ctx.attribute(ID_ATTRIBUTE, id);
            ctx.attribute(START_ATTRIBUTE, System.nanoTime());
            ctx.header(REQUEST_ID_HEADER, id);
            ctx.header("X-Worker-Id", node.workerId());
            ctx.header("X-Node-Host", node.hostname());
        });

        app.after(ctx -> {
            String path = ctx.path();
            if (path.equals("/health")) {
                return;
            }
            String id = ctx.attribute(ID_ATTRIBUTE);
            Long start = ctx.attribute(START_ATTRIBUTE);
            long millis = start == null ? -1 : (System.nanoTime() - start) / 1_000_000;

            Map<String, Object> fields = new LinkedHashMap<>();
            fields.put("request_id", id);
            fields.put("role", roleFor(path));
            fields.put("method", ctx.method().name());
            fields.put("path", path);
            fields.put("status", ctx.statusCode());
            fields.put("duration_ms", millis);
            StructuredLog.event(node, "request", fields);
        });
    }

    /** Maps a public path to the task type that served it. */
    static String roleFor(String path) {
        if (path.startsWith("/ingest")) return "ingest";
        if (path.startsWith("/index")) return "index";
        if (path.startsWith("/search")) return "search";
        if (path.startsWith("/books") || path.startsWith("/workflow")) return "control";
        return "other";
    }
}
