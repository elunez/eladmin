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

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import vip.eladmin.common.exception.BadRequestException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 支付宝应用私钥 AES-GCM 加解密组件
 */
@Component
public class AlipayCredentialCipher {

    private static final String PREFIX = "gcm1:";
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final int MAX_STORED_LENGTH = 16384;
    private static final int MAX_PRIVATE_KEY_BYTES = 8192;
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";

    private final SecureRandom random = new SecureRandom();
    private final String encodedKey;

    @Autowired
    public AlipayCredentialCipher(
            @Value("${alipay.credential-key:}") String alipayCredentialKey,
            @Value("${smtp.credential-key:}") String smtpCredentialKey) {
        this(StringUtils.hasText(alipayCredentialKey) ? alipayCredentialKey : smtpCredentialKey);
    }

    public AlipayCredentialCipher(String encodedKey) {
        this.encodedKey = encodedKey;
    }

    /**
     * 使用 AES-GCM 加密支付宝应用私钥并返回带版本前缀的密文
     */
    public String encrypt(String privateKey) {
        if (privateKey == null) {
            throw new BadRequestException("应用私钥不能为空");
        }
        byte[] keyBytes = privateKey.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length > MAX_PRIVATE_KEY_BYTES) {
            throw new BadRequestException("应用私钥过长，最多支持 8192 个 UTF-8 字节");
        }
        byte[] nonce = new byte[NONCE_BYTES];
        random.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, nonce));
            byte[] ciphertext = cipher.doFinal(keyBytes);
            byte[] payload = ByteBuffer.allocate(nonce.length + ciphertext.length).put(nonce).put(ciphertext).array();
            return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(payload);
        } catch (GeneralSecurityException e) {
            throw new BadRequestException(HttpStatus.SERVICE_UNAVAILABLE, "无法加密支付宝私钥，请检查 Java 加密配置");
        }
    }

    /**
     * 校验格式并解密数据库中存储的支付宝应用私钥密文
     */
    public String decrypt(String stored) {
        if (stored == null || !stored.startsWith(PREFIX) || stored.length() > MAX_STORED_LENGTH) {
            throw new BadRequestException("请在支付宝配置中重新填写并保存应用私钥");
        }
        byte[] payload;
        try {
            payload = Base64.getUrlDecoder().decode(stored.substring(PREFIX.length()));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("支付宝私钥密文格式无效，请重新保存私钥");
        }
        if (payload.length <= NONCE_BYTES + TAG_BITS / Byte.SIZE) {
            throw new BadRequestException("支付宝私钥密文格式无效，请重新保存私钥");
        }
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, payload, 0, NONCE_BYTES));
            byte[] keyBytes = cipher.doFinal(payload, NONCE_BYTES, payload.length - NONCE_BYTES);
            return new String(keyBytes, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new BadRequestException("无法解密支付宝私钥，请检查密钥或重新保存私钥");
        }
    }

    private SecretKeySpec key() {
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(encodedKey == null ? "" : encodedKey.trim());
        } catch (IllegalArgumentException e) {
            throw invalidKey();
        }
        if (bytes.length != 16) {
            throw invalidKey();
        }
        return new SecretKeySpec(bytes, "AES");
    }

    private BadRequestException invalidKey() {
        return new BadRequestException(HttpStatus.SERVICE_UNAVAILABLE,
                "请配置 ALIPAY_CREDENTIAL_KEY（或复用 SMTP_CREDENTIAL_KEY），Base64 解码后须为 16 字节");
    }
}
