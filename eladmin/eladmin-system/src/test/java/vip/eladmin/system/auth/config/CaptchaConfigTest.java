package vip.eladmin.system.auth.config;

import com.wf.captcha.SpecCaptcha;
import com.wf.captcha.base.Captcha;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link CaptchaConfig} 默认字符验证码与算术验证码答案空间单元测试
 */
class CaptchaConfigTest {

    @Test
    void defaultsToSpecCaptchaWithAtLeastFourCharacters() {
        CaptchaConfig config = new CaptchaConfig();
        for (int i = 0; i < 50; i++) {
            Captcha captcha = config.getCaptcha();
            assertTrue(captcha instanceof SpecCaptcha);
            String text = captcha.text();
            assertEquals(4, text.length());
            assertTrue(text.matches("[A-Za-z]{4}"), "spec 验证码应仅包含英文字母，实际：" + text);
        }
    }

    @Test
    void arithmeticCaptchaProducesWideAnswerSpace() {
        CaptchaConfig config = new CaptchaConfig();
        Set<String> answers = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            Captcha captcha = config.getCaptcha(LoginCodeEnum.ARITHMETIC);
            answers.add(captcha.text());
        }
        assertTrue(answers.size() > 150, "算术验证码答案空间应显著大于旧版 48 个，实际：" + answers.size());
    }
}
