package vip.eladmin.common.aspect;

import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import tools.jackson.databind.node.ObjectNode;
import vip.eladmin.common.annotation.Log;
import vip.eladmin.common.utils.JsonUtils;

import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link LogAspect} 操作日志参数采集与脱敏回归测试
 */
class LogAspectTest {

    static class DummyController {

        @Log("修改参数")
        void updateConfig(@RequestBody Map<String, Object> body) {
        }

        @Log(value = "新增通知公告", excludeParams = {"content"})
        void createNotice(@RequestBody Map<String, Object> body) {
        }

        @Log(value = "修改邮箱", excludeParams = {"code"})
        void updateEmail(@PathVariable String code, @RequestBody Map<String, Object> body) {
        }

        @Log(value = "高敏接口", saveParams = false)
        void sensitiveOperation(@RequestBody Map<String, Object> body) {
        }
    }

    @Test
    void configValueIsMaskedRecursivelyButConfigKeyIsKept() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("configKey", "sys.user.initPassword");
        body.put("configValue", "s3cret-initial-password");
        body.put("nested", Map.of("configValue", "nested-secret"));
        body.put("list", List.of(Map.of("configValue", "list-secret")));

        Method method = DummyController.class.getDeclaredMethod("updateConfig", Map.class);
        ObjectNode params = LogAspect.getParameter(method, new Object[]{body});

        assertEquals("******", params.get("configValue").asString());
        assertEquals("******", params.get("nested").get("configValue").asString());
        assertEquals("******", params.get("list").get(0).get("configValue").asString());
        assertEquals("sys.user.initPassword", params.get("configKey").asString());
        String serialized = JsonUtils.toJson(params);
        assertFalse(serialized.contains("s3cret-initial-password"));
        assertFalse(serialized.contains("nested-secret"));
        assertFalse(serialized.contains("list-secret"));
    }

    @Test
    void excludeParamsMasksSpecifiedBodyAndPathFields() throws Exception {
        Map<String, Object> noticeBody = new LinkedHashMap<>();
        noticeBody.put("title", "内部通知");
        noticeBody.put("content", "仅指定人员可见的正文");
        noticeBody.put("targetType", "USER");

        Method noticeMethod = DummyController.class.getDeclaredMethod("createNotice", Map.class);
        ObjectNode noticeParams = LogAspect.getParameter(noticeMethod, new Object[]{noticeBody});

        assertEquals("内部通知", noticeParams.get("title").asString());
        assertEquals("******", noticeParams.get("content").asString());
        assertEquals("USER", noticeParams.get("targetType").asString());

        Map<String, Object> emailBody = new LinkedHashMap<>();
        emailBody.put("email", "admin@example.com");
        emailBody.put("password", "encrypted-password");

        Method emailMethod = DummyController.class.getDeclaredMethod("updateEmail", String.class, Map.class);
        ObjectNode emailParams = LogAspect.getParameter(emailMethod, new Object[]{"654321", emailBody});

        assertEquals("******", emailParams.get("code").asString());
        assertEquals("******", emailParams.get("password").asString());
        assertEquals("admin@example.com", emailParams.get("email").asString());
        assertFalse(JsonUtils.toJson(emailParams).contains("654321"));
    }

    @Test
    void saveParamsFalseSkipsParameterRecording() throws Exception {
        Map<String, Object> body = Map.of("name", "secret-task", "value", "raw-value");
        Method method = DummyController.class.getDeclaredMethod("sensitiveOperation", Map.class);

        ObjectNode params = LogAspect.getParameter(method, new Object[]{body});

        assertTrue(params.isEmpty());
        assertEquals("{}", JsonUtils.toJson(params));
    }

    @Test
    void keywordMatchingMasksExtendedCredentialsWithoutAffectingMetadataFields() {
        ObjectNode params = JsonUtils.createObjectNode();
        params.put("initPassword", "p1");
        params.put("appSecret", "s1");
        params.put("refreshToken", "t1");
        params.put("private_key", "k1");
        params.put("config_value", "v1");
        params.put("apiCredential", "c1");
        params.put("privateKeyConfigured", true);
        params.put("passConfigured", true);
        params.put("pwdResetTime", "2026-12-30 12:00:00");
        params.put("canResetPwd", false);
        params.put("publicKey", "pub-key");
        params.put("configKey", "sys.site.title");

        LogAspect.maskSensitiveFields(params);

        assertEquals("******", params.get("initPassword").asString());
        assertEquals("******", params.get("appSecret").asString());
        assertEquals("******", params.get("refreshToken").asString());
        assertEquals("******", params.get("private_key").asString());
        assertEquals("******", params.get("config_value").asString());
        assertEquals("******", params.get("apiCredential").asString());
        assertTrue(params.get("privateKeyConfigured").asBoolean());
        assertTrue(params.get("passConfigured").asBoolean());
        assertEquals("2026-12-30 12:00:00", params.get("pwdResetTime").asString());
        assertFalse(params.get("canResetPwd").asBoolean());
        assertEquals("pub-key", params.get("publicKey").asString());
        assertEquals("sys.site.title", params.get("configKey").asString());
    }
}
