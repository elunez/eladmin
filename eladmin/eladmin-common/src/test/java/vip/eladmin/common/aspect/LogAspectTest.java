package vip.eladmin.common.aspect;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import vip.eladmin.common.annotation.Log;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link LogAspect} 操作日志参数采集与脱敏回归测试
 */
class LogAspectTest {

    static class DummyController {

        @Log("修改参数")
        void updateConfig(@RequestBody JSONObject body) {
        }

        @Log(value = "新增通知公告", excludeParams = {"content"})
        void createNotice(@RequestBody JSONObject body) {
        }

        @Log(value = "修改邮箱", excludeParams = {"code"})
        void updateEmail(@PathVariable("code") String code, @RequestBody JSONObject body) {
        }

        @Log(value = "高敏接口", saveParams = false)
        void sensitiveOperation(@RequestBody JSONObject body) {
        }
    }

    @Test
    void configValueIsMaskedRecursivelyButConfigKeyIsKept() throws Exception {
        JSONObject body = new JSONObject();
        body.put("configKey", "sys.user.initPassword");
        body.put("configValue", "s3cret-initial-password");
        JSONObject nested = new JSONObject();
        nested.put("configValue", "nested-secret");
        body.put("nested", nested);
        JSONArray list = new JSONArray();
        JSONObject item = new JSONObject();
        item.put("configValue", "list-secret");
        list.add(item);
        body.put("list", list);

        Method method = DummyController.class.getDeclaredMethod("updateConfig", JSONObject.class);
        JSONObject params = LogAspect.getParameter(method, new Object[]{body});

        assertEquals("******", params.getString("configValue"));
        assertEquals("******", params.getJSONObject("nested").getString("configValue"));
        assertEquals("******", params.getJSONArray("list").getJSONObject(0).getString("configValue"));
        assertEquals("sys.user.initPassword", params.getString("configKey"));
        String serialized = JSON.toJSONString(params);
        assertFalse(serialized.contains("s3cret-initial-password"));
        assertFalse(serialized.contains("nested-secret"));
        assertFalse(serialized.contains("list-secret"));
    }

    @Test
    void excludeParamsMasksSpecifiedBodyAndPathFields() throws Exception {
        JSONObject noticeBody = new JSONObject();
        noticeBody.put("title", "内部通知");
        noticeBody.put("content", "仅指定人员可见的正文");
        noticeBody.put("targetType", "USER");

        Method noticeMethod = DummyController.class.getDeclaredMethod("createNotice", JSONObject.class);
        JSONObject noticeParams = LogAspect.getParameter(noticeMethod, new Object[]{noticeBody});

        assertEquals("内部通知", noticeParams.getString("title"));
        assertEquals("******", noticeParams.getString("content"));
        assertEquals("USER", noticeParams.getString("targetType"));

        JSONObject emailBody = new JSONObject();
        emailBody.put("email", "admin@example.com");
        emailBody.put("password", "encrypted-password");

        Method emailMethod = DummyController.class.getDeclaredMethod("updateEmail", String.class, JSONObject.class);
        JSONObject emailParams = LogAspect.getParameter(emailMethod, new Object[]{"654321", emailBody});

        assertEquals("******", emailParams.getString("code"));
        assertEquals("******", emailParams.getString("password"));
        assertEquals("admin@example.com", emailParams.getString("email"));
        assertFalse(JSON.toJSONString(emailParams).contains("654321"));
    }

    @Test
    void saveParamsFalseSkipsParameterRecording() throws Exception {
        JSONObject body = new JSONObject();
        body.put("name", "secret-task");
        body.put("value", "raw-value");
        Method method = DummyController.class.getDeclaredMethod("sensitiveOperation", JSONObject.class);

        JSONObject params = LogAspect.getParameter(method, new Object[]{body});

        assertTrue(params.isEmpty());
        assertEquals("{}", JSON.toJSONString(params));
    }

    @Test
    void keywordMatchingMasksExtendedCredentialsWithoutAffectingMetadataFields() {
        JSONObject params = new JSONObject();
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

        assertEquals("******", params.getString("initPassword"));
        assertEquals("******", params.getString("appSecret"));
        assertEquals("******", params.getString("refreshToken"));
        assertEquals("******", params.getString("private_key"));
        assertEquals("******", params.getString("config_value"));
        assertEquals("******", params.getString("apiCredential"));
        assertTrue(params.getBooleanValue("privateKeyConfigured"));
        assertTrue(params.getBooleanValue("passConfigured"));
        assertEquals("2026-12-30 12:00:00", params.getString("pwdResetTime"));
        assertFalse(params.getBooleanValue("canResetPwd"));
        assertEquals("pub-key", params.getString("publicKey"));
        assertEquals("sys.site.title", params.getString("configKey"));
    }
}
