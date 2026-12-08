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

import cn.hutool.extra.mail.Mail;
import cn.hutool.extra.mail.MailAccount;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import vip.eladmin.common.api.MailApi;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.model.MailMessage;
import vip.eladmin.tools.model.entity.EmailConfig;
import vip.eladmin.tools.model.req.EmailVo;
import vip.eladmin.tools.repository.EmailRepository;
import vip.eladmin.tools.service.EmailService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import java.util.Optional;

/**
 * @author Zheng Jie
 * @date 2018-12-26
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class EmailServiceImpl implements EmailService, MailApi {

    private final EmailRepository emailRepository;

    private final SmtpCredentialCipher credentialCipher;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EmailConfig config(EmailConfig emailConfig) {
        emailConfig.setId(1L);
        if (StringUtils.hasText(emailConfig.getPass())) {
            emailConfig.setPass(credentialCipher.encrypt(emailConfig.getPass()));
        } else {
            EmailConfig saved = emailRepository.findByIdForUpdate(1L).orElse(null);
            String stored = saved == null ? null : saved.getPass();
            // 只有当前密钥能解密的凭据才可以在留空时保留。
            credentialCipher.decrypt(stored);
            emailConfig.setPass(stored);
        }
        return emailRepository.save(emailConfig);
    }

    @Override
    public EmailConfig find() {
        Optional<EmailConfig> emailConfig = emailRepository.findById(1L);
        return emailConfig.orElseGet(EmailConfig::new);
    }

    @Override
    public void send(MailMessage message) {
        if (message == null) {
            throw new BadRequestException("邮件内容不能为空");
        }
        EmailVo emailVo = new EmailVo(message.getTos(), message.getSubject(), message.getContent());
        send(emailVo, find());
    }

    @Override
    public void send(EmailVo emailVo, EmailConfig emailConfig){
        if(emailConfig.getId() == null){
            throw new BadRequestException("请先配置，再操作");
        }
        String password = credentialCipher.decrypt(emailConfig.getPass());
        // 封装
        MailAccount account = new MailAccount();
        // 设置用户
        String user = emailConfig.getFromUser().split("@")[0];
        account.setUser(user);
        account.setHost(emailConfig.getHost());
        account.setPort(Integer.parseInt(emailConfig.getPort()));
        account.setAuth(true);
        account.setPass(password);
        account.setFrom(emailConfig.getUser()+"<"+emailConfig.getFromUser()+">");
        // ssl方式发送
        account.setSslEnable(true);
        // 使用STARTTLS安全连接
        account.setStarttlsEnable(true);
        // 仅启用安全的现代 TLS 协议版本
        account.setSslProtocols("TLSv1.2 TLSv1.3");
        String content = emailVo.getContent();
        // 发送
        try {
            int size = emailVo.getTos().size();
            Mail.create(account)
                    .setTos(emailVo.getTos().toArray(new String[size]))
                    .setTitle(emailVo.getSubject())
                    .setContent(content)
                    .setHtml(true)
                    //关闭session
                    .setUseGlobalSession(false)
                    .send();
        } catch (Exception e) {
            log.warn("SMTP 邮件发送失败，异常类型 {}", e.getClass().getSimpleName());
            throw new BadRequestException("发送邮件失败，请检查 SMTP 配置和服务器状态");
        }
    }
}
