package org.ulpgc.bigdata.worker;

import io.javalin.Javalin;
import io.javalin.http.Context;
import org.ulpgc.bigdata.coordination.ClusterNode;
import org.ulpgc.bigdata.coordination.DocumentStore;
import org.ulpgc.bigdata.coordination.TaskBoard;
import org.ulpgc.bigdata.coordination.TaskRecord;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Internal coordination endpoints, all under /internal. They are not part of the public
 * search API: the gateway must not route /internal to the outside.
 */
final class InternalApi {

    private static final List<String> TASK_TYPES = List.of("ingest", "index");

    private InternalApi() {
    }

    static void register(Javalin app, ClusterNode cluster, TaskBoard board,
                         DocumentStore documents, String workerId) {

        app.get("/internal/cluster/members", ctx -> ctx.json(Map.of(
                "size", cluster.size(), "members", cluster.members())));

        // ---- task board
        app.post("/internal/tasks/{type}/{book_id}", ctx -> {
            String type = taskType(ctx);
            Integer bookId = bookId(ctx);
            if (type == null || bookId == null) return;
            boolean created = board.submit(type, bookId);
            ctx.json(Map.of("key", TaskRecord.keyOf(type, bookId), "created", created));
        });

        app.get("/internal/tasks", ctx -> ctx.json(board.all()));

        app.get("/internal/tasks/{type}/{book_id}", ctx -> {
            String type = taskType(ctx);
            Integer bookId = bookId(ctx);
            if (type == null || bookId == null) return;
            Optional<TaskRecord> task = board.get(type, bookId);
            if (task.isPresent()) {
                ctx.json(task.get());
            } else {
                ctx.status(404).json(Map.of("error", "Task not found"));
            }
        });

        // ---- claiming (what a worker loop does; exposed so it can be tested by hand)
        app.post("/internal/claims/{type}", ctx -> {
            String type = taskType(ctx);
            if (type == null) return;
            Optional<TaskRecord> task = board.claimNext(type, workerId);
            if (task.isPresent()) {
                ctx.json(task.get());
            } else {
                ctx.status(204);
            }
        });

        app.post("/internal/claims/{type}/{book_id}/heartbeat", ctx -> {
            String type = taskType(ctx);
            Integer bookId = bookId(ctx);
            if (type == null || bookId == null) return;
            answer(ctx, board.heartbeat(type, bookId, workerId));
        });

        app.post("/internal/claims/{type}/{book_id}/complete", ctx -> {
            String type = taskType(ctx);
            Integer bookId = bookId(ctx);
            if (type == null || bookId == null) return;
            answer(ctx, board.complete(type, bookId, workerId, "done by " + workerId));
        });

        // ---- shared documents
        app.put("/internal/documents/{book_id}", ctx -> {
            Integer bookId = bookId(ctx);
            if (bookId == null) return;
            String body = ctx.body();
            if (body.isBlank()) {
                ctx.status(400).json(Map.of("error", "Empty document"));
                return;
            }
            DocumentStore.Doc doc = documents.put(bookId, body, workerId);
            ctx.json(summary(doc));
        });

        app.get("/internal/documents/{book_id}", ctx -> {
            Integer bookId = bookId(ctx);
            if (bookId == null) return;
            Optional<DocumentStore.Doc> doc = documents.get(bookId);
            if (doc.isEmpty()) {
                ctx.status(404).json(Map.of("error", "Document not found"));
            } else if ("true".equals(ctx.queryParam("text"))) {
                ctx.json(doc.get());
            } else {
                ctx.json(summary(doc.get()));
            }
        });

        app.get("/internal/documents", ctx -> ctx.json(Map.of("ids", documents.ids())));
    }

    private static Map<String, Object> summary(DocumentStore.Doc doc) {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("book_id", doc.bookId);
        info.put("sha256", doc.sha256);
        info.put("bytes", doc.bytes);
        info.put("stored_by", doc.storedBy);
        info.put("stored_at", doc.storedAt);
        return info;
    }

    private static void answer(Context ctx, boolean accepted) {
        if (accepted) {
            ctx.json(Map.of("accepted", true));
        } else {
            ctx.status(409).json(Map.of("accepted", false,
                    "error", "This worker does not own the task (never claimed, or lease lost)"));
        }
    }

    /** @return the task type, or null after answering 400. */
    private static String taskType(Context ctx) {
        String type = ctx.pathParam("type");
        if (!TASK_TYPES.contains(type)) {
            ctx.status(400).json(Map.of("error", "type must be one of " + TASK_TYPES));
            return null;
        }
        return type;
    }

    /** @return the book id, or null after answering 400. */
    private static Integer bookId(Context ctx) {
        try {
            int id = Integer.parseInt(ctx.pathParam("book_id"));
            if (id > 0) return id;
        } catch (NumberFormatException ignored) {
            // falls through to the 400 below
        }
        ctx.status(400).json(Map.of("error", "book_id must be a positive number"));
        return null;
    }
}
