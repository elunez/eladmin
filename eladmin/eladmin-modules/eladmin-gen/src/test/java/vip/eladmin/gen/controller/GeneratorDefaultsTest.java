package vip.eladmin.gen.controller;

import vip.eladmin.gen.model.entity.ColumnInfo;
import vip.eladmin.gen.model.entity.GenConfig;
import vip.eladmin.common.exception.GlobalExceptionHandler;
import vip.eladmin.gen.repository.ColumnInfoRepository;
import vip.eladmin.gen.repository.GenConfigRepository;
import vip.eladmin.gen.service.impl.GenConfigServiceImpl;
import vip.eladmin.gen.service.impl.GeneratorServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GeneratorDefaultsTest {

    private final GenConfigRepository configs = mock(GenConfigRepository.class);
    private final ColumnInfoRepository columns = mock(ColumnInfoRepository.class);
    private final EntityManager metadata = mock(EntityManager.class);
    private final GenConfigServiceImpl configService = new GenConfigServiceImpl(configs);
    private final GeneratorServiceImpl generatorService = new GeneratorServiceImpl(columns, configs);
    private final GeneratorController generatorController = new GeneratorController(generatorService, configService);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(configService, "defaultAuthor", "ELADMIN");
        ReflectionTestUtils.setField(generatorService, "em", metadata);
        ReflectionTestUtils.setField(generatorController, "generatorEnabled", true);
        when(configs.findTableComment("people")).thenReturn(Optional.of("人员"));
        mvc = MockMvcBuilders.standaloneSetup(new GenConfigController(configService), generatorController)
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    void returnsUnsavedDefaultsAndUsesTableNameForBlankComment() throws Exception {
        mvc.perform(get("/api/genConfig").param("tableName", "people"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").doesNotExist())
                .andExpect(jsonPath("$.apiAlias").value("人员"))
                .andExpect(jsonPath("$.moduleName").value("eladmin-system"))
                .andExpect(jsonPath("$.pack").value("vip.eladmin.generated"))
                .andExpect(jsonPath("$.path").value("generated/people"))
                .andExpect(jsonPath("$.apiPath").value("src/api"))
                .andExpect(jsonPath("$.prefix").value(""))
                .andExpect(jsonPath("$.cover").value(false))
                .andExpect(jsonPath("$.author").value("ELADMIN"));

        ReflectionTestUtils.setField(configService, "defaultAuthor", "项目作者");
        when(configs.findTableComment("people")).thenReturn(Optional.of("  "));
        mvc.perform(get("/api/genConfig").param("tableName", "people"))
                .andExpect(jsonPath("$.apiAlias").value("people"))
                .andExpect(jsonPath("$.author").value("项目作者"));
        verify(configs, never()).save(any(GenConfig.class));
        verifyNoInteractions(columns, metadata);
    }

    @Test
    void previewsAndDownloadsUnconfiguredTableWithoutSaving() throws Exception {
        tableColumns(Arrays.asList(
                new Object[]{"id", "NO", "bigint", "编号", "PRI", "auto_increment"},
                new Object[]{"display_name", "YES", "varchar", "姓名", "", ""}));

        preview().andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'Entity')].path").value(
                        hasItem("eladmin/eladmin-system/src/main/java/vip/eladmin/generated/model/entity/People.java")))
                .andExpect(jsonPath("$[?(@.name == 'Entity')].language").value(hasItem("java")))
                .andExpect(jsonPath("$[?(@.name == 'Entity')].content").value(
                        hasItem(containsString("private String displayName;"))))
                .andExpect(jsonPath("$[?(@.name == 'index')].content").value(
                        hasItem(containsString("from '@/api/people'"))))
                .andExpect(jsonPath("$[?(@.name == 'menu.sql')].path").value(hasItem("sql/people_menu.sql")))
                .andExpect(jsonPath("$[?(@.name == 'menu.sql')].language").value(hasItem("sql")));

        byte[] zip = download().andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename*=UTF-8''eladmin.zip"))
                .andReturn().getResponse().getContentAsByteArray();
        Set<String> entries = zipEntries(zip);
        assertTrue(entries.contains("eladmin/eladmin-system/src/main/java/vip/eladmin/generated/model/entity/People.java"));
        assertTrue(entries.contains("eladmin-web/src/views/generated/people/index.vue"));
        assertTrue(entries.contains("eladmin-web/src/api/people.js"));
        assertTrue(entries.contains("sql/people_menu.sql"));
        verify(configs, never()).save(any(GenConfig.class));
        verify(columns, never()).saveAll(any());
    }

    @Test
    void directGenerationRequiresSavedConfigAndKeepsTheEnvironmentSwitch() throws Exception {
        generate().andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("请先保存生成配置"));
        ReflectionTestUtils.setField(generatorController, "generatorEnabled", false);
        mvc.perform(get("/api/generator/meta"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.generatorEnabled").value(false));
        generate().andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("此环境不允许生成代码")));
        verifyNoInteractions(columns, metadata);
    }

    @Test
    void usesSavedConfigAndColumnsForPreviewDownloadAndDirectGeneration(@TempDir Path projects) throws Exception {
        GenConfig saved = new GenConfig("people");
        saved.setId(5L);
        saved.setApiAlias("自定义名称");
        saved.setAuthor("自定义作者");
        saved.setModuleName("eladmin-system");
        saved.setPack("vip.eladmin.custom");
        saved.setPath("custom/records");
        saved.setPrefix("pe");
        saved.setCover(true);
        when(configs.findByTableName("people")).thenReturn(saved);
        ColumnInfo key = new ColumnInfo("people", "record_id", true, "bigint", "自定义编号", "PRI", "");
        key.setQueryType("=");
        when(columns.findByTableNameOrderByIdAsc("people")).thenReturn(Collections.singletonList(key));

        mvc.perform(get("/api/genConfig").param("tableName", "people"))
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.apiAlias").value("自定义名称"))
                .andExpect(jsonPath("$.author").value("自定义作者"))
                .andExpect(jsonPath("$.path").value("custom/records"))
                .andExpect(jsonPath("$.cover").value(true));
        preview().andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'index')].content").value(
                        hasItem(containsString("自定义编号"))));
        byte[] zip = download().andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        Set<String> entries = zipEntries(zip);
        assertTrue(entries.contains("eladmin-web/src/views/custom/records/index.vue"));
        assertTrue(entries.contains("eladmin-web/src/api/ople.js"));
        assertTrue(entries.contains("sql/ople_menu.sql"));

        Path backend = projects.resolve("eladmin");
        Path frontend = projects.resolve("eladmin-web");
        Files.createDirectories(backend.resolve("eladmin-system"));
        Files.createDirectories(frontend.resolve("src/views"));
        Files.createDirectories(frontend.resolve("src/api"));
        ReflectionTestUtils.setField(generatorService, "backendRoot", backend.toString());
        ReflectionTestUtils.setField(generatorService, "frontendRoot", frontend.toString());
        generate().andExpect(status().isOk());
        assertTrue(Files.isRegularFile(frontend.resolve("src/views/custom/records/index.vue")));
        assertTrue(Files.isRegularFile(backend.resolve(
                "eladmin-system/src/main/java/vip/eladmin/custom/model/entity/Ople.java")));
        assertTrue(!Files.exists(projects.resolve("sql/ople_menu.sql")));
        verifyNoInteractions(metadata);
        verify(configs, never()).save(any(GenConfig.class));
        verify(columns, never()).saveAll(any());
    }

    @Test
    void rejectsMissingTableAndTablesWithoutASupportedPrimaryKey() throws Exception {
        when(configs.findTableComment("people")).thenReturn(Optional.empty());
        preview().andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("表 people 不存在"));
        verifyNoInteractions(columns, metadata);

        when(configs.findTableComment("people")).thenReturn(Optional.of(""));
        tableColumns(Collections.singletonList(new Object[]{"name", "YES", "varchar", "", "", ""}));
        preview().andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("表 people 必须有且仅有一个主键字段"));
        tableColumns(Arrays.asList(
                new Object[]{"id", "NO", "bigint", "", "PRI", ""},
                new Object[]{"other_id", "NO", "bigint", "", "PRI", ""}));
        download().andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("表 people 必须有且仅有一个主键字段"));
    }

    @Test
    void reportsUnsupportedColumnTypeBeforeSendingAnArchive() throws Exception {
        tableColumns(Arrays.asList(
                new Object[]{"id", "NO", "bigint", "", "PRI", ""},
                new Object[]{"shape", "YES", "geometry", "", "", ""}));
        download().andExpect(status().isBadRequest())
                .andExpect(header().doesNotExist("Content-Disposition"))
                .andExpect(jsonPath("$.message").value("字段 shape 的数据库类型不受支持：geometry"));
    }

    @Test
    void downloadsSavedAndUnconfiguredTablesTogetherAndIgnoresDuplicateSelections() throws Exception {
        GenConfig saved = savedConfig("report", "system/reports");
        when(configs.findByTableName("report")).thenReturn(saved);
        when(columns.findByTableNameOrderByIdAsc("report")).thenReturn(Collections.singletonList(
                new ColumnInfo("report", "report_id", true, "bigint", "", "PRI", "")));
        tableColumns(Collections.singletonList(new Object[]{"id", "NO", "bigint", "", "PRI", "auto_increment"}));
        ReflectionTestUtils.setField(generatorController, "generatorEnabled", false);

        byte[] zip = downloadBatch("[\"people\",\"report\",\"people\"]").andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename*=UTF-8''eladmin-batch.zip"))
                .andReturn().getResponse().getContentAsByteArray();
        Set<String> entries = zipEntries(zip);
        assertTrue(entries.contains("eladmin/eladmin-system/src/main/java/vip/eladmin/generated/model/entity/People.java"));
        assertTrue(entries.contains("eladmin/eladmin-system/src/main/java/vip/eladmin/report/model/entity/Report.java"));
        assertTrue(entries.contains("eladmin-web/src/views/generated/people/index.vue"));
        assertTrue(entries.contains("eladmin-web/src/views/system/reports/index.vue"));
        assertTrue(entries.contains("eladmin-web/src/api/people.js"));
        assertTrue(entries.contains("eladmin-web/src/api/report.js"));
        verify(configs).findTableComment("people");
        verify(configs, never()).save(any(GenConfig.class));
        verify(columns, never()).saveAll(any());
    }

    @Test
    void rejectsAnEmptyOversizedOrInvalidBatch() throws Exception {
        downloadBatch("[]").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("请选择 1 至 100 张表"));
        downloadBatch("[" + String.join(",", Collections.nCopies(101, "\"people\"")) + "]")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("请选择 1 至 100 张表"));
        downloadBatch("[null]").andExpect(status().isBadRequest());
        verifyNoInteractions(columns, metadata);
    }

    @Test
    void reportsTheTableThatCannotRenderWithoutSendingAPartialZip() throws Exception {
        when(configs.findTableComment("report")).thenReturn(Optional.of(""));
        when(columns.findByTableNameOrderByIdAsc("report")).thenReturn(Collections.singletonList(
                new ColumnInfo("report", "shape", false, "geometry", "", "PRI", "")));
        tableColumns(Collections.singletonList(new Object[]{"id", "NO", "bigint", "", "PRI", ""}));

        downloadBatch("[\"people\",\"report\"]").andExpect(status().isBadRequest())
                .andExpect(header().doesNotExist("Content-Disposition"))
                .andExpect(jsonPath("$.message").value("表 report 导出失败：字段 shape 的数据库类型不受支持：geometry"));
    }

    @Test
    void rejectsPathsThatCollideOnACaseInsensitiveFileSystem() throws Exception {
        GenConfig saved = savedConfig("report", "Generated/PEOPLE");
        when(configs.findByTableName("report")).thenReturn(saved);
        tableColumns(Collections.singletonList(new Object[]{"id", "NO", "bigint", "", "PRI", ""}));

        downloadBatch("[\"people\",\"report\"]").andExpect(status().isBadRequest())
                .andExpect(header().doesNotExist("Content-Disposition"))
                .andExpect(jsonPath("$.message").value(containsString("表 report 导出失败：批量下载路径冲突")));
    }

    private GenConfig savedConfig(String table, String path) {
        when(configs.findTableComment(table)).thenReturn(Optional.of(""));
        GenConfig config = new GenConfig(table);
        config.setId(6L);
        config.setModuleName("eladmin-system");
        config.setPack("vip.eladmin." + table);
        config.setPath(path);
        return config;
    }

    private ResultActions downloadBatch(String body) throws Exception {
        return mvc.perform(post("/api/generator/download/batch").contentType(MediaType.APPLICATION_JSON)
                .characterEncoding("UTF-8").content(body));
    }

    private void tableColumns(List<Object[]> rows) {
        Query query = mock(Query.class);
        when(metadata.createNativeQuery(anyString())).thenReturn(query);
        when(query.getResultList()).thenReturn(rows);
    }

    private ResultActions preview() throws Exception {
        return mvc.perform(get("/api/generator/preview").param("tableName", "people"));
    }

    private ResultActions download() throws Exception {
        return mvc.perform(get("/api/generator/download").param("tableName", "people"));
    }

    private ResultActions generate() throws Exception {
        return mvc.perform(post("/api/generator/generate").param("tableName", "people"));
    }

    private static Set<String> zipEntries(byte[] bytes) throws Exception {
        Set<String> entries = new HashSet<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                entries.add(entry.getName());
            }
        }
        return entries;
    }
}
