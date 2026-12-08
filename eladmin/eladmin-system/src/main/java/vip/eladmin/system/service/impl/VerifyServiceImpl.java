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
package vip.eladmin.system.service.impl;

import cn.hutool.core.lang.Dict;
import cn.hutool.extra.template.Template;
import cn.hutool.extra.template.TemplateConfig;
import cn.hutool.extra.template.TemplateEngine;
import cn.hutool.extra.template.TemplateUtil;
import lombok.RequiredArgsConstructor;
import vip.eladmin.common.model.MailMessage;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.system.service.VerifyService;
import vip.eladmin.common.utils.RedisUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.security.SecureRandom;
import java.util.Collections;

/**
 * 邮箱验证码生成、缓存与校验服务实现
 *
 * @author Zheng Jie
 * @date 2018-12-26
 */
@Service
@RequiredArgsConstructor
public class VerifyServiceImpl implements VerifyService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final TemplateEngine TEMPLATE_ENGINE = TemplateUtil.createEngine(
            new TemplateConfig("template", TemplateConfig.ResourceMode.CLASSPATH));

    @Value("${code.expiration}")
    private Long expiration;
    private final RedisUtils redisUtils;

    @Override
    public MailMessage sendEmail(String email, String key) {
        String content;
        String redisKey = key + email;
        Template template = TEMPLATE_ENGINE.getTemplate("email.ftl");
        String oldCode = redisUtils.get(redisKey, String.class);
        if (oldCode == null) {
            String code = String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
            // 存入缓存
            if (!redisUtils.set(redisKey, code, expiration)) {
                throw new BadRequestException("服务异常，请联系网站负责人");
            }
            content = template.render(Dict.create().set("code", code));
        } else {
            // 存在有效验证码时复用原验证码重新发送
            content = template.render(Dict.create().set("code", oldCode));
        }
        return new MailMessage(Collections.singletonList(email), "ELADMIN后台管理系统", content);
    }

    @Override
    public void validated(String key, String code) {
        String value = redisUtils.get(key, String.class);
        if (value == null || code == null || !value.equals(code)) {
            throw new BadRequestException("无效验证码");
        }
        redisUtils.del(key);
    }
}
