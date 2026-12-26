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
import vip.eladmin.tools.model.entity.AlipayConfig;
import vip.eladmin.tools.service.impl.AliPayServiceImpl;
import jakarta.validation.constraints.NotBlank;

/**
 * 支付宝配置脱敏表单 DTO（防止向前端或审计日志泄露应用私钥）
 */
@Getter
@Setter
public class AlipayConfigForm {

    @NotBlank(message = "应用 APPID 不能为空")
    private String appId;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String privateKey;

    private Boolean privateKeyConfigured;

    @NotBlank(message = "支付宝公钥不能为空")
    private String publicKey;

    private String signType;

    @NotBlank(message = "支付宝网关地址不能为空")
    private String gatewayUrl;

    private String charset;

    private String format;

    @NotBlank(message = "异步通知地址不能为空")
    private String notifyUrl;

    @NotBlank(message = "同步回调地址不能为空")
    private String returnUrl;

    private String sysServiceProviderId;

    /**
     * 从支付宝配置实体转换为不含私钥字段的表单对象
     *
     * @param config 支付宝配置实体
     * @return 脱敏后的表单对象
     */
    public static AlipayConfigForm from(AlipayConfig config) {
        AlipayConfigForm form = new AlipayConfigForm();
        if (config == null) {
            form.setPrivateKeyConfigured(Boolean.FALSE);
            form.setGatewayUrl(AliPayServiceImpl.SANDBOX_GATEWAY_URL);
            form.setSignType("RSA2");
            form.setCharset("UTF-8");
            form.setFormat("JSON");
            return form;
        }
        form.setAppId(config.getAppId());
        form.setPublicKey(config.getPublicKey());
        form.setSignType(StringUtils.hasText(config.getSignType()) ? config.getSignType() : "RSA2");
        form.setGatewayUrl(StringUtils.hasText(config.getGatewayUrl())
                ? config.getGatewayUrl()
                : AliPayServiceImpl.SANDBOX_GATEWAY_URL);
        form.setCharset(StringUtils.hasText(config.getCharset()) ? config.getCharset() : "UTF-8");
        form.setFormat(StringUtils.hasText(config.getFormat()) ? config.getFormat() : "JSON");
        form.setNotifyUrl(config.getNotifyUrl());
        form.setReturnUrl(config.getReturnUrl());
        form.setSysServiceProviderId(config.getSysServiceProviderId());
        form.setPrivateKeyConfigured(StringUtils.hasText(config.getPrivateKey()));
        return form;
    }
}
