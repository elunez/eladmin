/*
 *  Copyright 2019-2025 Zheng Jie
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package vip.eladmin.gen.utils;

import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.template.*;
import cn.hutool.http.HtmlUtil;
import vip.eladmin.gen.model.dto.PreviewFileDto;
import vip.eladmin.gen.model.entity.GenConfig;
import vip.eladmin.gen.model.entity.ColumnInfo;
import vip.eladmin.common.exception.BadRequestException;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.*;
import vip.eladmin.common.utils.StringUtils;

/**
 * 代码生成
 *
 * @author Zheng Jie
 * @date 2019-01-02
 */
public class GenUtil {

    private static final String TIMESTAMP = "Timestamp";

    private static final String BIGDECIMAL = "BigDecimal";

    public static final String PK = "PRI";

    public static final String EXTRA = "auto_increment";

    /**
     * 获取后端代码模板名称
     *
     * @return List
     */
    private static List<String> getAdminTemplateNames() {
        List<String> templateNames = new ArrayList<>();
        templateNames.add("Entity");
        templateNames.add("Dto");
        templateNames.add("Mapper");
        templateNames.add("Controller");
        templateNames.add("QueryCriteria");
        templateNames.add("Service");
        templateNames.add("ServiceImpl");
        templateNames.add("Repository");
        return templateNames;
    }

    /**
     * 获取前端代码模板名称
     *
     * @return List
     */
    private static List<String> getFrontTemplateNames() {
        List<String> templateNames = new ArrayList<>();
        templateNames.add("index");
        templateNames.add("api");
        return templateNames;
    }

    private static final TemplateEngine TEMPLATE_ENGINE = TemplateUtil.createEngine(
            new TemplateConfig("template", TemplateConfig.ResourceMode.CLASSPATH));

    private static final String MENU_SQL_TEMPLATE = "sql/menu.sql.ftl";

    /**
     * 预览前后端代码与菜单 SQL 生成内容
     */
    public static List<PreviewFileDto> preview(List<ColumnInfo> columns, GenConfig genConfig) {
        Map<String, Object> genMap = getGenMap(columns, genConfig);
        String className = genMap.get("className").toString();
        String apiName = genMap.get("changeClassName").toString();
        String views = genMap.get("viewPath").toString();
        List<PreviewFileDto> genList = new ArrayList<>();
        // 后端模板
        for (String templateName : getAdminTemplateNames()) {
            Template template = TEMPLATE_ENGINE.getTemplate("admin/" + templateName + ".ftl");
            Path relative = getAdminFilePath(templateName, genConfig, className);
            String path = "eladmin/" + relative.toString().replace('\\', '/');
            genList.add(new PreviewFileDto(templateName, path, "java", template.render(genMap)));
        }
        // 前端模板
        for (String templateName : getFrontTemplateNames()) {
            Template template = TEMPLATE_ENGINE.getTemplate("front/" + templateName + ".ftl");
            boolean isApi = "api".equals(templateName);
            String path = isApi
                    ? "eladmin-web/" + GeneratorPaths.FRONTEND_API_PATH + "/" + apiName + ".js"
                    : "eladmin-web/src/views/" + views + "/index.vue";
            String language = isApi ? "javascript" : "vue";
            genList.add(new PreviewFileDto(templateName, path, language, template.render(genMap)));
        }
        // 菜单权限 SQL 模板（仅用于预览与打包下载）
        Template menuTemplate = TEMPLATE_ENGINE.getTemplate(MENU_SQL_TEMPLATE);
        genList.add(new PreviewFileDto("menu.sql", "sql/" + apiName + "_menu.sql", "sql", menuTemplate.render(genMap)));
        return genList;
    }

    public static void download(List<ColumnInfo> columns, GenConfig genConfig, Path output) throws IOException {
        download(columns, genConfig, output, null);
    }

    public static void download(List<ColumnInfo> columns, GenConfig genConfig, Path output,
                                Map<String, Boolean> archivePaths) throws IOException {
        Path archiveRoot = output.toRealPath();
        writeFiles(columns, genConfig, archiveRoot.resolve("eladmin"), archiveRoot.resolve("eladmin-web"),
                false, archivePaths, true);
    }

