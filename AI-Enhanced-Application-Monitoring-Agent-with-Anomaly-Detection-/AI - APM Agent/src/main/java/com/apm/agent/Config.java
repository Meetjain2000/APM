package com.apm.agent;

import java.util.HashMap;
import java.util.Map;

public class Config {
    public static volatile int MIN_FUNCTION_COLLECTION_DURATION_MS = 10;
    public static volatile int MAX_DEPTH = 10;
    public static volatile double SAMPLING = 1.0; // 1.0 = 100%
    public static volatile String packagesPath = null;
    public static volatile boolean DEBUG_ENTRY_EXIT = false;
    public static volatile String LOG_FILE = null;

    public static boolean shouldSkipShortCalls() {
        return MIN_FUNCTION_COLLECTION_DURATION_MS > 0;
    }

    public static boolean shouldSample() {
        return SAMPLING >= 1.0 || Math.random() < SAMPLING;
    }

    public static void loadFromAgentArgs(String agentArgs) {
        if (agentArgs == null || agentArgs.isBlank()) return;
        Map<String, String> map = parseKv(agentArgs);
        if (map.containsKey("minMs")) MIN_FUNCTION_COLLECTION_DURATION_MS = Integer.parseInt(map.get("minMs"));
        if (map.containsKey("maxDepth")) MAX_DEPTH = Integer.parseInt(map.get("maxDepth"));
        if (map.containsKey("sampling")) SAMPLING = Double.parseDouble(map.get("sampling"));
        if (map.containsKey("packages")) packagesPath = map.get("packages");
        if (map.containsKey("debug")) DEBUG_ENTRY_EXIT = Boolean.parseBoolean(map.get("debug"));
        if (map.containsKey("logFile")) LOG_FILE = map.get("logFile");
    }

    private static Map<String, String> parseKv(String s) {
        Map<String, String> out = new HashMap<>();
        for (String part : s.split(",")) {
            int i = part.indexOf('=');
            if (i > 0) out.put(part.substring(0, i).trim(), part.substring(i + 1).trim());
        }
        return out;
    }
}
