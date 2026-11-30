package org.ulpgc.bigdata.common;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class NodeContextTest {

    @Test
    void usesEnvironmentOverrides() {
        NodeContext node = NodeContext.fromEnvironment(
                Map.of("NODE_HOSTNAME", "pc-lab-01", "WORKER_ID", "worker-a"), Set.of("search"), 7010);
        assertEquals("pc-lab-01", node.hostname());
        assertEquals("worker-a", node.workerId());
    }

    @Test
    void defaultsWorkerIdToHostnameAndPort() {
        NodeContext node = NodeContext.fromEnvironment(
                Map.of("NODE_HOSTNAME", "pc-lab-02"), Set.of("index"), 7011);
        assertEquals("pc-lab-02-7011", node.workerId());
        assertFalse(node.describe().isEmpty());
    }
}
