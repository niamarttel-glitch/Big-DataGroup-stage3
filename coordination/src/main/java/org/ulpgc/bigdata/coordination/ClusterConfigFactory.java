package org.ulpgc.bigdata.coordination;

import com.hazelcast.config.Config;
import com.hazelcast.config.JoinConfig;
import com.hazelcast.config.NetworkConfig;
import com.hazelcast.config.TcpIpConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Builds the Hazelcast configuration from environment variables only.
 *
 * HZ_CLUSTER_NAME        cluster name, nodes with different names never join (default search-engine)
 * HZ_DISCOVERY           tcp (default) | multicast
 * HZ_MEMBERS             tcp only: comma-separated IPs or ip:port of the nodes (may include this node)
 * HZ_PORT                local port (default 5701)
 * HZ_PORT_AUTOINCREMENT  true (default) tries the next ports if busy (needed for 2 nodes on one PC)
 * HZ_INTERFACE           bind to this interface, wildcards allowed, e.g. 100.*.*.* for Tailscale
 * HZ_PUBLIC_ADDRESS      address announced to other members when behind NAT/containers
 * HZ_BACKUP_COUNT        synchronous backups per partition (default 1: survives losing 1 node)
 */
public final class ClusterConfigFactory {

    private ClusterConfigFactory() {
    }

    public static Config build(Map<String, String> env, String workerId) {
        Config config = new Config();
        config.setClusterName(value(env, "HZ_CLUSTER_NAME", "search-engine"));
        config.setProperty("hazelcast.logging.type", "slf4j");
        config.getMemberAttributeConfig().setAttribute("worker_id", workerId);

        NetworkConfig network = config.getNetworkConfig();
        network.setPort(Integer.parseInt(value(env, "HZ_PORT", "5701")));
        network.setPortAutoIncrement(Boolean.parseBoolean(value(env, "HZ_PORT_AUTOINCREMENT", "true")));

        String networkInterface = value(env, "HZ_INTERFACE", "");
        if (!networkInterface.isEmpty()) {
            network.getInterfaces().setEnabled(true).addInterface(networkInterface);
        }
        String publicAddress = value(env, "HZ_PUBLIC_ADDRESS", "");
        if (!publicAddress.isEmpty()) {
            network.setPublicAddress(publicAddress);
        }

        JoinConfig join = network.getJoin();
        join.getAutoDetectionConfig().setEnabled(false);
        String discovery = value(env, "HZ_DISCOVERY", "tcp").toLowerCase(Locale.ROOT);
        switch (discovery) {
            case "multicast" -> {
                join.getTcpIpConfig().setEnabled(false);
                join.getMulticastConfig().setEnabled(true);
            }
            case "tcp" -> {
                join.getMulticastConfig().setEnabled(false);
                TcpIpConfig tcp = join.getTcpIpConfig();
                tcp.setEnabled(true);
                for (String member : parseMembers(value(env, "HZ_MEMBERS", ""))) {
                    tcp.addMember(member);
                }
            }
            default -> throw new IllegalArgumentException(
                    "HZ_DISCOVERY must be 'tcp' or 'multicast', got '" + discovery + "'");
        }

        int backups = Integer.parseInt(value(env, "HZ_BACKUP_COUNT", "1"));
        config.getMapConfig("default").setBackupCount(backups).setAsyncBackupCount(0);
        return config;
    }

    public static List<String> parseMembers(String members) {
        List<String> result = new ArrayList<>();
        if (members == null) return result;
        for (String member : members.split(",")) {
            String trimmed = member.trim();
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return result;
    }

    private static String value(Map<String, String> env, String name, String fallback) {
        String raw = env.get(name);
        return raw == null || raw.isBlank() ? fallback : raw.trim();
    }
}
