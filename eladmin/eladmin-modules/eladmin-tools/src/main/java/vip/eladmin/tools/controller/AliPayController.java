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

import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import vip.eladmin.common.annotation.rest.AnonymousAccess;
import vip.eladmin.common.annotation.Log;
import vip.eladmin.common.annotation.rest.AnonymousGetMapping;
import vip.eladmin.tools.model.req.TradeVo;
import vip.eladmin.tools.model.entity.AlipayConfig;
import vip.eladmin.tools.enums.AliPayStatusEnum;
import vip.eladmin.tools.utils.AlipayUtils;
import vip.eladmin.tools.service.AliPayService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import springfox.documentation.annotations.ApiIgnore;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;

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
@Api(tags = "工具：支付宝管理")
public class AliPayController {

    private final AlipayUtils alipayUtils;
    private final AliPayService alipayService;

    @GetMapping
    @ApiOperation("查询支付宝配置")
    @PreAuthorize("@el.check('alipay:manage')")
    public ResponseEntity<AlipayConfig> queryAliConfig() {
        AlipayConfig saved = alipayService.find();
        AlipayConfig view = new AlipayConfig();
        view.setId(saved.getId());
        view.setAppId(saved.getAppId());
        view.setPublicKey(saved.getPublicKey());
        view.setSignType(saved.getSignType());
        view.setGatewayUrl(saved.getGatewayUrl());
        view.setCharset(saved.getCharset());
        view.setNotifyUrl(saved.getNotifyUrl());
        view.setReturnUrl(saved.getReturnUrl());
        view.setFormat(saved.getFormat());
        view.setSysServiceProviderId(saved.getSysServiceProviderId());
        view.setPrivateKeyConfigured(saved.getPrivateKey() != null && !saved.getPrivateKey().trim().isEmpty());
        return new ResponseEntity<>(view, HttpStatus.OK);
    }

    @Log("配置支付宝")
    @ApiOperation("配置支付宝")
    @PutMapping
    @PreAuthorize("@el.check('alipay:manage')")
    public ResponseEntity<Object> updateAliPayConfig(@Validated @RequestBody AlipayConfig alipayConfig) {
        alipayService.config(alipayConfig);
        return new ResponseEntity<>(HttpStatus.OK);
    }

    @Log("支付宝PC网页支付")
    @ApiOperation("PC网页支付")
    @PostMapping(value = "/toPayAsPC")
    @PreAuthorize("@el.check('alipay:manage')")
    public ResponseEntity<String> toPayAsPc(@Validated @RequestBody TradeVo trade) throws Exception {
        AlipayConfig aliPay = alipayService.find();
        trade.setOutTradeNo(alipayUtils.getOrderCode());
        String payUrl = alipayService.toPayAsPc(aliPay, trade);
        return ResponseEntity.ok(payUrl);
    }

    @Log("支付宝手机网页支付")
    @ApiOperation("手机网页支付")
    @PostMapping(value = "/toPayAsWeb")
    @PreAuthorize("@el.check('alipay:manage')")
    public ResponseEntity<String> toPayAsWeb(@Validated @RequestBody TradeVo trade) throws Exception {
        AlipayConfig alipay = alipayService.find();
        trade.setOutTradeNo(alipayUtils.getOrderCode());
        String payUrl = alipayService.toPayAsWeb(alipay, trade);
        return ResponseEntity.ok(payUrl);
    }

    @ApiIgnore
    @AnonymousGetMapping("/return")
    @ApiOperation("支付之后跳转的链接")
    public ResponseEntity<String> returnPage(HttpServletRequest request, HttpServletResponse response) {
        AlipayConfig alipay = alipayService.find();
        response.setContentType("text/html;charset=" + alipay.getCharset());
        // 内容验签，防止黑客篡改参数
        if (alipayUtils.rsaCheck(request, alipay)) {
            String outTradeNo = decodeParam(request, "out_trade_no");
            String tradeNo = decodeParam(request, "trade_no");
            log.info("支付宝同步回调验签通过，商户订单号={}，第三方交易号={}", outTradeNo, tradeNo);
            return new ResponseEntity<>("payment successful", HttpStatus.OK);
        } else {
            return new ResponseEntity<>(HttpStatus.BAD_REQUEST);
        }
    }

    @ApiIgnore
    @RequestMapping("/notify")
    @AnonymousAccess
    @ApiOperation("支付异步通知(要公网访问)，接收异步通知，检查通知内容app_id、out_trade_no、total_amount是否与请求中的一致，根据trade_status进行后续业务处理")
    public ResponseEntity<String> notify(HttpServletRequest request) {
        AlipayConfig alipay = alipayService.find();
        // 内容验签，防止黑客篡改参数
        if (alipayUtils.rsaCheck(request, alipay)) {
            String tradeStatus = decodeParam(request, "trade_status");
            String outTradeNo = decodeParam(request, "out_trade_no");
            String tradeNo = decodeParam(request, "trade_no");
            String totalAmount = decodeParam(request, "total_amount");
            if (AliPayStatusEnum.SUCCESS.getValue().equals(tradeStatus)
                    || AliPayStatusEnum.FINISHED.getValue().equals(tradeStatus)) {
                log.info("支付宝异步通知验签通过，订单号={}，交易号={}，金额={}", outTradeNo, tradeNo, totalAmount);
            }
            return new ResponseEntity<>("success", HttpStatus.OK);
        }
        return new ResponseEntity<>("failure", HttpStatus.BAD_REQUEST);
    }

    /**
     * 安全解码支付宝回调参数，防止参数缺失触发空指针
     */
    private String decodeParam(HttpServletRequest request, String name) {
        String value = request.getParameter(name);
        if (value == null) {
            return "";
        }
        return new String(value.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);
    }
}
