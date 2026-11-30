package org.ulpgc.bigdata.worker;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Parses WORKER_ROLES, e.g. "ingest,index,search". */
final class Roles {

    static final String INGEST = "ingest";
    static final String INDEX = "index";
    static final String SEARCH = "search";
    static final String CONTROL = "control";
    static final List<String> ALL = List.of(INGEST, INDEX, SEARCH, CONTROL);

    private Roles() {
    }

    static Set<String> parse(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("WORKER_ROLES is empty. Valid roles: " + ALL);
        }
        Set<String> roles = new LinkedHashSet<>();
        Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(role -> !role.isEmpty())
                .forEach(role -> {
                    String normalized = role.toLowerCase();
                    if (!ALL.contains(normalized)) {
                        throw new IllegalArgumentException(
                                "Unknown role '" + role + "'. Valid roles: " + ALL);
                    }
                    roles.add(normalized);
                });
        if (roles.isEmpty()) {
            throw new IllegalArgumentException("WORKER_ROLES is empty. Valid roles: " + ALL);
        }
        return roles;
    }
}
