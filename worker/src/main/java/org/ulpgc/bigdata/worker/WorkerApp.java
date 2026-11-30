package org.ulpgc.bigdata.worker;

import com.google.gson.Gson;
import io.javalin.Javalin;
import org.ulpgc.bigdata.common.NodeContext;
import org.ulpgc.bigdata.common.RequestTracing;
import org.ulpgc.bigdata.common.StructuredLog;
import org.ulpgc.bigdata.coordination.ClusterNode;
import org.ulpgc.bigdata.coordination.DocumentStore;
import org.ulpgc.bigdata.coordination.TaskBoard;

import java.io.IOException;
import java.util.LinkedHashMap;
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
 *   HZ_ENABLED    false = run without the cluster (default true); other HZ_* in ClusterConfigFactory
 *   TASK_LEASE_MS lease given to a worker that claims a task (default 30000)
 *   TASK_MAX_ATTEMPTS attempts before a task is marked FAILED (default 3)
 *
 * A role that is not enabled has no routes (HTTP 404).
 */
public final class WorkerApp {

    private WorkerApp() {
    }

    private static Map<String, Object> info(NodeContext node, ClusterNode cluster) {
        Map<String, Object> info = new LinkedHashMap<>(node.describe());
        info.put("cluster_size", cluster == null ? null : cluster.size());
        return info;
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

        ClusterNode cluster = null;
        if (!"false".equalsIgnoreCase(env.getOrDefault("HZ_ENABLED", "true"))) {
            cluster = ClusterNode.start(env, node.workerId());
            ClusterNode started = cluster;
            Runtime.getRuntime().addShutdownHook(new Thread(started::close));
            TaskBoard board = new TaskBoard(cluster.instance(),
                    Long.parseLong(env.getOrDefault("TASK_LEASE_MS", "30000")),
                    Integer.parseInt(env.getOrDefault("TASK_MAX_ATTEMPTS", "3")));
            DocumentStore documents = new DocumentStore(cluster.instance());
            InternalApi.register(app, cluster, board, documents, node.workerId());
        }
        final ClusterNode clusterForInfo = cluster;

        app.get("/health", ctx -> ctx.json(info(node, clusterForInfo)));
        app.get("/worker/info", ctx -> ctx.json(info(node, clusterForInfo)));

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
