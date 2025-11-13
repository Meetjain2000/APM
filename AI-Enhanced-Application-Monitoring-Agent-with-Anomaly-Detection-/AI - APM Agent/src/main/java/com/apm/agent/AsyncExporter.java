package com.apm.agent;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.LinkedBlockingQueue;

public class AsyncExporter {
    private static final LinkedBlockingQueue<String> queue = new LinkedBlockingQueue<>(10000);
    private static volatile boolean started = false;
    private static volatile long linesWritten = 0L;
    private static volatile long droppedOffers = 0L;
    private static volatile String lastError = null;

    public static void startIfNeeded() {
        if (started || Config.LOG_FILE == null || Config.LOG_FILE.isBlank()) return;
        started = true;

        Thread t = new Thread(() -> {
            try (FileOutputStream fos = new FileOutputStream(Config.LOG_FILE, true);
                 OutputStreamWriter w = new OutputStreamWriter(fos, StandardCharsets.UTF_8);
                 BufferedWriter bw = new BufferedWriter(w)) {
                while (true) {
                    String line = queue.take();
                    bw.write(line);
                    bw.write('\n');
                    bw.flush();
                    linesWritten++;
                }
            } catch (Throwable e) {
                lastError = e.toString();
                System.err.println("APM AsyncExporter error: " + e);
            }
        }, "apm-exporter");

        t.setDaemon(true);
        t.start();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try (FileWriter fw = new FileWriter(Config.LOG_FILE, true)) {
                String s;
                while ((s = queue.poll()) != null) {
                    fw.write(s);
                    fw.write('\n');
                }
            } catch (IOException e) {
                lastError = e.toString();
                System.err.println("APM AsyncExporter shutdown flush error: " + e);
            }
            System.err.println("APM AsyncExporter stats: linesWritten=" + linesWritten + ", droppedOffers=" + droppedOffers + (lastError != null ? ", lastError=\"" + lastError + "\"" : ""));
        }, "apm-exporter-shutdown"));

        Thread reporter = new Thread(() -> {
            try {
                while (true) {
                    Thread.sleep(10_000);
                    System.err.println("APM AsyncExporter stats: linesWritten=" + linesWritten + ", droppedOffers=" + droppedOffers + (lastError != null ? ", lastError=\"" + lastError + "\"" : ""));
                }
            } catch (InterruptedException ignored) { }
        }, "apm-exporter-health");
        reporter.setDaemon(true);
        reporter.start();
    }

    public static void submit(String jsonLine) {
        boolean ok = queue.offer(jsonLine); // drop if full
        if (!ok) {
            droppedOffers++;
        }
    }
}
