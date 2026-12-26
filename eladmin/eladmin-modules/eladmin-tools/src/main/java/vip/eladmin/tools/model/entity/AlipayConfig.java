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
 * 支付宝配置实体
 *
 * @author Zheng Jie
 * @date 2018-12-31
 */
@Data
@Entity
@Table(name = "tool_alipay_config")
public class AlipayConfig implements Serializable {

    @Id
    @Column(name = "config_id")
    @Schema(description = "ID", hidden = true)
    private Long id;

    @NotBlank
    @Schema(description = "应用ID")
    private String appId;

    // 密文私钥仅在持久化实体与服务端内部流转，接口脱敏由 AlipayConfigForm 保证
    @Schema(description = "应用私钥")
    private String privateKey;

    @NotBlank
    @Schema(description = "支付宝公钥")
    private String publicKey;

    @Schema(description = "签名方式")
    private String signType = "RSA2";

    @Column(name = "gateway_url")
    @Schema(description = "支付宝网关地址")
    private String gatewayUrl = "https://openapi-sandbox.dl.alipaydev.com/gateway.do";

    @Schema(description = "编码", hidden = true)
    private String charset = "UTF-8";

    @NotBlank
    @Schema(description = "异步通知地址")
    private String notifyUrl;

    @NotBlank
    @Schema(description = "同步回调地址")
    private String returnUrl;

    @Schema(description = "类型")
    private String format = "JSON";

    @Schema(description = "系统商编号（ISV服务商返佣PID，选填）")
    private String sysServiceProviderId;

}
