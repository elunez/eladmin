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

import com.alibaba.fastjson2.JSONObject;
import com.alipay.api.AlipayClient;
import com.alipay.api.DefaultAlipayClient;
import com.alipay.api.request.AlipayTradePagePayRequest;
import com.alipay.api.request.AlipayTradeWapPayRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import vip.eladmin.tools.model.req.TradeVo;
import vip.eladmin.tools.model.entity.AlipayConfig;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.tools.repository.AliPayRepository;
import vip.eladmin.tools.service.AliPayService;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.Optional;

/**
 * 支付宝配置与支付服务实现
 *
 * @author Zheng Jie
 * @date 2018-12-31
 */
@Service
@RequiredArgsConstructor
@CacheConfig(cacheNames = "aliPay")
public class AliPayServiceImpl implements AliPayService {

    private static final BigDecimal MAX_TEST_AMOUNT = new BigDecimal("5000");

    private final AliPayRepository alipayRepository;

    @Override
    @Cacheable(key = "'config'")
    public AlipayConfig find() {
        Optional<AlipayConfig> alipayConfig = alipayRepository.findById(1L);
        return alipayConfig.orElseGet(AlipayConfig::new);
    }

    @Override
    @CachePut(key = "'config'")
    @Transactional(rollbackFor = Exception.class)
    public AlipayConfig config(AlipayConfig alipayConfig) {
        alipayConfig.setId(1L);
        if (!StringUtils.hasText(alipayConfig.getPrivateKey())) {
            AlipayConfig saved = alipayRepository.findById(1L).orElse(null);
            if (saved == null || !StringUtils.hasText(saved.getPrivateKey())) {
                throw new BadRequestException("商户私钥不能为空");
            }
            alipayConfig.setPrivateKey(saved.getPrivateKey());
        }
        return alipayRepository.save(alipayConfig);
    }

    @Override
    public String toPayAsPc(AlipayConfig alipay, TradeVo trade) throws Exception {
        if (alipay.getId() == null) {
            throw new BadRequestException("请先添加相应配置，再操作");
        }
        BigDecimal money = parseAndValidateAmount(trade.getTotalAmount());
        AlipayClient alipayClient = new DefaultAlipayClient(alipay.getGatewayUrl(), alipay.getAppId(), alipay.getPrivateKey(), alipay.getFormat(), alipay.getCharset(), alipay.getPublicKey(), alipay.getSignType());

        // 创建电脑网页支付请求
        AlipayTradePagePayRequest request = new AlipayTradePagePayRequest();
        request.setReturnUrl(alipay.getReturnUrl());
        request.setNotifyUrl(alipay.getNotifyUrl());
        request.setBizContent(buildBizContent(alipay, trade, "FAST_INSTANT_TRADE_PAY", money));
        return alipayClient.pageExecute(request, "GET").getBody();
    }

    @Override
    public String toPayAsWeb(AlipayConfig alipay, TradeVo trade) throws Exception {
        if (alipay.getId() == null) {
            throw new BadRequestException("请先添加相应配置，再操作");
        }
        BigDecimal money = parseAndValidateAmount(trade.getTotalAmount());
        AlipayClient alipayClient = new DefaultAlipayClient(alipay.getGatewayUrl(), alipay.getAppId(), alipay.getPrivateKey(), alipay.getFormat(), alipay.getCharset(), alipay.getPublicKey(), alipay.getSignType());

        // 创建手机网页支付请求
        AlipayTradeWapPayRequest request = new AlipayTradeWapPayRequest();
        request.setReturnUrl(alipay.getReturnUrl());
        request.setNotifyUrl(alipay.getNotifyUrl());
        request.setBizContent(buildBizContent(alipay, trade, "QUICK_WAP_WAY", money));
        return alipayClient.pageExecute(request, "GET").getBody();
    }

    /**
     * 校验支付金额格式与上限
     */
    private BigDecimal parseAndValidateAmount(String totalAmount) {
        BigDecimal money;
        try {
            money = new BigDecimal(totalAmount);
        } catch (Exception e) {
            throw new BadRequestException("支付金额格式不正确");
        }
        if (money.compareTo(BigDecimal.ZERO) <= 0 || money.compareTo(MAX_TEST_AMOUNT) >= 0) {
            throw new BadRequestException("测试金额需大于 0 且小于 5000");
        }
        return money;
    }

    /**
     * 使用 JSONObject 构造支付宝 bizContent，避免字符串拼接导致 JSON 注入
     */
    private String buildBizContent(AlipayConfig alipay, TradeVo trade, String productCode, BigDecimal money) {
        JSONObject extendParams = new JSONObject();
        extendParams.put("sys_service_provider_id", alipay.getSysServiceProviderId());

        JSONObject bizContent = new JSONObject();
        bizContent.put("out_trade_no", trade.getOutTradeNo());
        bizContent.put("product_code", productCode);
        bizContent.put("total_amount", money.toPlainString());
        bizContent.put("subject", trade.getSubject());
        bizContent.put("body", trade.getBody());
        bizContent.put("extend_params", extendParams);
        return bizContent.toJSONString();
    }
}