    public static void generatorCode(List<ColumnInfo> columns, GenConfig genConfig,
                                     String backendDirectory, String frontendDirectory) throws IOException {
        GeneratorPaths.validateConfig(genConfig);
        Path backend = GeneratorPaths.backendRoot(backendDirectory);
        Path frontend = GeneratorPaths.frontendRoot(backend, frontendDirectory);
        String modulePathStr = genConfig.getModuleName().trim().replace('\\', '/');
        if (!Files.isDirectory(backend.resolve(modulePathStr), LinkOption.NOFOLLOW_LINKS)) {
            throw new BadRequestException("后端模块不存在或不是实际目录");
        }
        writeFiles(columns, genConfig, backend, frontend, Boolean.TRUE.equals(genConfig.getCover()), null, false);
    }

    private static void writeFiles(List<ColumnInfo> columns, GenConfig genConfig, Path backend, Path frontend,
                                   boolean cover, Map<String, Boolean> archivePaths, boolean includeMenuSql) throws IOException {
        Map<String, Object> genMap = getGenMap(columns, genConfig);
        String className = genMap.get("className").toString();
        String apiName = genMap.get("changeClassName").toString();
        String views = genMap.get("viewPath").toString();
        Map<Path, String> targets = new LinkedHashMap<>();
        for (String templateName : getAdminTemplateNames()) {
            Path relative = getAdminFilePath(templateName, genConfig, className);
            targets.put(GeneratorPaths.resolveOutput(backend, relative), "admin/" + templateName + ".ftl");
        }
        for (String templateName : getFrontTemplateNames()) {
            Path relative = "api".equals(templateName)
                    ? Paths.get(GeneratorPaths.FRONTEND_API_PATH, apiName + ".js")
                    : Paths.get("src", "views", views, "index.vue");
            targets.put(GeneratorPaths.resolveOutput(frontend, relative), "front/" + templateName + ".ftl");
        }
        if (includeMenuSql) {
            Path archiveRoot = backend.getParent();
            targets.put(GeneratorPaths.resolveOutput(archiveRoot, Paths.get("sql", apiName + "_menu.sql")), MENU_SQL_TEMPLATE);
        }

        if (archivePaths != null) {
            Path archiveRoot = backend.getParent();
            for (Path target : targets.keySet()) {
                reserveArchivePath(archiveRoot.relativize(target), archivePaths);
            }
        }
        for (Map.Entry<Path, String> target : targets.entrySet()) {
            genFile(target.getKey(), TEMPLATE_ENGINE.getTemplate(target.getValue()), genMap, cover);
        }
    }

    private static void reserveArchivePath(Path relative, Map<String, Boolean> archivePaths) {
        // ZIP 可能在不区分大小写的文件系统上解压。true 标记文件，false 标记目录。
        String file = relative.toString().toLowerCase(Locale.ROOT);
        if (archivePaths.putIfAbsent(file, true) != null) {
            throw new BadRequestException("批量下载路径冲突：" + relative);
        }
        for (Path parent = relative.getParent(); parent != null; parent = parent.getParent()) {
            String directory = parent.toString().toLowerCase(Locale.ROOT);
            if (Boolean.TRUE.equals(archivePaths.putIfAbsent(directory, false))) {
                throw new BadRequestException("批量下载路径冲突：" + relative);
            }
        }
    }

