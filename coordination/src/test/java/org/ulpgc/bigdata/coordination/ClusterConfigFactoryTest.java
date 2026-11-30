package org.ulpgc.bigdata.coordination;

import com.hazelcast.config.Config;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClusterConfigFactoryTest {

    @Test
    void tcpIsTheDefaultAndUsesTheMemberList() {
        Config config = ClusterConfigFactory.build(
                Map.of("HZ_MEMBERS", "100.1.1.1, 100.1.1.2"), "w1");
        var join = config.getNetworkConfig().getJoin();
        assertTrue(join.getTcpIpConfig().isEnabled());
        assertFalse(join.getMulticastConfig().isEnabled());
        assertEquals(List.of("100.1.1.1", "100.1.1.2"), join.getTcpIpConfig().getMembers());
    }

    @Test
    void multicastCanBeSelected() {
        Config config = ClusterConfigFactory.build(Map.of("HZ_DISCOVERY", "multicast"), "w1");
        var join = config.getNetworkConfig().getJoin();
        assertTrue(join.getMulticastConfig().isEnabled());
        assertFalse(join.getTcpIpConfig().isEnabled());
    }

    @Test
    void rejectsUnknownDiscovery() {
        assertThrows(IllegalArgumentException.class,
                () -> ClusterConfigFactory.build(Map.of("HZ_DISCOVERY", "magic"), "w1"));
    }

    @Test
    void parsesMemberList() {
        assertEquals(List.of("a", "b:5702"), ClusterConfigFactory.parseMembers(" a , ,b:5702 "));
    }
}
