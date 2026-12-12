package vip.eladmin.gen.utils;

import vip.eladmin.gen.model.entity.GenConfig;
import vip.eladmin.common.exception.BadRequestException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import vip.eladmin.common.utils.StringUtils;

/**
 * 代码生成器路径与标识符安全校验工具类（防止路径穿越与符号链接越界）
 */
public final class GeneratorPaths {

    public static final String FRONTEND_API_PATH = "src/api";
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final Pattern PACKAGE = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)*");
    private static final Pattern MODULE = Pattern.compile("[A-Za-z0-9_-]+(\\.[A-Za-z0-9_-]+)*");
    private static final Pattern VIEW_SEGMENT = Pattern.compile("[\\p{L}\\p{N}_-]+([. ][\\p{L}\\p{N}_-]+)*");

    private GeneratorPaths() {
    }

    /**
     * 校验表名是否符合合法标识符规范
     */
    public static void validateTableName(String tableName) {
        validateIdentifier(tableName, "表名只能使用字母、数字和下划线，且不能以数字开头");
    }

    static void validateIdentifier(String value, String message) {
        if (value == null || !IDENTIFIER.matcher(value).matches()) {
            throw new BadRequestException(message);
        }
    }

    /**
     * 校验代码生成配置中的表名、模块名与 Java 包路径
     */
    public static void validateConfig(GenConfig config) {
        validateTableName(config.getTableName());
        validateModuleName(config.getModuleName());
        if (config.getPack() == null || !PACKAGE.matcher(config.getPack()).matches()) {
            throw new BadRequestException("Java 包路径不合法");
        }
    }

    private static void validateModuleName(String moduleName) {
        if (moduleName == null) {
            throw new BadRequestException("模块名称不合法");
        }
        String normalized = moduleName.trim().replace('\\', '/');
        if (normalized.isEmpty() || normalized.startsWith("/") || normalized.endsWith("/")) {
            throw new BadRequestException("模块名称不合法");
        }
        for (String segment : normalized.split("/", -1)) {
            if (segment.isEmpty() || ".".equals(segment) || "..".equals(segment) || !MODULE.matcher(segment).matches()) {
                throw new BadRequestException("模块名称不合法");
            }
        }
    }

    /**
     * 旧配置中的绝对路径只用于提取视图目录，输出位置始终由服务端选择。
     */
    public static String frontendViewPath(String value) {
        if (value == null) {
            throw new BadRequestException("请输入 src/views 下的目录");
        }
        String path = value.trim().replace('\\', '/');
        for (String segment : path.split("/", -1)) {
            if (".".equals(segment) || "..".equals(segment)) {
                throw new BadRequestException("前端路径不能包含当前目录或上级目录");
            }
        }
        if (path.startsWith("/") || path.matches("^[A-Za-z]:/.*")) {
            int views = path.indexOf("/src/views/");
            if (views < 0) {
                throw new BadRequestException("请输入 src/views 下的目录");
            }
            path = path.substring(views + "/src/views/".length());
        } else if ("eladmin-web/src/views".equals(path) || "src/views".equals(path) || "views".equals(path)) {
            throw new BadRequestException("请输入 src/views 下的目录");
        } else if (path.startsWith("eladmin-web/src/views/")) {
            path = path.substring("eladmin-web/src/views/".length());
        } else if (path.startsWith("src/views/")) {
            path = path.substring("src/views/".length());
        } else if (path.startsWith("views/")) {
            path = path.substring("views/".length());
        }
        path = path.replaceFirst("/+$", "");
        for (String segment : path.split("/", -1)) {
            if (!VIEW_SEGMENT.matcher(segment).matches()) {
                throw new BadRequestException("请输入 src/views 下的有效目录");
            }
        }
        return path;
    }

    static Path backendRoot(String configuredRoot) throws IOException {
        if (StringUtils.isNotBlank(configuredRoot)) {
            return projectRoot(Paths.get(configuredRoot));
        }
        Path workingDirectory = Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
        for (Path candidate = workingDirectory; candidate != null; candidate = candidate.getParent()) {
            if (isBackendProject(candidate)) {
                return projectRoot(candidate);
            }
            Path nested = candidate.resolve("eladmin");
            if (isBackendProject(nested)) {
                return projectRoot(nested);
            }
        }
        throw new BadRequestException("未找到后端项目，请配置 generator.backend-root");
    }

    private static boolean isBackendProject(Path path) {
        return Files.isRegularFile(path.resolve("pom.xml"))
                && (Files.isDirectory(path.resolve("eladmin-server")) || Files.isDirectory(path.resolve("eladmin-system")));
    }

    /**
     * 扫描后端项目根目录下包含源码目录的 Maven 模块（支持一层聚合目录，如 eladmin-modules/eladmin-gen）
     */
    public static List<String> listBackendModules(String configuredRoot) {
        Path backend;
        try {
            backend = backendRoot(configuredRoot);
        } catch (IOException | BadRequestException e) {
            return Collections.emptyList();
        }
        List<String> modules = new ArrayList<>();
        try (Stream<Path> children = Files.list(backend)) {
            children.filter(GeneratorPaths::isScannableDirectory).forEach(dir -> {
                String name = dir.getFileName().toString();
                if (isJavaModule(dir)) {
                    modules.add(name);
                } else if (Files.isRegularFile(dir.resolve("pom.xml"), LinkOption.NOFOLLOW_LINKS)) {
                    collectNestedModules(dir, name, modules);
                }
            });
        } catch (IOException e) {
            return Collections.emptyList();
        }
        modules.sort(Comparator.comparing((String m) -> !"eladmin-system".equals(m)).thenComparing(Comparator.naturalOrder()));
        return modules;
    }

    private static void collectNestedModules(Path parent, String parentName, List<String> modules) {
        try (Stream<Path> nested = Files.list(parent)) {
            nested.filter(GeneratorPaths::isScannableDirectory).forEach(sub -> {
                if (isJavaModule(sub)) {
                    modules.add(parentName + "/" + sub.getFileName().toString());
                }
            });
        } catch (IOException ignored) {
            // 忽略单个聚合目录扫描失败
        }
    }

    private static boolean isScannableDirectory(Path path) {
        String name = path.getFileName().toString();
        return !name.startsWith(".")
                && !"target".equals(name)
                && !Files.isSymbolicLink(path)
                && Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS);
    }

    private static boolean isJavaModule(Path dir) {
        return Files.isRegularFile(dir.resolve("pom.xml"), LinkOption.NOFOLLOW_LINKS)
                && Files.isDirectory(dir.resolve("src/main"), LinkOption.NOFOLLOW_LINKS);
    }

    static Path frontendRoot(Path backendRoot, String configuredRoot) throws IOException {
        Path root = StringUtils.isNotBlank(configuredRoot)
                ? Paths.get(configuredRoot) : backendRoot.resolveSibling("eladmin-web");
        if (!Files.isDirectory(root.resolve("src/views")) || !Files.isDirectory(root.resolve(FRONTEND_API_PATH))) {
            throw new BadRequestException("未找到前端项目，请配置 generator.frontend-root");
        }
        return projectRoot(root);
    }

    private static Path projectRoot(Path path) throws IOException {
        Path root = path.toRealPath();
        if (!Files.isDirectory(root)) {
            throw new BadRequestException("生成根目录不合法");
        }
        return root;
    }

    static Path resolveOutput(Path root, Path relative) {
        Path output = root.resolve(relative).normalize();
        if (relative.isAbsolute() || !output.startsWith(root) || output.equals(root)) {
            throw new BadRequestException("生成路径超出配置的根目录");
        }
        if (Files.exists(root, LinkOption.NOFOLLOW_LINKS) && !Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) {
            throw new BadRequestException("生成根目录不是实际目录");
        }
        Path current = root;
        for (Path segment : root.relativize(output)) {
            current = current.resolve(segment);
            if (Files.isSymbolicLink(current)
                    || (Files.exists(current, LinkOption.NOFOLLOW_LINKS)
                    && !(current.equals(output) ? Files.isRegularFile(current) : Files.isDirectory(current)))) {
                throw new BadRequestException("生成路径包含符号链接或无效的文件类型");
            }
        }
        return output;
    }
}
