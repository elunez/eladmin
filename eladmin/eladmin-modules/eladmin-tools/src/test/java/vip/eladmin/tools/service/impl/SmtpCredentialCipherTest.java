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
package vip.eladmin.tools.service.impl;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import vip.eladmin.tools.model.entity.EmailConfig;
import vip.eladmin.tools.model.req.EmailConfigForm;
import vip.eladmin.common.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import java.util.Arrays;
import java.util.Base64;
import static org.junit.jupiter.api.Assertions.*;

class SmtpCredentialCipherTest {

    private final SmtpCredentialCipher cipher = cipherWithKey((byte) 1);

    @Test
    void encryptsUtf8WithFreshNoncesAndFitsExistingColumn() {
        String password = "授权码";
        String ciphertext = cipher.encrypt(password);
        assertNotEquals(ciphertext, cipher.encrypt(password));
        assertEquals(password, cipher.decrypt(ciphertext));

        char[] chars = new char[159];
        Arrays.fill(chars, 'a');
        String maxPassword = new String(chars);
        assertEquals(255, cipher.encrypt(maxPassword).length());
        assertEquals(maxPassword, cipher.decrypt(cipher.encrypt(maxPassword)));
        assertThrows(BadRequestException.class, () -> cipher.encrypt(maxPassword + "a"));
    }

    @Test
    void rejectsLegacyCredentialsTamperingAndIncorrectKeys() {
        assertThrows(BadRequestException.class, () -> cipher.decrypt("0011223344556677"));
        assertThrows(BadRequestException.class, () -> cipher.decrypt(null));

        String stored = cipher.encrypt("smtp-test");
        byte[] payload = Base64.getUrlDecoder().decode(stored.substring("gcm1:".length()));
        payload[payload.length - 1] ^= 1;
        String modified = "gcm1:" + Base64.getUrlEncoder().withoutPadding().encodeToString(payload);
        assertThrows(BadRequestException.class, () -> cipher.decrypt(modified));
        assertThrows(BadRequestException.class, () -> cipherWithKey((byte) 2).decrypt(stored));
        SmtpCredentialCipher missingKey = new SmtpCredentialCipher("");
        assertEquals(503, assertThrows(BadRequestException.class, () -> missingKey.encrypt("smtp-test")).getStatus().intValue());
    }

    @Test
    void acceptsPasswordInputWithoutSerializingItToAuditOrApi() {
        EmailConfigForm form = JSON.parseObject("{\"host\":\"smtp.example\",\"pass\":\"smtp-test\"}", EmailConfigForm.class);
        assertEquals("smtp-test", form.getPass());
        JSONObject audit = (JSONObject) JSON.toJSON(form);
        assertEquals("smtp.example", audit.getString("host"));
        assertFalse(audit.containsKey("pass"));

        EmailConfig config = new EmailConfig();
        config.setHost("smtp.example");
        config.setPass(cipher.encrypt("smtp-test"));
        EmailConfigForm response = EmailConfigForm.from(config);
        assertNull(response.getPass());
        assertEquals(Boolean.TRUE, response.getPassConfigured());
        assertFalse(JSON.parseObject(JSON.toJSONString(response)).containsKey("pass"));

        EmailConfig emptyPassConfig = new EmailConfig();
        emptyPassConfig.setHost("smtp.example");
        assertEquals(Boolean.FALSE, EmailConfigForm.from(emptyPassConfig).getPassConfigured());
    }

    private static SmtpCredentialCipher cipherWithKey(byte value) {
        byte[] key = new byte[16];
        Arrays.fill(key, value);
        return new SmtpCredentialCipher(Base64.getEncoder().encodeToString(key));
    }
}
