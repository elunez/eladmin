package me.zhengjie.utils;

import me.zhengjie.domain.ColumnInfo;
import me.zhengjie.domain.GenConfig;
import me.zhengjie.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class GeneratorPathsTest {

    @Test
    void supportsRelativeAndLegacyViewPaths() {
        assertEquals("system/report", GeneratorPaths.frontendViewPath("system/report"));
        assertEquals("system/report", GeneratorPaths.frontendViewPath("eladmin-web/src/views/system/report/"));
        assertEquals("system/report", GeneratorPaths.frontendViewPath("C:\\work\\frontend\\src\\views\\system\\report"));
        assertThrows(BadRequestException.class, () -> GeneratorPaths.frontendViewPath("/custom/directory"));
        assertThrows(BadRequestException.class, () -> GeneratorPaths.frontendViewPath("src/views"));
        assertThrows(BadRequestException.class, () -> GeneratorPaths.frontendViewPath("system/../report"));
    }

    @Test
    void rejectsNonIdentifiersAndOutputOutsideTheRoot(@TempDir Path root) {
        assertThrows(BadRequestException.class, () -> GeneratorPaths.validateTableName("invalid table"));
        assertThrows(BadRequestException.class, () -> GeneratorPaths.resolveOutput(root, Paths.get("..", "output")));
    }

    @Test
    void rejectsLinkedOutputDirectories(@TempDir Path root) throws IOException {
        Path output = Files.createDirectory(root.resolve("output"));
        Path separate = Files.createDirectory(root.resolve("separate"));
        try {
            Files.createSymbolicLink(output.resolve("linked"), separate);
        } catch (IOException | UnsupportedOperationException | SecurityException e) {
            assumeTrue(false, "当前环境无法创建符号链接");
        }
        assertThrows(BadRequestException.class,
                () -> GeneratorPaths.resolveOutput(output, Paths.get("linked", "index.vue")));
    }

    @Test
    void generationAndArchiveUseConfiguredViewDirectoryAndMatchingApiImport(@TempDir Path root) throws IOException {
        GenConfig config = new GenConfig("report_record");
        config.setModuleName("eladmin-system");
        config.setPack("me.zhengjie.modules.report");
        config.setApiAlias("报表");
        config.setAuthor("测试");
        config.setPath("/old/checkout/eladmin-web/src/views/system/report");
        config.setApiPath(root.resolve("unused-api").toString());
        ColumnInfo id = new ColumnInfo();
        id.setColumnName("id");
        id.setColumnType("bigint");
        id.setNotNull(false);
        id.setListShow(true);
        id.setFormShow(true);
        id.setRemark("编号");
        id.setKeyType("PRI");
        id.setExtra("auto_increment");

        List<ColumnInfo> columns = Collections.singletonList(id);
        GenUtil.download(columns, config, root);

        Path frontend = root.resolve("eladmin-web/src");
        Path view = frontend.resolve("views/system/report/index.vue");
        assertTrue(Files.isRegularFile(frontend.resolve("api/reportRecord.js")));
        assertTrue(Files.isRegularFile(root.resolve(
                "eladmin/eladmin-system/src/main/java/me/zhengjie/modules/report/rest/ReportRecordController.java")));
        assertTrue(new String(Files.readAllBytes(view), StandardCharsets.UTF_8).contains("from '@/api/reportRecord'"));
        assertFalse(Files.exists(root.resolve("unused-api")));

        Path onlineBackend = root.resolve("online-backend");
        Path onlineFrontend = root.resolve("online-frontend");
        Files.createDirectories(onlineBackend.resolve("eladmin-system"));
        Files.createDirectories(onlineFrontend.resolve("src/api"));
        Path existing = onlineFrontend.resolve("src/views/system/report/index.vue");
        Files.createDirectories(existing.getParent());
        byte[] original = "已有页面".getBytes(StandardCharsets.UTF_8);
        Files.write(existing, original);
        GenUtil.generatorCode(columns, config, onlineBackend.toString(), onlineFrontend.toString());
        assertEquals("已有页面", new String(Files.readAllBytes(existing), StandardCharsets.UTF_8));
        assertTrue(Files.isRegularFile(onlineFrontend.resolve("src/api/reportRecord.js")));
        assertFalse(Files.exists(root.resolve("unused-api")));
    }
}
