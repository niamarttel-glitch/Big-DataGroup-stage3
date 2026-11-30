package org.ulpgc.bigdata.common;

import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Identity of the running worker: physical host, worker id, process and roles.
 * Everything is read from environment variables, never from source code.
 *
 * NODE_HOSTNAME  overrides the detected hostname (useful in containers).
 * WORKER_ID      identity of this worker; default is "{hostname}-{port}".
 */
public final class NodeContext {

    private final String hostname;
    private final String workerId;
    private final long processId;
    private final int cpus;
    private final int port;
    private final Set<String> roles;

    private NodeContext(String hostname, String workerId, long processId,
                        int cpus, int port, Set<String> roles) {
        this.hostname = hostname;
        this.workerId = workerId;
        this.processId = processId;
        this.cpus = cpus;
        this.port = port;
        this.roles = roles;
    }

    public static NodeContext fromEnvironment(Map<String, String> env, Set<String> roles, int port) {
        String hostname = clean(env.get("NODE_HOSTNAME"));
        if (hostname == null) {
            hostname = detectHostname();
        }
        String workerId = clean(env.get("WORKER_ID"));
        if (workerId == null) {
            workerId = hostname + "-" + port;
        }
        return new NodeContext(hostname, workerId, ProcessHandle.current().pid(),
                Runtime.getRuntime().availableProcessors(), port, roles);
    }

    public String hostname() {
        return hostname;
    }

    public String workerId() {
        return workerId;
    }

    public long processId() {
        return processId;
    }

    public Set<String> roles() {
        return roles;
    }

    /** Snapshot used by /health and /worker/info. */
    public Map<String, Object> describe() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("status", "running");
        info.put("worker_id", workerId);
        info.put("host", hostname);
        info.put("port", port);
        info.put("pid", processId);
        info.put("roles", new ArrayList<>(roles));
        info.put("cpus", cpus);
        info.put("jvm_threads", ManagementFactory.getThreadMXBean().getThreadCount());
        return info;
    }

    private static String detectHostname() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException e) {
            String fromEnv = clean(System.getenv("HOSTNAME"));
            if (fromEnv == null) {
                fromEnv = clean(System.getenv("COMPUTERNAME"));
            }
            return fromEnv == null ? "unknown-host" : fromEnv;
        }
    }

    private static String clean(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
