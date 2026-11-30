package org.ulpgc.bigdata.coordination;

import com.hazelcast.config.Config;
import com.hazelcast.core.Hazelcast;
import com.hazelcast.core.HazelcastInstance;
import com.hazelcast.cluster.Member;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One Hazelcast member living inside a worker process. */
public final class ClusterNode implements AutoCloseable {

    private final HazelcastInstance instance;

    private ClusterNode(HazelcastInstance instance) {
        this.instance = instance;
    }

    public static ClusterNode start(Map<String, String> env, String workerId) {
        Config config = ClusterConfigFactory.build(env, workerId);
        return new ClusterNode(Hazelcast.newHazelcastInstance(config));
    }

    public HazelcastInstance instance() {
        return instance;
    }

    public int size() {
        return instance.getCluster().getMembers().size();
    }

    /** Which members the cluster currently has (evidence for the report). */
    public List<Map<String, Object>> members() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Member member : instance.getCluster().getMembers()) {
            Map<String, Object> info = new LinkedHashMap<>();
            info.put("address", member.getAddress().getHost() + ":" + member.getAddress().getPort());
            info.put("worker_id", member.getAttribute("worker_id"));
            info.put("uuid", member.getUuid().toString());
            info.put("local", member.localMember());
            result.add(info);
        }
        return result;
    }

    @Override
    public void close() {
        instance.shutdown();
    }
}
