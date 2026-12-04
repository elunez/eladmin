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
package me.zhengjie.domain.dto;

import com.alibaba.fastjson2.annotation.JSONField;
import lombok.Getter;
import lombok.Setter;
import me.zhengjie.domain.EmailConfig;

import javax.validation.constraints.NotBlank;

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

    public static EmailConfigForm from(EmailConfig config) {
        EmailConfigForm form = new EmailConfigForm();
        form.setHost(config.getHost());
        form.setPort(config.getPort());
        form.setUser(config.getUser());
        form.setFromUser(config.getFromUser());
        return form;
    }
}
