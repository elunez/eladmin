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
package vip.eladmin.tools.model.req;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;
import org.springframework.util.StringUtils;
import vip.eladmin.tools.model.entity.EmailConfig;
import vip.eladmin.tools.service.impl.EmailServiceImpl;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * 邮件配置脱敏表单 DTO（防止向前端回显加密或明文 SMTP 密码）
 */
@Getter
@Setter
public class EmailConfigForm {

    @NotBlank(message = "SMTP地址不能为空")
    private String host;

    @NotBlank(message = "SMTP端口不能为空")
    private String port;

    @NotBlank(message = "发件人显示名称不能为空")
    private String user;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String pass;

    private Boolean passConfigured;

    @NotBlank(message = "发件人邮箱不能为空")
    @Email(message = "发件人邮箱格式不正确")
    private String fromUser;

    private String authUser;

    private String securityType;

    /**
     * 从邮件配置实体转换为不含密码字段的表单对象
     *
     * @param config 邮件配置实体
     * @return 脱敏后的表单对象
     */
    public static EmailConfigForm from(EmailConfig config) {
        EmailConfigForm form = new EmailConfigForm();
        if (config == null) {
            form.setPassConfigured(Boolean.FALSE);
            form.setSecurityType(EmailServiceImpl.SECURITY_SSL);
            return form;
        }
        form.setHost(config.getHost());
        form.setPort(config.getPort());
        form.setUser(config.getUser());
        form.setFromUser(config.getFromUser());
        form.setAuthUser(config.getAuthUser());
        form.setSecurityType(EmailServiceImpl.resolveSecurityType(config.getSecurityType(), config.getPort()));
        form.setPassConfigured(StringUtils.hasText(config.getPass()));
        return form;
    }
}
