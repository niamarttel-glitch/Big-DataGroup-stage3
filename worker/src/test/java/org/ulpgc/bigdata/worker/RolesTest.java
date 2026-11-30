package org.ulpgc.bigdata.worker;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RolesTest {

    @Test
    void parsesAndNormalizesRoles() {
        assertEquals(List.of("ingest", "search"),
                List.copyOf(Roles.parse(" Ingest , search ")));
    }

    @Test
    void rejectsUnknownOrEmptyRoles() {
        assertThrows(IllegalArgumentException.class, () -> Roles.parse("crawler"));
        assertThrows(IllegalArgumentException.class, () -> Roles.parse(" , "));
        assertThrows(IllegalArgumentException.class, () -> Roles.parse(null));
    }
}
