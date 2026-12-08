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

import vip.eladmin.common.exception.BadRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * SMTP 邮件凭据 AES-GCM 加解密组件
 */
@Component
public class SmtpCredentialCipher {

    private static final String PREFIX = "gcm1:";
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final int MAX_STORED_LENGTH = 255;
    private static final int MAX_PASSWORD_BYTES = 159;
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";

    private final SecureRandom random = new SecureRandom();
    private final String encodedKey;

    public SmtpCredentialCipher(@Value("${smtp.credential-key:}") String encodedKey) {
        this.encodedKey = encodedKey;
    }

    /**
     * 使用 AES-GCM 加密明文 SMTP 密码并返回带版本前缀的密文
     */
    public String encrypt(String password) {
        byte[] passwordBytes = password.getBytes(StandardCharsets.UTF_8);
        if (passwordBytes.length > MAX_PASSWORD_BYTES) {
            throw new BadRequestException("SMTP 密码过长，最多支持 159 个 UTF-8 字节");
        }
        byte[] nonce = new byte[NONCE_BYTES];
        random.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, nonce));
            byte[] ciphertext = cipher.doFinal(passwordBytes);
            byte[] payload = ByteBuffer.allocate(nonce.length + ciphertext.length).put(nonce).put(ciphertext).array();
            return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(payload);
        } catch (GeneralSecurityException e) {
            throw new BadRequestException(HttpStatus.SERVICE_UNAVAILABLE, "无法加密 SMTP 密码，请检查 Java 加密配置");
        }
    }

    /**
     * 校验格式并解密数据库中存储的 SMTP 密文凭据
     */
    public String decrypt(String stored) {
        if (stored == null || !stored.startsWith(PREFIX) || stored.length() > MAX_STORED_LENGTH) {
            throw new BadRequestException("请在邮件配置中重新填写并保存 SMTP 密码");
        }
        byte[] payload;
        try {
            payload = Base64.getUrlDecoder().decode(stored.substring(PREFIX.length()));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("SMTP 凭据格式无效，请重新保存密码");
        }
        if (payload.length <= NONCE_BYTES + TAG_BITS / Byte.SIZE) {
            throw new BadRequestException("SMTP 凭据格式无效，请重新保存密码");
        }
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, payload, 0, NONCE_BYTES));
            byte[] password = cipher.doFinal(payload, NONCE_BYTES, payload.length - NONCE_BYTES);
            return new String(password, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new BadRequestException("无法解密 SMTP 凭据，请检查密钥或重新保存密码");
        }
    }

    private SecretKeySpec key() {
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(encodedKey.trim());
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
                "请配置 SMTP_CREDENTIAL_KEY，Base64 解码后须为 16 字节");
    }
}
