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
package vip.eladmin.tools.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Hidden;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import vip.eladmin.common.annotation.Log;
import vip.eladmin.common.annotation.rest.AnonymousGetMapping;
import vip.eladmin.common.annotation.rest.AnonymousPostMapping;
import vip.eladmin.tools.enums.AliPayStatusEnum;
import vip.eladmin.tools.model.entity.AlipayConfig;
import vip.eladmin.tools.model.req.AlipayConfigForm;
import vip.eladmin.tools.model.req.TradeVo;
import vip.eladmin.tools.service.AliPayService;
import vip.eladmin.tools.utils.AlipayUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 支付宝支付与配置管理控制器
 *
 * @author Zheng Jie
 * @date 2018-12-31
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/aliPay")
@Tag(name = "工具：支付宝管理")
public class AliPayController {

    private final AlipayUtils alipayUtils;
    private final AliPayService alipayService;

    @GetMapping
    @Operation(summary = "查询支付宝配置")
    @PreAuthorize("@el.check('alipay:manage')")
    public ResponseEntity<AlipayConfigForm> queryAliConfig() {
        return ResponseEntity.ok(AlipayConfigForm.from(alipayService.find()));
    }

    @Log("配置支付宝")
    @Operation(summary = "配置支付宝")
    @PutMapping
    @PreAuthorize("@el.check('alipay:manage')")
    public ResponseEntity<Object> updateAliPayConfig(@Validated @RequestBody AlipayConfigForm form) {
        AlipayConfig config = new AlipayConfig();
        config.setAppId(form.getAppId());
        config.setPrivateKey(form.getPrivateKey());
        config.setPublicKey(form.getPublicKey());
        config.setSignType(form.getSignType());
        config.setGatewayUrl(form.getGatewayUrl());
        config.setCharset(form.getCharset());
        config.setFormat(form.getFormat());
        config.setNotifyUrl(form.getNotifyUrl());
        config.setReturnUrl(form.getReturnUrl());
        config.setSysServiceProviderId(form.getSysServiceProviderId());
        alipayService.config(config);
        return new ResponseEntity<>(HttpStatus.OK);
    }

    @Log("支付宝PC网页支付")
    @Operation(summary = "PC网页支付")
    @PostMapping(value = "/toPayAsPC")
    @PreAuthorize("@el.check('alipay:manage')")
    public ResponseEntity<String> toPayAsPc(@Validated @RequestBody TradeVo trade) throws Exception {
        AlipayConfig aliPay = alipayService.find();
        trade.setOutTradeNo(alipayUtils.getOrderCode());
        String payUrl = alipayService.toPayAsPc(aliPay, trade);
        return ResponseEntity.ok(payUrl);
    }

    @Log("支付宝手机网页支付")
    @Operation(summary = "手机网页支付")
    @PostMapping(value = "/toPayAsWeb")
    @PreAuthorize("@el.check('alipay:manage')")
    public ResponseEntity<String> toPayAsWeb(@Validated @RequestBody TradeVo trade) throws Exception {
        AlipayConfig alipay = alipayService.find();
        trade.setOutTradeNo(alipayUtils.getOrderCode());
        String payUrl = alipayService.toPayAsWeb(alipay, trade);
        return ResponseEntity.ok(payUrl);
    }

    @Hidden
    @AnonymousGetMapping("/return")
    @Operation(summary = "支付之后跳转的链接")
    public ResponseEntity<String> returnPage(HttpServletRequest request, HttpServletResponse response) {
        AlipayConfig alipay = alipayService.find();
        if (alipay == null || alipay.getId() == null || !StringUtils.hasText(alipay.getPublicKey())) {
            return new ResponseEntity<>(HttpStatus.BAD_REQUEST);
        }
        String charset = StringUtils.hasText(alipay.getCharset()) ? alipay.getCharset() : "UTF-8";
        response.setContentType("text/html;charset=" + charset);
        // 内容验签并核对 app_id，防止篡改参数或跨应用回调伪造
        if (alipayUtils.rsaCheck(request, alipay) && matchesAppId(request, alipay, false)) {
            String outTradeNo = safeParam(request, "out_trade_no");
            String tradeNo = safeParam(request, "trade_no");
            log.info("支付宝同步回调验签通过，商户订单号={}，第三方交易号={}", outTradeNo, tradeNo);
            return new ResponseEntity<>("payment successful", HttpStatus.OK);
        }
        return new ResponseEntity<>(HttpStatus.BAD_REQUEST);
    }

    @Hidden
    @AnonymousPostMapping("/notify")
    @Operation(summary = "支付异步通知(要公网访问)，接收异步通知，检查通知内容app_id、out_trade_no、total_amount是否与请求中的一致，根据trade_status进行后续业务处理")
    public ResponseEntity<String> notify(HttpServletRequest request) {
        AlipayConfig alipay = alipayService.find();
        if (alipay == null || alipay.getId() == null || !StringUtils.hasText(alipay.getPublicKey())) {
            return new ResponseEntity<>("failure", HttpStatus.BAD_REQUEST);
        }
        // 内容验签并校验 app_id 一致性，防止伪造异步回调
        if (alipayUtils.rsaCheck(request, alipay) && matchesAppId(request, alipay, true)) {
            String tradeStatus = safeParam(request, "trade_status");
            String outTradeNo = safeParam(request, "out_trade_no");
            String tradeNo = safeParam(request, "trade_no");
            String totalAmount = safeParam(request, "total_amount");
            if (AliPayStatusEnum.SUCCESS.getValue().equals(tradeStatus)
                    || AliPayStatusEnum.FINISHED.getValue().equals(tradeStatus)) {
                log.info("支付宝异步通知验签通过，订单号={}，交易号={}，金额={}", outTradeNo, tradeNo, totalAmount);
            }
            return new ResponseEntity<>("success", HttpStatus.OK);
        }
        return new ResponseEntity<>("failure", HttpStatus.BAD_REQUEST);
    }

    private boolean matchesAppId(HttpServletRequest request, AlipayConfig alipay, boolean required) {
        String notifyAppId = request.getParameter("app_id");
        if (!StringUtils.hasText(notifyAppId)) {
            return !required;
        }
        return notifyAppId.trim().equals(alipay.getAppId());
    }

    private String safeParam(HttpServletRequest request, String name) {
        String value = request.getParameter(name);
        return value == null ? "" : value;
    }
}
