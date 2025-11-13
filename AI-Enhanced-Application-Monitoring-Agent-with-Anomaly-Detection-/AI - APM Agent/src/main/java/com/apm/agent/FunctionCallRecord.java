// FunctionCallRecord.java
package com.apm.agent;

import java.util.concurrent.atomic.AtomicLong;

public class FunctionCallRecord {
    private static final AtomicLong ID_GENERATOR = new AtomicLong();

    private final long callId;
    private final long parentCallId;
    private final String functionName;
    private final long startNanos;
    private final long startEpochMs;
    private final long threadId;
    private final String threadName;
    private long endNanos;
    private long durationMs;
    private boolean completed;
    private boolean exceptionThrown;
    private String exceptionType;
    private String exceptionMessage;
    private final int depth;

    public FunctionCallRecord(long parentCallId, String functionName, int depth, long threadId, String threadName) {
        this.callId = ID_GENERATOR.incrementAndGet();
        this.parentCallId = parentCallId;
        this.functionName = functionName;
        this.startNanos = System.nanoTime();
        this.startEpochMs = System.currentTimeMillis();
        this.threadId = threadId;
        this.threadName = threadName;
        this.depth = depth;
        this.completed = false;
    }

    public long getCallId() { return callId; }
    public long getParentCallId() { return parentCallId; }
    public String getFunctionName() { return functionName; }
    public long getDurationMs() { return durationMs; }
    public boolean isExceptionThrown() { return exceptionThrown; }
    public int getDepth() { return depth; }
    public long getStartEpochMs() { return startEpochMs; }
    public long getThreadId() { return threadId; }
    public String getThreadName() { return threadName; }

    public void markCompletion(Throwable throwable) {
        this.endNanos = System.nanoTime();
        this.durationMs = (endNanos - startNanos) / 1_000_000L;
        this.completed = true;
        if (throwable != null) {
            this.exceptionThrown = true;
            this.exceptionType = throwable.getClass().getName();
            String msg = throwable.getMessage();
            // guard message length to keep log lines compact
            if (msg != null && msg.length() > 512) {
                msg = msg.substring(0, 512);
            }
            this.exceptionMessage = msg;
        } else {
            this.exceptionThrown = false;
        }
    }

    public String toJson() {
        return "{\"callId\":" + callId +
                ",\"parentId\":" + parentCallId +
                ",\"fn\":\"" + functionName + "\"" +
                ",\"ts\":" + startEpochMs +
                ",\"durMs\":" + durationMs +
                ",\"exc\":" + exceptionThrown +
                (exceptionThrown && exceptionType != null ? ",\"excType\":\"" + escape(exceptionType) + "\"" : "") +
                (exceptionThrown && exceptionMessage != null ? ",\"excMsg\":\"" + escape(exceptionMessage) + "\"" : "") +
                ",\"threadId\":" + threadId +
                ",\"thread\":\"" + escape(threadName) + "\"" +
                ",\"depth\":" + depth +
                "}";
    }

    private static String escape(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    @Override
    public String toString() { return toJson(); }
}
