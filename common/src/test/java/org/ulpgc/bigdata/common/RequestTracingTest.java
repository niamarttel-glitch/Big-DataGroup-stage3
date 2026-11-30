package org.ulpgc.bigdata.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RequestTracingTest {

    @Test
    void mapsPathsToRoles() {
        assertEquals("ingest", RequestTracing.roleFor("/ingest/1342"));
        assertEquals("index", RequestTracing.roleFor("/index/update/1342"));
        assertEquals("search", RequestTracing.roleFor("/search"));
        assertEquals("control", RequestTracing.roleFor("/books/1/ingest"));
        assertEquals("other", RequestTracing.roleFor("/unknown"));
    }
}
