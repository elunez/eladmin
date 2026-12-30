package vip.eladmin.common.aspect;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;
import vip.eladmin.common.utils.JsonUtils;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * {@link LogAspect} 操作日志脱敏回归测试：SysConfig 的 configValue 不得明文写入日志
 */
class LogAspectTest {

    @Test
    void configValueIsMaskedRecursivelyButConfigKeyIsKept() throws Exception {
        ObjectNode params = JsonUtils.createObjectNode();
        params.put("configKey", "sys.user.initPassword");
        params.put("configValue", "s3cret-initial-password");
        ObjectNode nested = JsonUtils.createObjectNode();
        nested.put("configValue", "nested-secret");
        params.set("nested", nested);
        params.set("list", JsonUtils.valueToTree(java.util.List.of(
                java.util.Map.of("configValue", "list-secret"))));

        Method mask = LogAspect.class.getDeclaredMethod("maskSensitiveFields", JsonNode.class);
        mask.setAccessible(true);
        mask.invoke(null, params);

        assertEquals("******", params.get("configValue").asString());
        assertEquals("******", params.get("nested").get("configValue").asString());
        assertEquals("******", params.get("list").get(0).get("configValue").asString());
        assertEquals("sys.user.initPassword", params.get("configKey").asString());
        assertFalse(JsonUtils.toJson(params).contains("s3cret-initial-password"));
    }
}
