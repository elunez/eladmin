/*
 * Copyright 2019-2020 the original author or authors.
 *
 * Licensed under the Apache License, Version loginCode.length.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-loginCode.length.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package vip.eladmin.system.auth.config;

import com.wf.captcha.*;
import com.wf.captcha.base.Captcha;
import lombok.Data;
import lombok.Getter;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.utils.StringUtils;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import java.awt.*;
import java.security.SecureRandom;

/**
 * 登录验证码配置信息
 * @author liaojinlong
 * @date 2025-01-13
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "login.code")
public class CaptchaConfig {

    /** 字符/动图/中文类验证码默认最小字符数 */
    private static final int MIN_TEXT_CAPTCHA_LENGTH = 4;

    /**
     * 验证码配置
     */
    @Getter
    private LoginCodeEnum codeType;

    /**
     * 验证码有效期 分钟
     */
    private Long expiration = 5L;

    /**
     * 验证码内容长度
     */
    private int length = 4;

    /**
     * 验证码宽度
     */
    private int width = 111;

    /**
     * 验证码高度
     */
    private int height = 36;

    /**
     * 验证码字体
     */
    private String fontName;

    /**
     * 字体大小
     */
    private int fontSize = 25;

    /**
     * 依据默认配置信息生产验证码
     * @return /
     */
    public Captcha getCaptcha() {
        return getCaptcha(this.codeType);
    }

    /**
     * 依据指定验证码类型生成验证码
     *
     * @param targetType 目标验证码类型（为空时回退默认配置或字符验证码）
     * @return 验证码实例
     */
    public Captcha getCaptcha(LoginCodeEnum targetType) {
        LoginCodeEnum resolvedType = targetType != null
                ? targetType
                : (this.codeType != null ? this.codeType : LoginCodeEnum.SPEC);
        int textLength = Math.max(length, MIN_TEXT_CAPTCHA_LENGTH);
        Captcha captcha;
        switch (resolvedType) {
            case ARITHMETIC:
                // 算术类型 https://gitee.com/whvse/EasyCaptcha
                captcha = new FixedArithmeticCaptcha(width, height);
                // 几位数运算，默认是两位
                captcha.setLen(Math.max(length, 2));
                break;
            case CHINESE:
                captcha = new ChineseCaptcha(width, height);
                captcha.setLen(textLength);
                break;
            case CHINESE_GIF:
                captcha = new ChineseGifCaptcha(width, height);
                captcha.setLen(textLength);
                break;
            case GIF:
                captcha = new GifCaptcha(width, height);
                captcha.setLen(textLength);
                break;
            case SPEC:
                captcha = new SpecCaptcha(width, height);
                captcha.setLen(textLength);
                captcha.setCharType(Captcha.TYPE_ONLY_CHAR);
                break;
            default:
                throw new BadRequestException("验证码配置信息错误！正确配置查看 LoginCodeEnum ");
        }
        if(StringUtils.isNotBlank(fontName)){
            captcha.setFont(new Font(fontName, Font.PLAIN, fontSize));
        }
        return captcha;
    }

    static class FixedArithmeticCaptcha extends ArithmeticCaptcha {

        private static final SecureRandom SECURE_RANDOM = new SecureRandom();
        private static final int MIN_OPERAND = 10;
        private static final int OPERAND_BOUND = 90;

        public FixedArithmeticCaptcha(int width, int height) {
            super(width, height);
        }

        @Override
        protected char[] alphas() {
            // 使用两位数加减运算扩大答案空间（-89 ~ 198，共 288 个不同结果）
            int n1 = MIN_OPERAND + SECURE_RANDOM.nextInt(OPERAND_BOUND);
            int n2 = MIN_OPERAND + SECURE_RANDOM.nextInt(OPERAND_BOUND);
            boolean addition = SECURE_RANDOM.nextBoolean();
            int res = addition ? (n1 + n2) : (n1 - n2);
            char optChar = addition ? '+' : '-';

            this.setArithmeticString(String.format("%d%c%d=?", n1, optChar, n2));
            this.chars = String.valueOf(res);

            return chars.toCharArray();
        }
    }
}
