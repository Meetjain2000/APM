package com.apm.agent;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class FunctionLogger {
    private static final ConcurrentHashMap<String, AtomicInteger> shortCallCounter = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, AtomicInteger> maxDepthCounter = new ConcurrentHashMap<>();

    public static void log(FunctionCallRecord record) {
        if (record.getDurationMs() < Config.MIN_FUNCTION_COLLECTION_DURATION_MS) {
            incrementShortCallCounter(record.getFunctionName());
            return;
        }
        String jsonLine = "APM_RECORD " + record.toJson();

        if (Config.LOG_FILE != null && !Config.LOG_FILE.isBlank()) {
            AsyncExporter.submit(jsonLine);
        } else {
            System.out.println(jsonLine);
        }
    }

    public static void incrementShortCallCounter(String fn) {
        shortCallCounter.computeIfAbsent(fn, k -> new AtomicInteger()).incrementAndGet();
    }

    public static void incrementMaxDepthCounter(String fn) {
        maxDepthCounter.computeIfAbsent(fn, k -> new AtomicInteger()).incrementAndGet();
    }

    public static void reportMetrics() {
        System.out.println("Short Call Counts: " + shortCallCounter);
        System.out.println("Max Depth Violations: " + maxDepthCounter);
    }
}
