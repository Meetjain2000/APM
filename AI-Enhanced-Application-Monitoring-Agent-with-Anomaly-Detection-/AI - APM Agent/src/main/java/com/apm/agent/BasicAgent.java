package com.apm.agent;

import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.matcher.ElementMatchers;

import java.io.IOException;
import java.lang.instrument.Instrumentation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.ProtectionDomain;
import java.util.*;
import java.util.stream.Collectors;

import static net.bytebuddy.matcher.ElementMatchers.*;

public class BasicAgent {

    public static void premain(String agentArgs, Instrumentation inst) {
        Config.loadFromAgentArgs(agentArgs);
        AsyncExporter.startIfNeeded();

        List<String> includedPackages = loadPackages(Config.packagesPath);
        if (includedPackages.isEmpty()) {
            includedPackages = List.of("org.example");
        }

        AgentBuilder builder = new AgentBuilder.Default()
                .ignore(nameStartsWith("net.bytebuddy.")
                        .or(nameStartsWith("java."))
                        .or(nameStartsWith("jdk."))
                        .or(nameStartsWith("sun."))
                        .or(nameStartsWith("javax."))
                        .or(isSynthetic()))
                .with(AgentBuilder.Listener.NoOp.INSTANCE);
        // NOTE: we removed .disableClassFormatChanges() to avoid blocking Advice on some JDKs

        for (String pkg : includedPackages) {
            builder = builder
                    .type(ElementMatchers.nameStartsWith(pkg))
                    .transform((b, td, cl, module, pd) ->
                            b.method(ElementMatchers.isMethod()
                                            .and(ElementMatchers.not(ElementMatchers.isSynthetic()))
                                            .and(ElementMatchers.not(ElementMatchers.isBridge())))
                                    .intercept(Advice.to(MethodAdvice.class)));
        }

        builder.installOn(inst);
        System.out.println("Agent configured for packages: " + includedPackages);
    }

    private static List<String> loadPackages(String packagesPath) {
        try {
            if (packagesPath == null || packagesPath.isBlank()) return List.of();
            return Files.readAllLines(Path.of(packagesPath)).stream()
                    .map(String::trim)
                    .filter(s -> !s.isEmpty() && !s.startsWith("#"))
                    .collect(Collectors.toList());
        } catch (IOException e) {
            System.err.println("Package config load failed: " + e.getMessage());
            return List.of();
        }
    }
}
