package com.eighteenChen.framework.common.util.spring;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.io.ClassPathResource;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * HandlerMethod 源码定位工具
 */
public final class HandlerMethodSourceLocator {

    private HandlerMethodSourceLocator() {
    }

    public static Optional<String> locate(ProceedingJoinPoint joinPoint) {
        if (!(joinPoint.getSignature() instanceof MethodSignature methodSignature)) {
            return Optional.empty();
        }
        return locate(methodSignature.getMethod());
    }

    public static Optional<String> locate(Method method) {
        if (method == null) {
            return Optional.empty();
        }
        Class<?> clazz = method.getDeclaringClass();
        try {
            String classpathFile = clazz.getName().replace('.', '/') + ".class";
            ClassPathResource resource = new ClassPathResource(classpathFile);
            String classFilePath = resource.getFile().getAbsolutePath().replace('\\', '/');
            String sourceFilePath = classFilePath
                    .replace("/target/classes/", "/src/main/java/")
                    .replace(".class", ".java");
            List<String> clazzContents = Files.readAllLines(Path.of(sourceFilePath), StandardCharsets.UTF_8);
            Optional<Integer> lineNumber = IntStream.range(0, clazzContents.size())
                    .filter(i -> clazzContents.get(i).contains(" " + method.getName() + "("))
                    .mapToObj(i -> i + 1)
                    .findFirst();
            if (lineNumber.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(String.format("%s(%s.java:%d)",
                    clazz.getName(), clazz.getSimpleName(), lineNumber.get()));
        } catch (Exception ignore) {
            return Optional.empty();
        }
    }
}