    // 获取模版数据
    private static Map<String, Object> getGenMap(List<ColumnInfo> columnInfos, GenConfig genConfig) {
        GeneratorPaths.validateConfig(genConfig);
        if (columnInfos.stream().filter(column -> PK.equals(column.getKeyType())).count() != 1) {
            throw new BadRequestException("表 " + genConfig.getTableName() + " 必须有且仅有一个主键字段");
        }
        // 存储模版字段数据
        Map<String, Object> genMap = new HashMap<>(16);
        String viewPath = GeneratorPaths.frontendViewPath(genConfig.getPath());
        String apiAlias = StringUtils.defaultIfBlank(genConfig.getApiAlias(), genConfig.getTableName());
        // 接口别名
        genMap.put("apiAlias", StringUtils.defaultString(genConfig.getApiAlias()));
        // SQL 转义文本
        genMap.put("apiAliasSql", apiAlias.replace("'", "''"));
        genMap.put("viewPath", viewPath);
        genMap.put("viewPathSql", viewPath.replace("'", "''"));
        // 包名称
        genMap.put("package", genConfig.getPack());
        // 模块名称
        genMap.put("moduleName", genConfig.getModuleName());
        // 作者
        genMap.put("author", escapeAuthorComment(genConfig.getAuthor()));
        // 创建日期
        genMap.put("date", LocalDate.now().toString());
        // 表名
        genMap.put("tableName", genConfig.getTableName());
        // 大写开头的类名
        String className = StringUtils.toCapitalizeCamelCase(genConfig.getTableName());
        // 小写开头的类名
        String changeClassName = StringUtils.toCamelCase(genConfig.getTableName());
        // 判断是否去除表前缀
        if (StringUtils.isNotEmpty(genConfig.getPrefix())) {
            className = StringUtils.toCapitalizeCamelCase(StrUtil.removePrefix(genConfig.getTableName(), genConfig.getPrefix()));
            changeClassName = StringUtils.toCamelCase(StrUtil.removePrefix(genConfig.getTableName(), genConfig.getPrefix()));
            changeClassName = StringUtils.uncapitalize(changeClassName);
        }
        GeneratorPaths.validateIdentifier(className, "去表前缀后的类名不合法");
        GeneratorPaths.validateIdentifier(changeClassName, "去表前缀后的接口文件名不合法");
        // 保存类名
        genMap.put("className", className);
        // 保存小写开头的类名
        genMap.put("changeClassName", changeClassName);
        // 存在 Timestamp 字段
        genMap.put("hasTimestamp", false);
        // 查询类中存在 Timestamp 字段
        genMap.put("queryHasTimestamp", false);
        // 存在 BigDecimal 字段
        genMap.put("hasBigDecimal", false);
        // 查询类中存在 BigDecimal 字段
        genMap.put("queryHasBigDecimal", false);
        // 是否需要创建查询
        genMap.put("hasQuery", false);
        // 自增主键
        genMap.put("auto", false);
        // 存在字典
        genMap.put("hasDict", false);
        // 存在日期注解
        genMap.put("hasDateAnnotation", false);
        // 保存字段信息
        List<Map<String, Object>> columns = new ArrayList<>();
        // 保存查询字段的信息
        List<Map<String, Object>> queryColumns = new ArrayList<>();
        // 存储字典信息
        List<String> dicts = new ArrayList<>();
        // 存储 between 信息
        List<Map<String, Object>> betweens = new ArrayList<>();
        // 存储不为空的字段信息
        List<Map<String, Object>> isNotNullColumns = new ArrayList<>();

        for (ColumnInfo column : columnInfos) {
            String columnName = column.getColumnName();
            GeneratorPaths.validateIdentifier(columnName, "字段名只能使用字母、数字和下划线，且不能以数字开头");
            String dictName = StringUtils.isBlank(column.getDictName()) ? "" : column.getDictName();
            Map<String, Object> listMap = new HashMap<>(16);
            // 字段描述
            listMap.put("remark", StringUtils.defaultString(column.getRemark()));
            // 字段类型
            listMap.put("columnKey", StringUtils.defaultString(column.getKeyType()));
            // 主键类型
            String colType = ColUtil.cloToJava(column.getColumnType());
            if (colType == null) {
                throw new BadRequestException("字段 " + columnName + " 的数据库类型不受支持：" + column.getColumnType());
            }
            // 小写开头的字段名
            String changeColumnName = StringUtils.toCamelCase(columnName);
            // 大写开头的字段名
            String capitalColumnName = StringUtils.toCapitalizeCamelCase(columnName);
            GeneratorPaths.validateIdentifier(changeColumnName, "生成的字段名不合法");
            GeneratorPaths.validateIdentifier(capitalColumnName, "生成的字段名不合法");
            if (PK.equals(column.getKeyType())) {
                // 存储主键类型
                genMap.put("pkColumnType", colType);
                // 存储小写开头的字段名
                genMap.put("pkChangeColName", changeColumnName);
                // 存储大写开头的字段名
                genMap.put("pkCapitalColName", capitalColumnName);
            }
            // 是否存在 Timestamp 类型的字段
            if (TIMESTAMP.equals(colType)) {
                genMap.put("hasTimestamp", true);
            }
            // 是否存在 BigDecimal 类型的字段
            if (BIGDECIMAL.equals(colType)) {
                genMap.put("hasBigDecimal", true);
            }
            // 主键是否自增
            if (EXTRA.equals(column.getExtra())) {
                genMap.put("auto", true);
            }
            // 主键存在字典
            if (!dictName.isEmpty()) {
                genMap.put("hasDict", true);
                if (!dicts.contains(dictName)) {
                    dicts.add(dictName);
                }
            }

            // 存储字段类型
            listMap.put("columnType", colType);
            // 存储字原始段名称
            listMap.put("columnName", columnName);
            boolean notNull = Boolean.TRUE.equals(column.getNotNull());
            // 不为空
            listMap.put("istNotNull", notNull);
            // 字段列表显示
            listMap.put("columnShow", Boolean.TRUE.equals(column.getListShow()));
            // 表单显示
            listMap.put("formShow", Boolean.TRUE.equals(column.getFormShow()));
            // 表单组件类型
            listMap.put("formType", StringUtils.isNotBlank(column.getFormType()) ? column.getFormType() : "Input");
            // 小写开头的字段名称
            listMap.put("changeColumnName", changeColumnName);
            //大写开头的字段名称
            listMap.put("capitalColumnName", capitalColumnName);
            // 字典名称
            listMap.put("dictName", dictName);
            // 日期注解
            listMap.put("dateAnnotation", column.getDateAnnotation());
            if (StringUtils.isNotBlank(column.getDateAnnotation())) {
                genMap.put("hasDateAnnotation", true);
            }
            // 添加非空字段信息
            if (notNull) {
                isNotNullColumns.add(listMap);
            }
            // 判断是否有查询，如有则把查询的字段set进columnQuery
            if (!StringUtils.isBlank(column.getQueryType())) {
                // 查询类型
                listMap.put("queryType", column.getQueryType());
                // 是否存在查询
                genMap.put("hasQuery", true);
                if (TIMESTAMP.equals(colType)) {
                    // 查询中存储 Timestamp 类型
                    genMap.put("queryHasTimestamp", true);
                }
                if (BIGDECIMAL.equals(colType)) {
                    // 查询中存储 BigDecimal 类型
                    genMap.put("queryHasBigDecimal", true);
                }
                if ("between".equalsIgnoreCase(column.getQueryType())) {
                    betweens.add(listMap);
                } else {
                    // 添加到查询列表中
                    queryColumns.add(listMap);
                }
            }
            // 添加到字段列表中
            columns.add(listMap);
        }
        // 保存字段列表
        genMap.put("columns", columns);
        // 保存查询列表
        genMap.put("queryColumns", queryColumns);
        // 保存字段列表
        genMap.put("dicts", dicts);
        // 保存查询列表
        genMap.put("betweens", betweens);
        // 保存非空字段信息
        genMap.put("isNotNullColumns", isNotNullColumns);
        return genMap;
    }

