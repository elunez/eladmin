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

import com.alipay.api.AlipayClient;
import com.alipay.api.DefaultAlipayClient;
import com.alipay.api.request.AlipayTradePagePayRequest;
import com.alipay.api.request.AlipayTradeWapPayRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.utils.JsonUtils;
import vip.eladmin.tools.model.entity.AlipayConfig;
import vip.eladmin.tools.model.req.TradeVo;
import vip.eladmin.tools.repository.AliPayRepository;
import vip.eladmin.tools.service.AliPayService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 支付宝配置与支付服务实现
 *
 * @author Zheng Jie
 * @date 2018-12-31
 */
@Service
@RequiredArgsConstructor
public class AliPayServiceImpl implements AliPayService {

    public static final String SANDBOX_GATEWAY_URL = "https://openapi-sandbox.dl.alipaydev.com/gateway.do";
    public static final String PROD_GATEWAY_URL = "https://openapi.alipay.com/gateway.do";

    private static final BigDecimal MAX_TEST_AMOUNT = new BigDecimal("5000");
    private static final Pattern PEM_BOUNDARY_PATTERN = Pattern.compile("-----(?:BEGIN|END)[^-]+-----");

    private final AliPayRepository alipayRepository;
    private final AlipayCredentialCipher credentialCipher;

