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

import com.alibaba.fastjson2.annotation.JSONField;
import lombok.Getter;
import lombok.Setter;
import vip.eladmin.tools.model.entity.EmailConfig;
import javax.validation.constraints.NotBlank;

/**
 * 邮件配置脱敏表单 DTO（防止向前端回显加密或明文 SMTP 密码）
 */
@Getter
@Setter
public class EmailConfigForm {

    @NotBlank
    private String host;

    @NotBlank
    private String port;

    @NotBlank
    private String user;

    @JSONField(serialize = false)
    private String pass;

    @NotBlank
    private String fromUser;

    /**
     * 从邮件配置实体转换为不含密码字段的表单对象
     */
    public static EmailConfigForm from(EmailConfig config) {
        EmailConfigForm form = new EmailConfigForm();
        form.setHost(config.getHost());
        form.setPort(config.getPort());
        form.setUser(config.getUser());
        form.setFromUser(config.getFromUser());
        return form;
    }
}