    private static String escapeAuthorComment(String author) {
        // 防止注释结束符、Javadoc 内联标签和 Java Unicode 转义改变生成源码。
        return HtmlUtil.escape(StringUtils.defaultString(author))
                .replace("\\", "&#92;")
                .replace("*/", "*&#47;")
                .replace("{", "&#123;")
                .replaceAll("[\\p{Cntrl}\\u2028\\u2029]+", " ");
    }

    private static Path getAdminFilePath(String templateName, GenConfig genConfig, String className) {
        String normalizedModule = genConfig.getModuleName().trim().replace('\\', '/');
        Path packagePath = Paths.get(normalizedModule, "src", "main", "java", genConfig.getPack().replace('.', '/'));
        switch (templateName) {
            case "Entity":
                return packagePath.resolve(Paths.get("model", "entity", className + ".java"));
            case "Controller":
                return packagePath.resolve(Paths.get("controller", className + "Controller.java"));
            case "Service":
                return packagePath.resolve(Paths.get("service", className + "Service.java"));
            case "ServiceImpl":
                return packagePath.resolve(Paths.get("service", "impl", className + "ServiceImpl.java"));
            case "Dto":
                return packagePath.resolve(Paths.get("model", "resp", className + "Dto.java"));
            case "QueryCriteria":
                return packagePath.resolve(Paths.get("model", "query", className + "QueryCriteria.java"));
            case "Mapper":
                return packagePath.resolve(Paths.get("convert", className + "Mapper.java"));
            case "Repository":
                return packagePath.resolve(Paths.get("repository", className + "Repository.java"));
            default:
                throw new IllegalArgumentException("未知后端模板：" + templateName);
        }
    }

    private static void genFile(Path output, Template template, Map<String, Object> map, boolean cover) throws IOException {
        if (!cover && Files.exists(output, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        Path directory = Files.createDirectories(output.getParent());
        Path temporary = Files.createTempFile(directory, "eladmin-gen-", ".tmp");
        try {
            try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                template.render(map, writer);
            }
            if (cover) {
                Files.move(temporary, output, StandardCopyOption.REPLACE_EXISTING);
            } else {
                Files.move(temporary, output);
            }
        } catch (FileAlreadyExistsException e) {
            if (cover) {
                throw e;
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
