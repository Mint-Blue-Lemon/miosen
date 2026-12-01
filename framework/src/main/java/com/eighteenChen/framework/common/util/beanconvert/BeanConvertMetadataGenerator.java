package com.eighteenChen.framework.common.util.beanconvert;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.*;
import com.github.javaparser.ast.stmt.Statement;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 扫描源码中 BeanConvert 调用并生成元数据。
 *
 * 支持：
 * 1. BeanConvert.to(Source.class, Target.class, source)
 * 2. BeanConvert.to(Source.class, Target.class, source, Set.of(...))
 * 3. BeanConvert.copy(Source.class, Target.class, source, target)
 * 4. BeanConvert.copy(Source.class, Target.class, source, target, Set.of(...))
 * 5. BeanConvert.to(source, Target.class)    // 兼容旧写法
 * 6. BeanConvert.copy(source, target)        // 兼容旧写法
 */
public class BeanConvertMetadataGenerator {

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            throw new IllegalArgumentException("Usage: BeanConvertMetadataGenerator <sourceRoot> <outputFile>");
        }
        if (args[0] == null || args[0].isBlank()) {
            throw new IllegalArgumentException("sourceRoot 不能为空");
        }
        if (args[1] == null || args[1].isBlank()) {
            throw new IllegalArgumentException("outputFile 不能为空");
        }

        Path inputRoot = Paths.get(args[0]).toAbsolutePath().normalize();
        Path sourceRoot = resolveModuleRoot(inputRoot);
        Path outputFile = Paths.get(args[1]);

        Set<String> lines = new LinkedHashSet<>();
        ScanStats stats = new ScanStats();
        JavaParser parser = new JavaParser(new ParserConfiguration());

        try (var stream = Files.walk(sourceRoot)) {
            List<Path> javaFiles = stream
                    .filter(path -> path.toString().endsWith(".java"))
                    .filter(path -> path.toString().replace('\\', '/').contains("src/main/java"))
                    .filter(path -> !path.toString().replace('\\', '/').contains("/target/"))
                    .toList();

            stats.totalJavaFiles = javaFiles.size();
            System.out.println("BeanConvert scan: found " + stats.totalJavaFiles + " java files under " + sourceRoot);

            for (Path javaFile : javaFiles) {
                parseFile(parser, javaFile, lines, stats);
            }
        }

        Files.createDirectories(outputFile.getParent());
        Files.write(outputFile, lines, StandardCharsets.UTF_8);
        System.out.println("BeanConvert scan summary: parsed=" + stats.parsedFiles + ", parseFailed=" + stats.parseFailedFiles + ", matchedCalls=" + stats.matchedCalls);
        if (!stats.failedFiles.isEmpty()) {
            System.out.println("BeanConvert scan failures:");
            for (String failed : stats.failedFiles) {
                System.out.println("  - " + failed);
            }
        }
        if (!stats.samplePairs.isEmpty()) {
            System.out.println("BeanConvert matched sample pairs:");
            for (String pair : stats.samplePairs) {
                System.out.println("  - " + pair);
            }
        }
        System.out.println("BeanConvert metadata generated: " + lines.size() + " pairs from root: " + sourceRoot);
    }

    private static Path resolveModuleRoot(Path start) {
        Path current = start;
        while (current != null) {
            boolean hasPom = Files.exists(current.resolve("pom.xml"));
            boolean hasSrcMainJava = Files.isDirectory(current.resolve("src").resolve("main").resolve("java"));
            if (hasPom && hasSrcMainJava) {
                return current;
            }
            current = current.getParent();
        }
        return start;
    }

    private static void parseFile(JavaParser parser, Path javaFile, Set<String> lines, ScanStats stats) throws IOException {
        String rawText = Files.readString(javaFile, StandardCharsets.UTF_8);
        ParseResult<CompilationUnit> result = parser.parse(rawText);
        if (result.getResult().isEmpty()) {
            stats.parseFailedFiles++;
            String problems = result.getProblems().stream().map(Object::toString).collect(Collectors.joining(" | "));
            stats.failedFiles.add(javaFile + " -> " + problems);
            return;
        }
        stats.parsedFiles++;
        int before = stats.matchedCalls;
        CompilationUnit cu = result.getResult().get();

        Map<String, String> imports = cu.getImports().stream()
                .filter(i -> !i.isAsterisk())
                .collect(Collectors.toMap(
                        i -> i.getName().getIdentifier(),
                        ImportDeclaration::getNameAsString,
                        (a, b) -> a
                ));
        List<String> wildcardImports = cu.getImports().stream()
                .filter(ImportDeclaration::isAsterisk)
                .map(i -> i.getNameAsString())
                .toList();
        String pkg = cu.getPackageDeclaration().map(p -> p.getNameAsString()).orElse("");

        cu.findAll(MethodDeclaration.class).forEach(md -> {
            Map<String, String> localTypes = new HashMap<>();
            md.getParameters().forEach(p -> localTypes.put(p.getNameAsString(), resolveType(p.getType().asString(), pkg, imports, wildcardImports)));
            md.getBody().ifPresent(body -> {
                body.findAll(VariableDeclarator.class).forEach(v -> localTypes.put(v.getNameAsString(), resolveType(v.getType().asString(), pkg, imports, wildcardImports)));
                body.findAll(MethodCallExpr.class).forEach(call -> parseBeanConvertCall(call, localTypes, pkg, imports, wildcardImports).ifPresent(pair -> {
                    lines.add(pair);
                    stats.matchedCalls++;
                    if (stats.samplePairs.size() < 20) {
                        stats.samplePairs.add(pair + " @ " + javaFile.getFileName());
                    }
                }));
            });
        });
        if (rawText.contains("BeanConvert.") && stats.matchedCalls == before) {
            stats.failedFiles.add(javaFile + " -> 包含 BeanConvert 调用但未匹配到，请检查调用形态");
        }
    }

    private static Optional<String> parseBeanConvertCall(MethodCallExpr call,
                                                         Map<String, String> localTypes,
                                                         String pkg,
                                                         Map<String, String> imports,
                                                         List<String> wildcardImports) {
        String scopeText = call.getScope().map(Expression::toString).orElse("");
        if (!scopeText.endsWith("BeanConvert")) {
            return Optional.empty();
        }
        String method = call.getNameAsString();
        NodeList<Expression> args = call.getArguments();

        if ("to".equals(method)) {
            return parseToCall(args, localTypes, pkg, imports, wildcardImports);
        }
        if ("copy".equals(method)) {
            return parseCopyCall(args, localTypes, pkg, imports, wildcardImports);
        }
        if ("toList".equals(method)) {
            return parseToListCall(args, localTypes, pkg, imports, wildcardImports);
        }
        return Optional.empty();
    }

    private static Optional<String> parseToCall(NodeList<Expression> args,
                                                Map<String, String> localTypes,
                                                String pkg,
                                                Map<String, String> imports,
                                                List<String> wildcardImports) {
        if (args.size() >= 3 && args.get(0).isClassExpr() && args.get(1).isClassExpr()) {
            String source = resolveClassExpr(args.get(0).asClassExpr(), pkg, imports, wildcardImports);
            String target = resolveClassExpr(args.get(1).asClassExpr(), pkg, imports, wildcardImports);
            String ignored = args.size() >= 4 ? parseIgnored(args.get(3)) : "";
            return Optional.of(source + "|" + target + "|" + ignored);
        }
        if (args.size() >= 2 && !args.get(0).isClassExpr() && args.get(1).isClassExpr()) {
            String source = inferExprType(args.get(0), localTypes, pkg, imports, wildcardImports);
            String target = resolveClassExpr(args.get(1).asClassExpr(), pkg, imports, wildcardImports);
            String ignored = args.size() >= 3 ? parseIgnored(args.get(2)) : "";
            if (source != null) {
                return Optional.of(source + "|" + target + "|" + ignored);
            }
        }
        return Optional.empty();
    }

    private static Optional<String> parseCopyCall(NodeList<Expression> args,
                                                  Map<String, String> localTypes,
                                                  String pkg,
                                                  Map<String, String> imports,
                                                  List<String> wildcardImports) {
        if (args.size() >= 4 && args.get(0).isClassExpr() && args.get(1).isClassExpr()) {
            String source = resolveClassExpr(args.get(0).asClassExpr(), pkg, imports, wildcardImports);
            String target = resolveClassExpr(args.get(1).asClassExpr(), pkg, imports, wildcardImports);
            String ignored = args.size() >= 5 ? parseIgnored(args.get(4)) : "";
            return Optional.of(source + "|" + target + "|" + ignored);
        }
        if (args.size() >= 2 && !args.get(0).isClassExpr() && !args.get(1).isClassExpr()) {
            String source = inferExprType(args.get(0), localTypes, pkg, imports, wildcardImports);
            String target = inferExprType(args.get(1), localTypes, pkg, imports, wildcardImports);
            String ignored = args.size() >= 3 ? parseIgnored(args.get(2)) : "";
            if (source != null && target != null) {
                return Optional.of(source + "|" + target + "|" + ignored);
            }
        }
        return Optional.empty();
    }

    private static Optional<String> parseToListCall(NodeList<Expression> args,
                                                    Map<String, String> localTypes,
                                                    String pkg,
                                                    Map<String, String> imports,
                                                    List<String> wildcardImports) {
        if (args.size() >= 2 && args.get(1).isClassExpr()) {
            String source = inferCollectionElementType(args.get(0), localTypes);
            String target = resolveClassExpr(args.get(1).asClassExpr(), pkg, imports, wildcardImports);
            if (source != null) {
                return Optional.of(source + "|" + target + "|");
            }
        }
        return Optional.empty();
    }

    private static String parseIgnored(Expression expr) {
        if (!(expr instanceof MethodCallExpr mc)) {
            return "";
        }
        if (!"Set.of".equals(mc.getScope().map(Expression::toString).orElse("") + "." + mc.getNameAsString())) {
            return "";
        }
        return mc.getArguments().stream()
                .filter(Expression::isStringLiteralExpr)
                .map(e -> e.asStringLiteralExpr().asString())
                .collect(Collectors.joining(","));
    }

    private static String inferCollectionElementType(Expression expr, Map<String, String> localTypes) {
        String raw = inferExprType(expr, localTypes, "", Map.of(), List.of());
        if (raw == null) {
            return null;
        }
        int lt = raw.indexOf('<');
        int gt = raw.lastIndexOf('>');
        if (lt > 0 && gt > lt) {
            return raw.substring(lt + 1, gt).trim();
        }
        return null;
    }

    private static String inferExprType(Expression expr,
                                        Map<String, String> localTypes,
                                        String pkg,
                                        Map<String, String> imports,
                                        List<String> wildcardImports) {
        if (expr.isNameExpr()) {
            return localTypes.get(expr.asNameExpr().getNameAsString());
        }
        if (expr.isMethodCallExpr()) {
            return null;
        }
        if (expr.isObjectCreationExpr()) {
            return resolveType(expr.asObjectCreationExpr().getType().asString(), pkg, imports, wildcardImports);
        }
        return null;
    }

    private static String resolveClassExpr(ClassExpr expr, String pkg, Map<String, String> imports, List<String> wildcardImports) {
        return resolveType(expr.getType().asString(), pkg, imports, wildcardImports);
    }

    private static String resolveType(String type, String pkg, Map<String, String> imports, List<String> wildcardImports) {
        if (type.contains("<")) {
            String raw = type.substring(0, type.indexOf('<')).trim();
            String body = type.substring(type.indexOf('<') + 1, type.lastIndexOf('>')).trim();
            return resolveType(raw, pkg, imports, wildcardImports) + "<" + resolveType(body, pkg, imports, wildcardImports) + ">";
        }
        if (type.contains(".")) {
            return type;
        }
        if (imports.containsKey(type)) {
            return imports.get(type);
        }
        if (Set.of("String", "Integer", "Long", "Double", "Float", "Boolean", "Short", "Byte", "Character").contains(type)) {
            return "java.lang." + type;
        }
        if (!wildcardImports.isEmpty()) {
            for (String wildcardImport : wildcardImports) {
                if (wildcardImport.startsWith("java.")) {
                    continue;
                }
                return wildcardImport + "." + type;
            }
        }
        return pkg.isEmpty() ? type : pkg + "." + type;
    }

    private static class ScanStats {
        int totalJavaFiles;
        int parsedFiles;
        int parseFailedFiles;
        int matchedCalls;
        List<String> failedFiles = new ArrayList<>();
        List<String> samplePairs = new ArrayList<>();
    }
}
