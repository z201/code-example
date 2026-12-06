package cn.z201.example.junit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AspectJ @Aspect 切面切入点静态审计
 *
 * 检测目标：项目中所有 @Aspect 类的 pointcut 表达式（execution / within / target / @annotation）
 *           中引用的包路径或全限定类名（FQCN）必须在项目中真实存在。
 *
 * 为什么需要这个测试？
 *   AspectJ 的 execution() / @annotation() 等 pointcut 是字符串字面量（DSL），
 *   Java 编译器不会校验字符串中的包路径/类名是否真实存在。开发者打错包名前缀时，
 *   切面会"静默不生效"（Spring 只 log.debug "matched 0 join points"，零异常零警告）。
 *
 *   单元测试 new Bean() 也不会触发 @Aspect weaving，这类 Bug 可能潜伏数年才被发现。
 *
 * 运行时间：约 0.05 秒（纯文件系统扫描）
 * 依赖：零 Spring 依赖，仅 JDK NIO + JUnit 5
 * JDK：8 兼容（不用 Files.readString / List.of / var 等 JDK 9+ 特性）
 *
 * 防回归：Maven test 阶段自动执行，任何 AspectJ pointcut 中包路径拼写错误立即 FAIL
 *
 * @author z201.coding@gmail.com
 * @date 2026-12-07
 */
@DisplayName("AspectJ 切入点静态审计")
class AspectJPointcutAuditTest {

    // ── 正则表达式 ──

    /**
     * 捕获 execution() 中的包路径段
     * execution (* cn.z201.example.spring.aop.log..*.*(..))
     *                     └── group 1 ──┘
     */
    private static final Pattern EXECUTION_PATTERN = Pattern.compile(
            "execution\\s*\\(\\s*\\*\\s+([a-zA-Z_][\\w.]*(?:\\.\\.)?[a-zA-Z_]*)"
    );

    /**
     * 捕获 @annotation() / @target() / @within() 中的 FQCN
     * @annotation(cn.z201.example.spring.aop.AnnotationAop)
     *             └────────── group 1 ──────────┘
     */
    private static final Pattern ANNOTATION_PATTERN = Pattern.compile(
            "@(?:annotation|target|within)\\(([a-zA-Z_][\\w.]*(?:\\.\\.)?[a-zA-Z_]*)\\)"
    );

    /** 捕获 within() 中的 FQCN（注解式 within 已被 ANNOTATION_PATTERN 覆盖，这里匹配函数式 within()） */
    private static final Pattern WITHIN_PATTERN = Pattern.compile(
            "\\bwithin\\(([a-zA-Z_][\\w.]*(?:\\.\\.)?[a-zA-Z_]*)\\)"
    );

    // ── 项目根目录解析 ──

    /**
     * 项目根目录 — 这个 Test 位于 <root>/Java-Junit/src/test/java/
     * 向上回溯 4 层即可到达项目根
     */
    private static final Path PROJECT_ROOT = Paths.get("").toAbsolutePath().normalize()
            .resolve("Java-Junit").resolve("src").resolve("test").resolve("java")
            .getParent().getParent().getParent().getParent();

    // ── 审计方法 ──

    @Test
    @DisplayName("所有 @Aspect 切面类的 execution() 包路径必须真实存在")
    void allAspectExecutionPackage_shouldExist() throws IOException {
        List<String[]> mismatches = auditAllAspectsForPattern(EXECUTION_PATTERN, "execution");
        assertTrue(mismatches.isEmpty(),
                buildMismatchMessage(mismatches, "execution() 包路径不存在"));
    }

    @Test
    @DisplayName("所有 @Aspect 切面类的 @annotation/@target/@within FQCN 必须真实存在")
    void allAspectAnnotationTargetWithin_shouldExist() throws IOException {
        List<String[]> mismatches = new ArrayList<>();
        mismatches.addAll(auditAllAspectsForPattern(ANNOTATION_PATTERN, "@annotation/@target/@within"));
        mismatches.addAll(auditAllAspectsForPattern(WITHIN_PATTERN, "within()"));
        assertTrue(mismatches.isEmpty(),
                buildMismatchMessage(mismatches, "FQCN 不存在"));
    }

    @Test
    @DisplayName("@Aspect 切面 execution() 不应使用过宽通配 cn.z201..*")
    void aspectExecutionPattern_shouldNotBeOverlyBroad() throws IOException {
        List<Path> aspectFiles = findAllAspectFiles();
        List<String> violations = new ArrayList<>();

        for (Path aspectFile : aspectFiles) {
            String content = readFile(aspectFile);
            // 检查是否存在 execution(...) 内包含 cn.z201..* 过宽通配
            // 过宽 = 用了 cn.z201..* 且没有 cn.z201.example.spring.<module> 前缀
            if (content.matches("(?s).*execution\\s*\\([^)]*cn\\.z201\\.\\.\\*.*")) {
                violations.add(aspectFile.getFileName().toString()
                        + ": 发现过宽通配 cn.z201..* — 应收紧到模块根包 cn.z201.example.spring.<module>..*");
            }
        }

        assertTrue(violations.isEmpty(),
                "过宽 execution 通配（防御性收紧失败）:\n  " + String.join("\n  ", violations));
    }

