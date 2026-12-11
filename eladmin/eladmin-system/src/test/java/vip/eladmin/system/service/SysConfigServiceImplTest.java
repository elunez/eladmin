package vip.eladmin.system.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vip.eladmin.common.constant.CacheKey;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.exception.EntityExistException;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.system.convert.SysConfigMapper;
import vip.eladmin.system.model.entity.SysConfig;
import vip.eladmin.system.repository.SysConfigRepository;
import vip.eladmin.system.service.impl.SysConfigServiceImpl;
import java.util.*;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * {@link SysConfigServiceImpl} 缓存读写、类型解析、内置保护与增删改单元测试
 */
@ExtendWith(MockitoExtension.class)
class SysConfigServiceImplTest {

    @Mock
    private SysConfigRepository sysConfigRepository;

    @Mock
    private SysConfigMapper sysConfigMapper;

    @Mock
    private RedisUtils redisUtils;

    private SysConfigServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new SysConfigServiceImpl(sysConfigRepository, sysConfigMapper, redisUtils);
    }

    @Test
    void getValueUsesCacheAndSentinelAgainstPenetration() {
        when(redisUtils.get(CacheKey.CONFIG_KEY + "sys.user.initPassword", String.class)).thenReturn("abc123");
        assertEquals("abc123", service.getValue("sys.user.initPassword"));
        verifyNoInteractions(sysConfigRepository);

        when(redisUtils.get(CacheKey.CONFIG_KEY + "missing.key", String.class)).thenReturn(null);
        when(sysConfigRepository.findByConfigKey("missing.key")).thenReturn(null);
        assertNull(service.getValue("missing.key"));
        assertEquals("fallback", service.getValue("missing.key", "fallback"));
        verify(redisUtils, times(2)).set(
                eq(CacheKey.CONFIG_KEY + "missing.key"),
                eq("__ELADMIN_CONFIG_NULL__"),
                eq(5L),
                eq(TimeUnit.MINUTES));

        when(redisUtils.get(CacheKey.CONFIG_KEY + "cached.missing", String.class)).thenReturn("__ELADMIN_CONFIG_NULL__");
        assertNull(service.getValue("cached.missing"));
    }

    @Test
    void getValueCachesAndReturnsEmptyStringDistinctFromNull() {
        SysConfig emptyValueConfig = buildConfig(6L, "站点备案号", "sys.site.caseNumber", "", true, null);
        when(redisUtils.get(CacheKey.CONFIG_KEY + "sys.site.caseNumber", String.class)).thenReturn(null);
        when(sysConfigRepository.findByConfigKey("sys.site.caseNumber")).thenReturn(emptyValueConfig);

        assertEquals("", service.getValue("sys.site.caseNumber"));
        verify(redisUtils).set(CacheKey.CONFIG_KEY + "sys.site.caseNumber", "", 1L, TimeUnit.DAYS);

        when(redisUtils.get(CacheKey.CONFIG_KEY + "sys.site.caseNumber", String.class)).thenReturn("");
        assertEquals("", service.getValue("sys.site.caseNumber"));
    }

    @Test
    void getBooleanAndIntSupportCommonFormatsWithFallback() {
        when(redisUtils.get(CacheKey.CONFIG_KEY + "flag.true", String.class)).thenReturn("YES");
        when(redisUtils.get(CacheKey.CONFIG_KEY + "flag.false", String.class)).thenReturn("0");
        when(redisUtils.get(CacheKey.CONFIG_KEY + "flag.invalid", String.class)).thenReturn("maybe");
        when(redisUtils.get(CacheKey.CONFIG_KEY + "num.ok", String.class)).thenReturn(" 30 ");
        when(redisUtils.get(CacheKey.CONFIG_KEY + "num.bad", String.class)).thenReturn("nan");

        assertTrue(service.getBoolean("flag.true", false));
        assertFalse(service.getBoolean("flag.false", true));
        assertTrue(service.getBoolean("flag.invalid", true));
        assertEquals(30, service.getInt("num.ok", 10));
        assertEquals(10, service.getInt("num.bad", 10));
    }

    @Test
    void createValidatesDuplicateKeyAndCachesNormalizedValue() {
        SysConfig dup = new SysConfig();
        dup.setConfigKey("sys.demo");
        when(sysConfigRepository.findByConfigKey("sys.demo")).thenReturn(dup);

        SysConfig req = buildConfig(null, " 示例参数 ", " sys.demo ", " val ", false, "  ");
        assertThrows(EntityExistException.class, () -> service.create(req));
        verify(sysConfigRepository, never()).saveAndFlush(any(SysConfig.class));

        SysConfig fresh = buildConfig(null, " 新参数 ", " sys.fresh ", " v1 ", null, "  ");
        fresh.setConfigSort(null);
        when(sysConfigRepository.findByConfigKey("sys.fresh")).thenReturn(null);
        service.create(fresh);

        assertEquals("新参数", fresh.getName());
        assertEquals("sys.fresh", fresh.getConfigKey());
        assertEquals("v1", fresh.getConfigValue());
        assertEquals(Boolean.FALSE, fresh.getBuiltIn());
        assertEquals(Integer.valueOf(99), fresh.getConfigSort());
        assertNull(fresh.getRemark());
        verify(sysConfigRepository).saveAndFlush(fresh);
        verify(redisUtils).set(CacheKey.CONFIG_KEY + "sys.fresh", "v1", 1L, TimeUnit.DAYS);
    }

    @Test
    void updateProtectsBuiltInKeyAndDeletesOldCacheWhenRenamed() {
        SysConfig builtInExisting = buildConfig(1L, "初始密码", "sys.user.initPassword", "123456", true, "desc");
        when(sysConfigRepository.findById(1L)).thenReturn(Optional.of(builtInExisting));

        SysConfig renameKeyReq = buildConfig(1L, "初始密码", "sys.user.other", "123456", true, "desc");
        assertThrows(BadRequestException.class, () -> service.update(renameKeyReq));

        SysConfig unsetBuiltInReq = buildConfig(1L, "初始密码", "sys.user.initPassword", "123456", false, "desc");
        assertThrows(BadRequestException.class, () -> service.update(unsetBuiltInReq));

        SysConfig customExisting = buildConfig(2L, "旧名", "custom.old", "v1", false, "r");
        when(sysConfigRepository.findById(2L)).thenReturn(Optional.of(customExisting));
        when(sysConfigRepository.findByConfigKey("custom.new")).thenReturn(null);

        SysConfig customUpdate = buildConfig(2L, "新名", "custom.new", "v2", false, null);
        customUpdate.setConfigSort(15);
        service.update(customUpdate);

        assertEquals(Integer.valueOf(15), customExisting.getConfigSort());
        verify(sysConfigRepository).saveAndFlush(customExisting);
        verify(redisUtils).del(CacheKey.CONFIG_KEY + "custom.old");
        verify(redisUtils).set(CacheKey.CONFIG_KEY + "custom.new", "v2", 1L, TimeUnit.DAYS);
    }

    @Test
    void deleteRejectsBuiltInAndClearsCustomCache() {
        SysConfig builtIn = buildConfig(1L, "内置", "sys.user.initPassword", "123456", true, null);
        when(sysConfigRepository.findAllByIdIn(Collections.singleton(1L))).thenReturn(Collections.singletonList(builtIn));
        assertThrows(BadRequestException.class, () -> service.delete(Collections.singleton(1L)));
        verify(sysConfigRepository, never()).deleteAllByIdIn(any());

        SysConfig custom = buildConfig(5L, "自定义", "biz.switch", "on", false, null);
        Set<Long> ids = new HashSet<>(Collections.singletonList(5L));
        when(sysConfigRepository.findAllByIdIn(ids)).thenReturn(Collections.singletonList(custom));
        service.delete(ids);

        verify(sysConfigRepository).deleteAllByIdIn(ids);
        verify(redisUtils).del(CacheKey.CONFIG_KEY + "biz.switch");
    }

    @Test
    void refreshCacheScansDeletesAndReloadsAllEntries() {
        SysConfig c1 = buildConfig(1L, "初始密码", "sys.user.initPassword", "888888", true, null);
        SysConfig c2 = buildConfig(2L, "验证码", "sys.account.captchaEnabled", "true", true, null);
        when(sysConfigRepository.findAll()).thenReturn(Arrays.asList(c1, c2));

        service.refreshCache();

        verify(redisUtils).scanDel(CacheKey.CONFIG_KEY + "*");
        verify(redisUtils).set(CacheKey.CONFIG_KEY + "sys.user.initPassword", "888888", 1L, TimeUnit.DAYS);
        verify(redisUtils).set(CacheKey.CONFIG_KEY + "sys.account.captchaEnabled", "true", 1L, TimeUnit.DAYS);
    }

    private SysConfig buildConfig(Long id, String name, String key, String value, Boolean builtIn, String remark) {
        SysConfig config = new SysConfig();
        config.setId(id);
        config.setName(name);
        config.setConfigKey(key);
        config.setConfigValue(value);
        config.setBuiltIn(builtIn);
        config.setRemark(remark);
        return config;
    }
}
