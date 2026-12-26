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
package vip.eladmin.tools.utils;

import com.alipay.api.AlipayApiException;
import com.alipay.api.internal.util.AlipaySignature;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import vip.eladmin.tools.model.entity.AlipayConfig;
import jakarta.servlet.http.HttpServletRequest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

/**
 * 支付宝订单号生成与回调验签工具类
 *
 * @author zhengjie
 * @date 2018/09/30 14:04:35
 */
@Component
public class AlipayUtils {

    private static final DateTimeFormatter ORDER_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    /**
     * 生成高唯一性商户订单号（毫秒时间戳 + 6 位安全随机数）
     *
     * @return 商户订单号
     */
    public String getOrderCode() {
        return LocalDateTime.now().format(ORDER_TIME_FORMAT)
                + String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
    }

    /**
     * 校验支付宝回调请求签名
     *
     * @param request HttpServletRequest
     * @param alipay  支付宝配置
     * @return 验签是否通过
     */
    public boolean rsaCheck(HttpServletRequest request, AlipayConfig alipay) {
        if (request == null || alipay == null || !StringUtils.hasText(alipay.getPublicKey())) {
            return false;
        }
        Map<String, String> params = new HashMap<>(16);
        Map<String, String[]> requestParams = request.getParameterMap();
        if (requestParams == null || requestParams.isEmpty()) {
            return false;
        }
        for (Map.Entry<String, String[]> entry : requestParams.entrySet()) {
            String[] values = entry.getValue();
            params.put(entry.getKey(), values == null ? "" : String.join(",", values));
        }
        String charset = StringUtils.hasText(alipay.getCharset()) ? alipay.getCharset().trim() : "UTF-8";
        String signType = StringUtils.hasText(alipay.getSignType()) ? alipay.getSignType().trim() : "RSA2";
        try {
            return AlipaySignature.rsaCheckV1(params,
                    alipay.getPublicKey().trim(),
                    charset,
                    signType);
        } catch (AlipayApiException e) {
            return false;
        }
    }
}
