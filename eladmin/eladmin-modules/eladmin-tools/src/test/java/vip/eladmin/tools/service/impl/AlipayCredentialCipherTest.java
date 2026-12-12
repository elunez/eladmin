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
import org.junit.jupiter.api.Test;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.tools.model.entity.AlipayConfig;
import vip.eladmin.tools.model.req.AlipayConfigForm;
import java.util.Arrays;
import java.util.Base64;
import static org.junit.jupiter.api.Assertions.*;

class AlipayCredentialCipherTest {

    private final AlipayCredentialCipher cipher = cipherWithKey((byte) 3);

    @Test
    void encryptsLongRsaPrivateKeyWithFreshNonces() {
        char[] keyChars = new char[3200];
        Arrays.fill(keyChars, 'M');
        String rsaKey = new String(keyChars);

        String c1 = cipher.encrypt(rsaKey);
        String c2 = cipher.encrypt(rsaKey);
        assertNotEquals(c1, c2);
        assertEquals(rsaKey, cipher.decrypt(c1));

        char[] overLimit = new char[8193];
        Arrays.fill(overLimit, 'A');
        assertThrows(BadRequestException.class, () -> cipher.encrypt(new String(overLimit)));
        assertThrows(BadRequestException.class, () -> cipher.encrypt(null));
    }

    @Test
    void rejectsLegacyPlaintextTamperingAndMissingKey() {
        assertThrows(BadRequestException.class, () -> cipher.decrypt("MIIEvAIBADANBgkqhkiG9w0BAQEFAASCBK"));
        assertThrows(BadRequestException.class, () -> cipher.decrypt(null));

        String stored = cipher.encrypt("sample-private-key");
        byte[] payload = Base64.getUrlDecoder().decode(stored.substring("gcm1:".length()));
        payload[payload.length - 1] ^= 1;
        String tampered = "gcm1:" + Base64.getUrlEncoder().withoutPadding().encodeToString(payload);
        assertThrows(BadRequestException.class, () -> cipher.decrypt(tampered));
        assertThrows(BadRequestException.class, () -> cipherWithKey((byte) 9).decrypt(stored));

        AlipayCredentialCipher missingKey = new AlipayCredentialCipher("");
        assertEquals(503, assertThrows(BadRequestException.class, () -> missingKey.encrypt("key")).getStatus().intValue());
    }

    @Test
    void alipayConfigFormNeverSerializesPrivateKey() {
        AlipayConfigForm req = JSON.parseObject("{\"appId\":\"2021000000000001\",\"privateKey\":\"secret-pkcs8\"}", AlipayConfigForm.class);
        assertEquals("secret-pkcs8", req.getPrivateKey());
        JSONObject audit = (JSONObject) JSON.toJSON(req);
        assertEquals("2021000000000001", audit.getString("appId"));
        assertFalse(audit.containsKey("privateKey"));

        AlipayConfig saved = new AlipayConfig();
        saved.setAppId("2021000000000001");
        saved.setPrivateKey(cipher.encrypt("secret-pkcs8"));
        AlipayConfigForm view = AlipayConfigForm.from(saved);
        assertNull(view.getPrivateKey());
        assertEquals(Boolean.TRUE, view.getPrivateKeyConfigured());
        assertFalse(JSON.parseObject(JSON.toJSONString(view)).containsKey("privateKey"));

        AlipayConfigForm emptyView = AlipayConfigForm.from(new AlipayConfig());
        assertEquals(Boolean.FALSE, emptyView.getPrivateKeyConfigured());
        assertEquals(AliPayServiceImpl.SANDBOX_GATEWAY_URL, emptyView.getGatewayUrl());
    }

    private static AlipayCredentialCipher cipherWithKey(byte value) {
        byte[] key = new byte[16];
        Arrays.fill(key, value);
        return new AlipayCredentialCipher(Base64.getEncoder().encodeToString(key));
    }
}