    @Override
    public AlipayConfig find() {
        Optional<AlipayConfig> alipayConfig = alipayRepository.findById(1L);
        return alipayConfig.orElseGet(AlipayConfig::new);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AlipayConfig config(AlipayConfig alipayConfig) {
        if (alipayConfig == null) {
            throw new BadRequestException("支付宝配置不能为空");
        }
        String appId = trimToNull(alipayConfig.getAppId());
        if (appId == null) {
            throw new BadRequestException("应用 APPID 不能为空");
        }
        String gatewayUrl = validateGatewayUrl(alipayConfig.getGatewayUrl());
        String notifyUrl = validateCallbackUrl(alipayConfig.getNotifyUrl(), "异步通知地址");
        String returnUrl = validateCallbackUrl(alipayConfig.getReturnUrl(), "同步回调地址");
        String publicKey = normalizeKey(alipayConfig.getPublicKey());
        if (!StringUtils.hasText(publicKey)) {
            throw new BadRequestException("支付宝公钥不能为空");
        }
        String signType = normalizeSignType(alipayConfig.getSignType());
        String charset = StringUtils.hasText(alipayConfig.getCharset()) ? alipayConfig.getCharset().trim() : "UTF-8";
        String format = StringUtils.hasText(alipayConfig.getFormat()) ? alipayConfig.getFormat().trim() : "JSON";

        alipayConfig.setId(1L);
        alipayConfig.setAppId(appId);
        alipayConfig.setGatewayUrl(gatewayUrl);
        alipayConfig.setNotifyUrl(notifyUrl);
        alipayConfig.setReturnUrl(returnUrl);
        alipayConfig.setPublicKey(publicKey);
        alipayConfig.setSignType(signType);
        alipayConfig.setCharset(charset);
        alipayConfig.setFormat(format);
        alipayConfig.setSysServiceProviderId(trimToNull(alipayConfig.getSysServiceProviderId()));

        String rawPrivateKey = normalizeKey(alipayConfig.getPrivateKey());
        if (StringUtils.hasText(rawPrivateKey)) {
            alipayConfig.setPrivateKey(credentialCipher.encrypt(rawPrivateKey));
        } else {
            AlipayConfig saved = alipayRepository.findByIdForUpdate(1L).orElse(null);
            String stored = saved == null ? null : saved.getPrivateKey();
            // 只有当前密钥能解密的私钥才允许留空保留。
            credentialCipher.decrypt(stored);
            alipayConfig.setPrivateKey(stored);
        }
        return alipayRepository.save(alipayConfig);
    }

    @Override
    public String toPayAsPc(AlipayConfig alipay, TradeVo trade) throws Exception {
        AlipayClient alipayClient = buildClient(alipay);
        BigDecimal money = parseAndValidateAmount(trade == null ? null : trade.getTotalAmount());

        AlipayTradePagePayRequest request = new AlipayTradePagePayRequest();
        request.setReturnUrl(alipay.getReturnUrl());
        request.setNotifyUrl(alipay.getNotifyUrl());
        request.setBizContent(buildBizContent(alipay, trade, "FAST_INSTANT_TRADE_PAY", money));
        return alipayClient.pageExecute(request, "GET").getBody();
    }

    @Override
    public String toPayAsWeb(AlipayConfig alipay, TradeVo trade) throws Exception {
        AlipayClient alipayClient = buildClient(alipay);
        BigDecimal money = parseAndValidateAmount(trade == null ? null : trade.getTotalAmount());

        AlipayTradeWapPayRequest request = new AlipayTradeWapPayRequest();
        request.setReturnUrl(alipay.getReturnUrl());
        request.setNotifyUrl(alipay.getNotifyUrl());
        request.setBizContent(buildBizContent(alipay, trade, "QUICK_WAP_WAY", money));
        return alipayClient.pageExecute(request, "GET").getBody();
    }

    private AlipayClient buildClient(AlipayConfig alipay) {
        if (alipay == null || alipay.getId() == null) {
            throw new BadRequestException("请先添加相应配置，再操作");
        }
        validateGatewayUrl(alipay.getGatewayUrl());
        String privateKey = credentialCipher.decrypt(alipay.getPrivateKey());
        return new DefaultAlipayClient(
                alipay.getGatewayUrl(),
                alipay.getAppId(),
                privateKey,
                alipay.getFormat(),
                alipay.getCharset(),
                alipay.getPublicKey(),
                alipay.getSignType()
        );
    }

    BigDecimal parseAndValidateAmount(String totalAmount) {
        if (!StringUtils.hasText(totalAmount)) {
            throw new BadRequestException("支付金额格式不正确");
        }
        BigDecimal money;
        try {
            money = new BigDecimal(totalAmount.trim());
        } catch (Exception e) {
            throw new BadRequestException("支付金额格式不正确");
        }
        if (money.compareTo(BigDecimal.ZERO) <= 0 || money.compareTo(MAX_TEST_AMOUNT) > 0) {
            throw new BadRequestException("测试金额需大于 0 且不超过 5000");
        }
        if (money.stripTrailingZeros().scale() > 2) {
            throw new BadRequestException("支付金额最多保留两位小数");
        }
        return money.setScale(2, RoundingMode.UNNECESSARY);
    }

    String buildBizContent(AlipayConfig alipay, TradeVo trade, String productCode, BigDecimal money) {
        Map<String, Object> bizContent = new LinkedHashMap<>();
        bizContent.put("out_trade_no", trade.getOutTradeNo());
        bizContent.put("product_code", productCode);
        bizContent.put("total_amount", money.toPlainString());
        bizContent.put("subject", trade.getSubject());
        bizContent.put("body", trade.getBody());
        if (StringUtils.hasText(alipay.getSysServiceProviderId())) {
            Map<String, Object> extendParams = new LinkedHashMap<>();
            extendParams.put("sys_service_provider_id", alipay.getSysServiceProviderId().trim());
            bizContent.put("extend_params", extendParams);
        }
        return JsonUtils.toJson(bizContent);
    }

    static String normalizeKey(String key) {
        if (!StringUtils.hasText(key)) {
            return null;
        }
        String cleaned = PEM_BOUNDARY_PATTERN.matcher(key).replaceAll("")
                .replaceAll("\\s+", "");
        return StringUtils.hasText(cleaned) ? cleaned : null;
    }

    private static String validateGatewayUrl(String rawUrl) {
        String trimmed = trimToNull(rawUrl);
        if (trimmed == null) {
            throw new BadRequestException("支付宝网关地址不能为空");
        }
        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("支付宝网关地址格式不正确");
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || !StringUtils.hasText(uri.getHost())) {
            throw new BadRequestException("支付宝网关地址须使用 https:// 协议");
        }
        return trimmed;
    }

    private static String validateCallbackUrl(String rawUrl, String fieldName) {
        String trimmed = trimToNull(rawUrl);
        if (trimmed == null) {
            throw new BadRequestException(fieldName + "不能为空");
        }
        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException(fieldName + "格式不正确");
        }
        String scheme = uri.getScheme();
        if ((!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))
                || !StringUtils.hasText(uri.getHost())) {
            throw new BadRequestException(fieldName + "须使用 http:// 或 https:// 协议");
        }
        return trimmed;
    }

    private static String normalizeSignType(String signType) {
        if (!StringUtils.hasText(signType)) {
            return "RSA2";
        }
        String normalized = signType.trim().toUpperCase(Locale.ROOT);
        if (!"RSA2".equals(normalized) && !"RSA".equals(normalized)) {
            throw new BadRequestException("仅支持 RSA2 或 RSA 签名方式");
        }
        return normalized;
    }

    private static String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }
}
