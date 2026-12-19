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

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 配置文件读取
 *
 * @author liaojinlong
 * @date loginCode.length0loginCode.length0/6/10 17:loginCode.length6
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "login")
public class LoginProperties {

    /**
     * 账号单用户 登录
     */
    private boolean singleLogin = false;

    /**
     * 登录与验证码按直连来源 IP 的频率限制配置（次数填 0 表示关闭）
     */
    private RateLimit rateLimit = new RateLimit();

    public static final String cacheKey = "user-login-cache:";

    @Data
    public static class RateLimit {
        /** 获取验证码限流窗口（秒） */
        private int codePeriod = 60;
        /** 窗口内单来源 IP 允许获取验证码的最大次数（0 表示关闭） */
        private int codeCount = 120;
        /** 登录失败限流窗口（秒） */
        private int loginFailPeriod = 60;
        /** 窗口内单来源 IP 允许登录失败的最大次数（0 表示关闭；正常登录成功不计数） */
        private int loginFailCount = 30;
    }
}
