package com.ajaib.api.config;

/**
 * Shared TestNG group constants to avoid magic group strings across tests and listeners.
 */
public final class TestGroups {

    public static final String SMOKE = "smoke";
    public static final String REGRESSION = "regression";
    public static final String EDGE_CASE = "edge-case";

    private TestGroups() {
    }
}
