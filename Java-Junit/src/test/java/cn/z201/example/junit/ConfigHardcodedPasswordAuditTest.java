package cn.z201.example.junit;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 配置硬编码密码审计测试 — 防止安全回归
 *
 * 扫描项目根目录下所有 application-dev.yml / application-test.yml
 * 检测 password 行是否存在硬编码明文值（Spring Boot 12-Factor 要求用 ${ENV:default} 占位符）
 * 检测 JDBC URL 是否硬编码 host（要求外部化 ${MYSQL_HOST:default}）
 *
 * 运行方式：mvn -pl Java-Junit test -Dtest=ConfigHardcodedPasswordAuditTest
 * CI 中作为轻量 smoke test 自动执行
 */
class ConfigHardcodedPasswordAuditTest {

    /** 不应出现在 password 后面的硬编码值（大小写不敏感） */
    private static final Set<String> FORBIDDEN_PASSWORDS = new HashSet<String>(Arrays.asList(
            "123456", "12345678", "root", "admin", "password", "qwerty",
            "letmein", "welcome", "monkey", "dragon"
    ));

    /** 允许的 password 值模式前缀 */
    private static final List<String> ALLOWED_PREFIXES = Arrays.asList(
            "${",           // ${MYSQL_ROOT_PASSWORD:root}
            "ENC(",         // Jasypt 加密值
            "#"             // 注释
    );

    /** SQL 关键字 — 启发式判断 password 时排除 */
    private static final Set<String> SQL_KEYWORDS = new HashSet<String>(Arrays.asList(
            "select", "insert", "update", "delete", "from", "where",
            "spring", "java", "com", "org", "class", "driver"
    ));

    // ── 测试方法 ──

    @Test
    void allDevYml_shouldUseEnvPlaceholderForPassword() throws Exception {
        List<String> violations = scanForHardcodedPasswords();
        assertTrue(violations.isEmpty(),
                "以下 yml 存在硬编码密码（违反 Spring Boot 12-Factor）:\n"
                        + String.join("\n", violations)
                        + "\n\n正确格式: password: ${ENV_VAR:default}");
    }

    @Test
    void allDevYml_shouldUseEnvPlaceholderForJdbcHost() throws Exception {
        List<String> violations = scanForHardcodedJdbcHost();
        assertTrue(violations.isEmpty(),
                "以下 yml 存在硬编码 JDBC host（违反可移植性原则）:\n"
                        + String.join("\n", violations)
                        + "\n\n正确格式: jdbc:mysql://${MYSQL_HOST:default}:${MYSQL_PORT:3306}/db");
    }

    // ── 扫描逻辑 ──

    private List<String> scanForHardcodedPasswords() throws Exception {
        List<String> violations = new ArrayList<String>();
        Path root = projectRoot();
        Stream<Path> walk = Files.walk(root);
        try {
            walk.filter(Files::isRegularFile)
                    .filter(p -> isConfigYml(p))
                    .filter(p -> !p.toString().contains("/target/"))
                    .forEach(p -> checkPasswordInFile(p, violations));
        } finally {
            walk.close();
        }
        return violations;
    }

    private List<String> scanForHardcodedJdbcHost() throws Exception {
        List<String> violations = new ArrayList<String>();
        Path root = projectRoot();
        Stream<Path> walk = Files.walk(root);
        try {
            walk.filter(Files::isRegularFile)
                    .filter(p -> isConfigYml(p))
                    .filter(p -> !p.toString().contains("/target/"))
                    .forEach(p -> checkJdbcUrlInFile(p, violations));
        } finally {
            walk.close();
        }
        return violations;
    }

    private boolean isConfigYml(Path p) {
        String s = p.toString().toLowerCase();
        return s.endsWith("application-dev.yml")
                || s.endsWith("application-test.yml");
    }

    private void checkPasswordInFile(Path file, List<String> violations) {
        try {
            List<String> lines = Files.readAllLines(file);
            for (String line : lines) {
                String trimmed = line.trim();
                if (!trimmed.startsWith("password:")) continue;

                String value = trimmed.substring("password:".length()).trim();
                if (value.isEmpty() || value.startsWith("#")) continue;

                // Spring Boot 占位符 / Jasypt / 注释 — 允许
                boolean allowed = false;
                for (String prefix : ALLOWED_PREFIXES) {
                    if (value.startsWith(prefix)) { allowed = true; break; }
                }
                if ("''".equals(value) || "\"\"".equals(value)) allowed = true;
                if (allowed) continue;

                // 硬编码明文 — 禁止
                String lower = value.toLowerCase();
                if (FORBIDDEN_PASSWORDS.contains(lower) || looksLikePlainPassword(value)) {
                    violations.add(file + "  →  " + trimmed);
                }
            }
        } catch (IOException e) {
            violations.add(file + "  (读文件失败: " + e.getMessage() + ")");
        }
    }

    private void checkJdbcUrlInFile(Path file, List<String> violations) {
        try {
            List<String> lines = Files.readAllLines(file);
            for (String line : lines) {
                String trimmed = line.trim();
                if (!trimmed.contains("jdbc:mysql://") && !trimmed.contains("jdbc:postgresql://")) continue;
                if (trimmed.contains("${")) continue; // 已外部化 — 允许
                violations.add(file + "  →  " + trimmed);
            }
        } catch (IOException e) {
            violations.add(file + "  (读文件失败: " + e.getMessage() + ")");
        }
    }

    /** 启发式判断一个值是否像硬编码明文密码 */
    private boolean looksLikePlainPassword(String value) {
        if (value.length() < 4 || value.length() > 64) return false;
        if (value.contains("${") || value.contains("ENC(")) return false;
        if (value.contains(" ") || value.contains("&")) return false;
        String lower = value.toLowerCase();
        return !SQL_KEYWORDS.contains(lower);
    }

    /**
     * 项目根目录 = Maven 运行目录（user.dir）
     * mvn -pl Java-Junit test 时 user.dir 就是项目根 /Users/zengqingfeng/opt/code-java-example
     */
    private Path projectRoot() {
        return Paths.get(System.getProperty("user.dir"));
    }
}
