package org.example;

import java.util.Random;

public class SpikyTestApp {

    private static final Random RND = new Random();

    public static void main(String[] args) throws InterruptedException {
        System.out.println("Starting SpikyTestApp... Press Ctrl+C to stop.");
        for (int i = 0; i < 2000; i++) {
            // simulate user transaction
            handleRequest(i);

            // small pause between transactions
            Thread.sleep(50 + RND.nextInt(50));
        }
        System.out.println("SpikyTestApp finished.");
    }

    // Top-level entry (like a controller)
    public static void handleRequest(int n) {
        try {
            // A bit of routing randomness
            if (n % 5 == 0) {
                routeA(n);
            } else if (n % 7 == 0) {
                routeB(n);
            } else {
                routeC(n);
            }
        } catch (RuntimeException e) {
            // simulate handled error
            System.err.println("Handled error: " + e.getMessage());
        }
    }

    static void routeA(int n) {
        // nested work: service -> repo
        serviceAlpha(n);
        if (n % 9 == 0) {
            repoAlpha(n);
        }
    }

    static void routeB(int n) {
        serviceBeta(n);
        repoBeta(n);
    }

    static void routeC(int n) {
        serviceGamma(n);
        // sometimes deep nesting
        if (n % 13 == 0) {
            helperDeep1();
        }
    }

    static void serviceAlpha(int n) {
        sleepJitter(120, 260);
        // spike sometimes
        maybeSpike(0.03, 800, 1500);
        // sometimes exception (caught at handleRequest)
        if (n % 97 == 0) throw new RuntimeException("Synthetic serviceAlpha exception");
        repoAlpha(n);
    }

    static void serviceBeta(int n) {
        sleepJitter(80, 180);
        repoBeta(n);
    }

    static void serviceGamma(int n) {
        sleepJitter(40, 120);
        // random extra nesting
        if (n % 11 == 0) helperDeep2();
    }

    static void repoAlpha(int n) {
        sleepJitter(60, 140);
    }

    static void repoBeta(int n) {
        sleepJitter(90, 220);
        maybeSpike(0.02, 1000, 2000);
    }

    static void helperDeep1() {
        sleepJitter(30, 60);
        helperDeep2();
    }

    static void helperDeep2() {
        sleepJitter(20, 50);
        helperDeep3();
    }

    static void helperDeep3() {
        sleepJitter(10, 40);
    }

    // ----- utilities -----
    static void sleepJitter(int minMs, int maxMs) {
        int dur = minMs + RND.nextInt(Math.max(1, (maxMs - minMs)));
        safeSleep(dur);
    }

    static void maybeSpike(double probability, int minMs, int maxMs) {
        if (RND.nextDouble() < probability) {
            int dur = minMs + RND.nextInt(Math.max(1, (maxMs - minMs)));
            safeSleep(dur);
        }
    }

    static void safeSleep(int ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) {}
    }
}
