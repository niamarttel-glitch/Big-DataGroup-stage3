package org.ulpgc.bigdata.common;

import com.google.gson.Gson;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One JSON object per line on stdout. Every line carries the host, worker id
 * and pid so logs from different nodes can be merged into a node-by-task matrix.
 * (slf4j/Javalin logging goes to stderr, so a redirect of stdout only holds these lines.)
 */
public final class StructuredLog {

    private static final Gson GSON = new Gson();

    private StructuredLog() {
    }

    public static void event(NodeContext node, String event, Map<String, Object> fields) {
        Map<String, Object> line = new LinkedHashMap<>();
        line.put("ts", Instant.now().toString());
        line.put("event", event);
        line.put("host", node.hostname());
        line.put("worker_id", node.workerId());
        line.put("pid", node.processId());
        if (fields != null) {
            line.putAll(fields);
        }
        System.out.println(GSON.toJson(line));
    }
}
