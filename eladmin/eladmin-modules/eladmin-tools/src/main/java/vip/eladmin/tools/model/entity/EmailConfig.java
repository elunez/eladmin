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
package vip.eladmin.tools.model.entity;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import java.io.Serializable;

/**
 * 邮件配置实体（tool_email_config 单行覆盖存储）
 *
 * @author Zheng Jie
 * @date 2018-12-26
 */
@Entity
@Data
@Table(name = "tool_email_config")
public class EmailConfig implements Serializable {

    @Id
    @Column(name = "config_id")
    @Schema(description = "ID", hidden = true)
    private Long id;

    @NotBlank
    @Schema(description = "邮件服务器SMTP地址")
    private String host;

    @NotBlank
    @Schema(description = "SMTP端口")
    private String port;

    @NotBlank
    @Schema(description = "发件人显示名称")
    private String user;

    @NotBlank
    @Schema(description = "SMTP密码或授权码")
    private String pass;

    @NotBlank
    @Column(name = "from_user")
    @Schema(description = "发件人邮箱")
    private String fromUser;

    @Column(name = "auth_user")
    @Schema(description = "SMTP登录账号，留空默认使用发件人邮箱")
    private String authUser;

    @Column(name = "security_type")
    @Schema(description = "加密方式（SSL/STARTTLS/NONE）")
    private String securityType = "SSL";
}