    // ── 核心审计逻辑 ──

    /**
     * 扫描所有 @Aspect 文件，用给定正则提取候选包路径/FQCN，验证其在项目中存在
     *
     * @return 不匹配列表，每项 = [Aspect文件相对路径, 提取到的字符串]
     */
    private List<String[]> auditAllAspectsForPattern(Pattern pattern, String patternLabel) throws IOException {
        List<Path> aspectFiles = findAllAspectFiles();
        List<String[]> mismatches = new ArrayList<>();

        for (Path aspectFile : aspectFiles) {
            String content = readFile(aspectFile);
            Matcher matcher = pattern.matcher(content);

            while (matcher.find()) {
                String token = matcher.group(1);
                String checkable = stripWildcardSuffix(token);
                if (!pathExistsInProject(checkable)) {
                    mismatches.add(new String[]{
                            aspectFile.relativize(PROJECT_ROOT).toString(),
                            patternLabel + ": " + token + " → 不存在"
                    });
                }
            }
        }

        return mismatches;
    }

    /**
     * 剥离 AspectJ 通配符后缀：
     *   cn.z201.example.spring.aop.log..* → cn.z201.example.spring.aop.log
     *   cn.z201.example.spring.aop.AnnotationAop → cn.z201.example.spring.aop.AnnotationAop（不动）
     */
    private static String stripWildcardSuffix(String token) {
        String stripped = token;
        if (stripped.endsWith(".*")) {
            stripped = stripped.substring(0, stripped.length() - 2);
        }
        if (stripped.endsWith("..")) {
            stripped = stripped.substring(0, stripped.length() - 2);
        }
        return stripped;
    }

    /**
     * 判断给定的包路径或 FQCN 在项目中是否真实存在
     */
    private static boolean pathExistsInProject(String dottedName) {
        if (dottedName == null || dottedName.isEmpty()) {
            return false;
        }

        String fsRelative = dottedName.replace('.', '/');

        // 候选 1 & 2：在某个模块的 src/main/java 下找到
        return existsInAnyModule(fsRelative);
    }

    /**
     * 跨模块搜索：遍历所有子模块的 src/main/java
     */
    private static boolean existsInAnyModule(String fsRelative) {
        if (!Files.isDirectory(PROJECT_ROOT)) {
            return false;
        }
        try (Stream<Path> stream = Files.list(PROJECT_ROOT)) {
            List<Path> moduleDirs = stream
                    .filter(Files::isDirectory)
                    .collect(Collectors.toList());

            for (Path module : moduleDirs) {
                // 跳过 .git / .workspace / infra 等非模块目录
                String name = module.getFileName().toString();
                if (name.startsWith(".") || name.equals("infra") || name.equals("docs")) {
                    continue;
                }
                Path moduleRootJava = module.resolve("src/main/java");
                if (!Files.isDirectory(moduleRootJava)) {
                    continue;
                }
                // 作为包目录存在
                if (Files.isDirectory(moduleRootJava.resolve(fsRelative))) {
                    return true;
                }
                // 作为 .java 文件存在
                if (Files.isRegularFile(moduleRootJava.resolve(fsRelative + ".java"))) {
                    return true;
                }
            }
        }
        catch (IOException e) {
            return false;
        }
        return false;
    }

    // ── 文件查找 ──

    /**
     * 在项目全量 src/main/java 下查找所有包含 @Aspect 注解的 Java 文件
     */
    private static List<Path> findAllAspectFiles() throws IOException {
        if (!Files.isDirectory(PROJECT_ROOT)) {
            return Collections.emptyList();
        }

        try (Stream<Path> stream = Files.walk(PROJECT_ROOT)) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> p.toString().contains("src/main/java"))
                    .filter(p -> !p.toString().contains("target"))
                    .filter(p -> {
                        try {
                            return readFile(p).contains("@Aspect");
                        }
                        catch (IOException e) {
                            return false;
                        }
                    })
                    .collect(Collectors.toList());
        }
    }

    /** JDK 8 兼容的 Files.readString 替代 */
    private static String readFile(Path path) throws IOException {
        byte[] bytes = Files.readAllBytes(path);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    // ── 消息格式化 ──

    private static String buildMismatchMessage(List<String[]> mismatches, String reason) {
        StringBuilder sb = new StringBuilder();
        sb.append("AspectJ 切入点审计失败 — ").append(reason).append(":\n");
        for (String[] m : mismatches) {
            sb.append("  ❌ ").append(m[0]).append(" → ").append(m[1]).append('\n');
        }
        sb.append("修复：检查 pointcut 中的包路径/类名拼写，确保与项目实际结构一致。");
        return sb.toString();
    }
}
