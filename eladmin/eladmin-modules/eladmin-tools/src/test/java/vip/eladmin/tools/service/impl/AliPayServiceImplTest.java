package vip.eladmin.tools.service.impl;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.tools.model.entity.AlipayConfig;
import vip.eladmin.tools.model.req.TradeVo;
import vip.eladmin.tools.repository.AliPayRepository;
import vip.eladmin.tools.utils.AlipayUtils;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Base64;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AliPayServiceImplTest {

    @Mock
    private AliPayRepository aliPayRepository;

    private AlipayCredentialCipher credentialCipher;
    private AliPayServiceImpl aliPayService;

    @BeforeEach
    void setUp() {
        byte[] key = new byte[16];
        Arrays.fill(key, (byte) 5);
        credentialCipher = new AlipayCredentialCipher(Base64.getEncoder().encodeToString(key));
        aliPayService = new AliPayServiceImpl(aliPayRepository, credentialCipher);
    }

    @Test
    void configRejectsNonHttpsGatewayAndInvalidUrls() {
        AlipayConfig emptyGateway = baseConfig();
        emptyGateway.setGatewayUrl("   ");
        assertThrows(BadRequestException.class, () -> aliPayService.config(emptyGateway));

        AlipayConfig httpGateway = baseConfig();
        httpGateway.setGatewayUrl("http://openapi-sandbox.dl.alipaydev.com/gateway.do");
        assertThrows(BadRequestException.class, () -> aliPayService.config(httpGateway));

        AlipayConfig badNotify = baseConfig();
        badNotify.setNotifyUrl("ftp://example.com/notify");
        assertThrows(BadRequestException.class, () -> aliPayService.config(badNotify));

        AlipayConfig badSign = baseConfig();
        badSign.setSignType("MD5");
        assertThrows(BadRequestException.class, () -> aliPayService.config(badSign));
    }

    @Test
    void configCleansPemKeysEncryptsAndAllowsOptionalServiceProviderId() {
        AlipayConfig firstSave = baseConfig();
        firstSave.setPrivateKey("-----BEGIN PRIVATE KEY-----\nMIIE\nTEST\n-----END PRIVATE KEY-----");
        firstSave.setPublicKey("-----BEGIN PUBLIC KEY-----\nMIIB\nPUB\n-----END PUBLIC KEY-----");
        firstSave.setSysServiceProviderId("   ");

        when(aliPayRepository.save(any(AlipayConfig.class))).thenAnswer(inv -> inv.getArgument(0));

        AlipayConfig saved = aliPayService.config(firstSave);
        assertEquals("MIIBPUB", saved.getPublicKey());
        assertEquals("MIIETEST", credentialCipher.decrypt(saved.getPrivateKey()));
        assertNull(saved.getSysServiceProviderId());
        assertEquals("RSA2", saved.getSignType());

        AlipayConfig updateWithoutKey = baseConfig();
        updateWithoutKey.setGatewayUrl(AliPayServiceImpl.PROD_GATEWAY_URL);
        updateWithoutKey.setPrivateKey("  ");
        when(aliPayRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(saved));

        AlipayConfig updated = aliPayService.config(updateWithoutKey);
        assertEquals(saved.getPrivateKey(), updated.getPrivateKey());
        assertEquals(AliPayServiceImpl.PROD_GATEWAY_URL, updated.getGatewayUrl());
    }

    @Test
    void buildBizContentIncludesExtendParamsOnlyWhenProviderIdPresent() {
        AlipayConfig config = baseConfig();
        config.setSysServiceProviderId(null);

        TradeVo trade = new TradeVo();
        trade.setOutTradeNo("202612120001");
        trade.setSubject("测试商品");
        trade.setBody("商品描述");

        JSONObject withoutPid = JSON.parseObject(
                aliPayService.buildBizContent(config, trade, "FAST_INSTANT_TRADE_PAY", new BigDecimal("10.00"))
        );
        assertFalse(withoutPid.containsKey("extend_params"));
        assertEquals("10.00", withoutPid.getString("total_amount"));

        config.setSysServiceProviderId("2088102176044281");
        JSONObject withPid = JSON.parseObject(
                aliPayService.buildBizContent(config, trade, "FAST_INSTANT_TRADE_PAY", new BigDecimal("10.00"))
        );
        assertEquals("2088102176044281", withPid.getJSONObject("extend_params").getString("sys_service_provider_id"));
    }

    @Test
    void parseAndValidateAmountEnforcesRangeAndScale() {
        assertEquals(new BigDecimal("0.01"), aliPayService.parseAndValidateAmount("0.01"));
        assertEquals(new BigDecimal("5000.00"), aliPayService.parseAndValidateAmount("5000"));
        assertEquals(new BigDecimal("5000.00"), aliPayService.parseAndValidateAmount("5000.00"));

        assertThrows(BadRequestException.class, () -> aliPayService.parseAndValidateAmount("0"));
        assertThrows(BadRequestException.class, () -> aliPayService.parseAndValidateAmount("-1"));
        assertThrows(BadRequestException.class, () -> aliPayService.parseAndValidateAmount("5000.01"));
        assertThrows(BadRequestException.class, () -> aliPayService.parseAndValidateAmount("1.234"));
        assertThrows(BadRequestException.class, () -> aliPayService.parseAndValidateAmount("abc"));
    }

    @Test
    void alipayUtilsHandlesOrderCodesAndEmptyCheckSafely() {
        AlipayUtils utils = new AlipayUtils();
        String c1 = utils.getOrderCode();
        String c2 = utils.getOrderCode();
        assertEquals(23, c1.length());
        assertNotEquals(c1, c2);
        assertFalse(utils.rsaCheck(new MockHttpServletRequest(), new AlipayConfig()));
        assertFalse(utils.rsaCheck(new MockHttpServletRequest(), baseConfig()));
    }

    private static AlipayConfig baseConfig() {
        AlipayConfig config = new AlipayConfig();
        config.setAppId("9021000123456789");
        config.setGatewayUrl(AliPayServiceImpl.SANDBOX_GATEWAY_URL);
        config.setNotifyUrl("https://example.com/api/aliPay/notify");
        config.setReturnUrl("https://example.com/api/aliPay/return");
        config.setPublicKey("MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAtest");
        config.setSignType("RSA2");
        return config;
    }
}
