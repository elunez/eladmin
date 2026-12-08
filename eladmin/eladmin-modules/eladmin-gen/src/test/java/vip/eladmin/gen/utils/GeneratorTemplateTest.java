package vip.eladmin.gen.utils;

import vip.eladmin.gen.model.entity.ColumnInfo;
import vip.eladmin.gen.model.entity.GenConfig;
import vip.eladmin.common.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeneratorTemplateTest {

    @Test
    void rendersDisplayTextInItsOwnOutputContext() {
        GenConfig config = configuration();
        config.setApiAlias("报表 \"引用\" '单引号' </script>");
        config.setAuthor("示例 */ \\u000a");
        ColumnInfo column = primaryColumn("id");
        column.setRemark("编号 \"引用\" & {{示例}}");
        column.setQueryType("=");

        List<Map<String, Object>> rendered = GenUtil.preview(Collections.singletonList(column), config);
        String controller = template(rendered, "Controller");
        String view = template(rendered, "index");

        assertTrue(controller.contains("package vip.eladmin.report.controller;"));
        assertTrue(controller.contains("import vip.eladmin.common.annotation.Log;"));
        assertTrue(controller.contains("报表 \\\"引用\\\""));
        assertTrue(controller.contains("*&#47;"));
        assertTrue(controller.contains("&#92;u000a"));
        assertTrue(view.contains("报表"));
        assertEquals(view.indexOf("</script>"), view.lastIndexOf("</script>"));
        assertTrue(view.contains("v-pre class=\"el-form-item-label\""));
        assertTrue(view.contains("&amp;"));
        assertTrue(view.contains("{{示例}}"));
    }

    @Test
    void rejectsAnInvalidColumnIdentifierBeforeRendering() {
        assertThrows(BadRequestException.class,
                () -> GenUtil.preview(Collections.singletonList(primaryColumn("invalid column")), configuration()));
    }

    private static GenConfig configuration() {
        GenConfig config = new GenConfig("report_record");
        config.setModuleName("eladmin-system");
        config.setPack("vip.eladmin.report");
        config.setPath("system/report");
        return config;
    }

    private static ColumnInfo primaryColumn(String name) {
        ColumnInfo column = new ColumnInfo();
        column.setColumnName(name);
        column.setColumnType("bigint");
        column.setKeyType("PRI");
        column.setExtra("auto_increment");
        column.setNotNull(true);
        column.setListShow(true);
        column.setFormShow(true);
        return column;
    }

    private static String template(List<Map<String, Object>> rendered, String name) {
        return rendered.stream().filter(item -> name.equals(item.get("name")))
                .map(item -> item.get("content").toString()).findFirst().orElseThrow(AssertionError::new);
    }
}
