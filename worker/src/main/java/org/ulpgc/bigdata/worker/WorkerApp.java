package org.ulpgc.bigdata.worker;

import com.google.gson.Gson;
import io.javalin.Javalin;
import org.ulpgc.bigdata.common.NodeContext;
import org.ulpgc.bigdata.common.RequestTracing;
import org.ulpgc.bigdata.common.StructuredLog;

import java.io.IOException;
import java.util.Map;
import java.util.Set;

/**
 * Generic worker: one program, any combination of roles.
 * The roles are chosen at start-up with WORKER_ROLES, no recompilation needed.
 *
 *   WORKER_ROLES  comma-separated: ingest,index,search,control (default ingest,index,search)
 *   WORKER_PORT   HTTP port (default 7010)
 *   WORKER_ID     worker identity (default {hostname}-{port})
 *   NODE_HOSTNAME optional hostname override
 *
 * A role that is not enabled has no routes (HTTP 404).
 */
public final class WorkerApp {

    private WorkerApp() {
    }

    public static void main(String[] args) throws IOException {
        Map<String, String> env = System.getenv();
        Set<String> roles = Roles.parse(env.getOrDefault("WORKER_ROLES", "ingest,index,search"));
        int port = Integer.parseInt(env.getOrDefault("WORKER_PORT", "7010"));
        NodeContext node = NodeContext.fromEnvironment(env, roles, port);

        Gson gson = new Gson();
        Javalin app = Javalin.create(config ->
                config.jsonMapper(new io.javalin.json.JavalinGson(gson, true)));

        RequestTracing.install(app, node);

        app.get("/health", ctx -> ctx.json(node.describe()));
        app.get("/worker/info", ctx -> ctx.json(node.describe()));

        if (roles.contains(Roles.INGEST)) {
            org.ulpgc.bigdata.ingestion.App.registerRoutes(app);
        }
        if (roles.contains(Roles.INDEX)) {
            org.ulpgc.bigdata.indexing.App.registerRoutes(app);
        }
        if (roles.contains(Roles.SEARCH)) {
            org.ulpgc.bigdata.search.App.registerRoutes(app);
        }
        if (roles.contains(Roles.CONTROL)) {
            org.ulpgc.bigdata.control.App.registerRoutes(app);
        }

        app.start(port);

        StructuredLog.event(node, "worker_started", Map.of("roles", String.join(",", roles), "port", port));
    }
}
