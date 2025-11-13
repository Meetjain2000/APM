package com.apm.agent;

import net.bytebuddy.asm.Advice;
import java.lang.reflect.Method;
import java.util.Arrays;

public class MethodAdvice {
    @Advice.OnMethodEnter
    static long onEnter(@Advice.Origin Method method) {
        if (!Config.shouldSample()) return -1L;

        if (CallContext.getDepth() >= Config.MAX_DEPTH) {
            FunctionLogger.incrementMaxDepthCounter(method.getName());
            return -1L;
        }

        if (Config.DEBUG_ENTRY_EXIT) {
            System.out.println(">> Entering: " + method.getDeclaringClass().getName() + "." + method.getName());
            System.out.println("   Annotations: " + Arrays.toString(method.getDeclaredAnnotations()));
        }

        return CallContext.enter(method.toGenericString()).getCallId();
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    static void onExit(@Advice.Origin Method method,
                       @Advice.Enter long callId,
                       @Advice.Thrown Throwable throwable) {
        if (callId == -1L) return;
        boolean exceptionThrown = (throwable != null);
        CallContext.exit(throwable);
        if (Config.DEBUG_ENTRY_EXIT) {
            if (exceptionThrown) {
                System.out.println("!! Exception in: " + method.getName() + " -> " + throwable);
            } else {
                System.out.println("<< Exiting: " + method.getDeclaringClass().getName() + "." + method.getName());
            }
        }
    }
}
