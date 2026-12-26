/*
 *  Copyright 2019-2026 Zheng Jie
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
package vip.eladmin.system.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vip.eladmin.common.api.ConfigApi;
import vip.eladmin.common.constant.CacheKey;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.exception.EntityExistException;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.common.utils.ExcelUtil;
import vip.eladmin.common.utils.PageUtil;
import vip.eladmin.common.utils.QueryHelp;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.common.utils.StringUtils;
import vip.eladmin.common.utils.ValidationUtil;
import vip.eladmin.system.convert.SysConfigMapper;
import vip.eladmin.system.model.entity.SysConfig;
import vip.eladmin.system.model.query.SysConfigQueryCriteria;
import vip.eladmin.system.model.resp.SysConfigDto;
import vip.eladmin.system.model.resp.SysConfigExportVo;
import vip.eladmin.system.repository.SysConfigRepository;
import vip.eladmin.system.service.SysConfigService;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 系统参数配置服务实现
 *
 * @author Zheng Jie
 * @date 2026-12-11
 */
@Service
@RequiredArgsConstructor
public class SysConfigServiceImpl implements SysConfigService, ConfigApi {

    /**
     * 缓存空值哨兵，防止高频查询不存在的键名导致缓存穿透
     */
    private static final String NULL_CACHE_VALUE = "__ELADMIN_CONFIG_NULL__";

    private final SysConfigRepository sysConfigRepository;
    private final SysConfigMapper sysConfigMapper;
    private final RedisUtils redisUtils;

    @Override
    public PageResult<SysConfigDto> queryAll(SysConfigQueryCriteria criteria, Pageable pageable) {
        Page<SysConfig> page = sysConfigRepository.findAll(
                (root, query, cb) -> QueryHelp.getPredicate(root, criteria, cb), pageable);
        return PageUtil.toPage(page.map(sysConfigMapper::toDto).getContent(), page.getTotalElements());
    }

    @Override
    public List<SysConfigDto> queryAll(SysConfigQueryCriteria criteria) {
        Sort sort = Sort.by(
                Sort.Order.desc("builtIn"),
                Sort.Order.asc("configSort"),
                Sort.Order.asc("id")
        );
        List<SysConfig> list = sysConfigRepository.findAll(
                (root, query, cb) -> QueryHelp.getPredicate(root, criteria, cb), sort);
        return sysConfigMapper.toDto(list);
    }

    @Override
    public SysConfigDto findById(Long id) {
        SysConfig config = sysConfigRepository.findById(id).orElseGet(SysConfig::new);
        ValidationUtil.isNull(config.getId(), "参数配置", "id", id);
        return sysConfigMapper.toDto(config);
    }

    @Override
    public String getValue(String configKey) {
        if (StringUtils.isBlank(configKey)) {
            return null;
        }
        String key = configKey.trim();
        String cacheKey = CacheKey.CONFIG_KEY + key;
        String cached = redisUtils.get(cacheKey, String.class);
        if (cached != null) {
            return NULL_CACHE_VALUE.equals(cached) ? null : cached;
        }
        SysConfig config = sysConfigRepository.findByConfigKey(key);
        if (config == null || config.getConfigValue() == null) {
            redisUtils.set(cacheKey, NULL_CACHE_VALUE, 5, TimeUnit.MINUTES);
            return null;
        }
        redisUtils.set(cacheKey, config.getConfigValue(), 1, TimeUnit.DAYS);
        return config.getConfigValue();
    }

    @Override
    public String getValue(String configKey, String defaultValue) {
        String value = getValue(configKey);
        return StringUtils.isBlank(value) ? defaultValue : value;
    }

    @Override
    public boolean getBoolean(String configKey, boolean defaultValue) {
        String value = getValue(configKey);
        if (StringUtils.isBlank(value)) {
            return defaultValue;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if ("true".equals(normalized) || "1".equals(normalized) || "yes".equals(normalized)) {
            return true;
        }
        if ("false".equals(normalized) || "0".equals(normalized) || "no".equals(normalized)) {
            return false;
        }
        return defaultValue;
    }

    @Override
    public int getInt(String configKey, int defaultValue) {
        String value = getValue(configKey);
        if (StringUtils.isBlank(value)) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(SysConfig resources) {
        normalizeConfig(resources);
        if (sysConfigRepository.findByConfigKey(resources.getConfigKey()) != null) {
            throw new EntityExistException("参数键名 [" + resources.getConfigKey() + "] 已存在");
        }
        saveConfig(resources);
        redisUtils.set(CacheKey.CONFIG_KEY + resources.getConfigKey(), resources.getConfigValue(), 1, TimeUnit.DAYS);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(SysConfig resources) {
        SysConfig existing = sysConfigRepository.findById(resources.getId()).orElseGet(SysConfig::new);
        ValidationUtil.isNull(existing.getId(), "参数配置", "id", resources.getId());
        normalizeConfig(resources);
        if (Boolean.TRUE.equals(existing.getBuiltIn())) {
            if (!existing.getConfigKey().equals(resources.getConfigKey())) {
                throw new BadRequestException("系统内置参数不允许修改参数键名");
            }
            if (Boolean.FALSE.equals(resources.getBuiltIn())) {
                throw new BadRequestException("系统内置参数不允许取消内置标记");
            }
        }
        SysConfig sameKey = sysConfigRepository.findByConfigKey(resources.getConfigKey());
        if (sameKey != null && !sameKey.getId().equals(existing.getId())) {
            throw new EntityExistException("参数键名 [" + resources.getConfigKey() + "] 已存在");
        }
        String oldKey = existing.getConfigKey();
        existing.setName(resources.getName());
        existing.setConfigKey(resources.getConfigKey());
        existing.setConfigValue(resources.getConfigValue());
        existing.setBuiltIn(resources.getBuiltIn());
        existing.setConfigSort(resources.getConfigSort());
        existing.setRemark(resources.getRemark());
        saveConfig(existing);
        if (oldKey != null && !oldKey.equals(existing.getConfigKey())) {
            redisUtils.del(CacheKey.CONFIG_KEY + oldKey);
        }
        redisUtils.set(CacheKey.CONFIG_KEY + existing.getConfigKey(), existing.getConfigValue(), 1, TimeUnit.DAYS);
    }

    private void saveConfig(SysConfig resources) {
        try {
            sysConfigRepository.saveAndFlush(resources);
        } catch (DataIntegrityViolationException e) {
            Throwable cause = e.getMostSpecificCause();
            // MySQL 唯一索引冲突兜底，避免并发提交抛出原始 SQL 异常
            if (cause instanceof SQLException && ((SQLException) cause).getErrorCode() == 1062) {
                throw new BadRequestException("参数键名 [" + resources.getConfigKey() + "] 已存在");
            }
            throw e;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Set<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        List<SysConfig> targets = sysConfigRepository.findAllByIdIn(ids);
        for (SysConfig target : targets) {
            if (Boolean.TRUE.equals(target.getBuiltIn())) {
                throw new BadRequestException("系统内置参数 [" + target.getConfigKey() + "] 不允许删除");
            }
        }
        sysConfigRepository.deleteAllByIdIn(ids);
        for (SysConfig target : targets) {
            if (StringUtils.isNotBlank(target.getConfigKey())) {
                redisUtils.del(CacheKey.CONFIG_KEY + target.getConfigKey());
            }
        }
    }

    @Override
    public void refreshCache() {
        redisUtils.scanDel(CacheKey.CONFIG_KEY + "*");
        List<SysConfig> all = sysConfigRepository.findAll();
        for (SysConfig config : all) {
            if (config != null && StringUtils.isNotBlank(config.getConfigKey()) && config.getConfigValue() != null) {
                redisUtils.set(CacheKey.CONFIG_KEY + config.getConfigKey(), config.getConfigValue(), 1, TimeUnit.DAYS);
            }
        }
    }

    @Override
    public void download(List<SysConfigDto> configs, HttpServletResponse response) throws IOException {
        List<SysConfigExportVo> list = new ArrayList<>();
        for (SysConfigDto config : configs) {
            SysConfigExportVo vo = new SysConfigExportVo();
            vo.setName(config.getName());
            vo.setConfigKey(config.getConfigKey());
            vo.setConfigValue(config.getConfigValue());
            vo.setBuiltIn(Boolean.TRUE.equals(config.getBuiltIn()) ? "是" : "否");
            vo.setRemark(config.getRemark());
            vo.setCreateTime(config.getCreateTime());
            list.add(vo);
        }
        ExcelUtil.exportExcel(list, SysConfigExportVo.class, response);
    }

    private void normalizeConfig(SysConfig resources) {
        if (resources.getName() != null) {
            resources.setName(resources.getName().trim());
        }
        if (resources.getConfigKey() != null) {
            resources.setConfigKey(resources.getConfigKey().trim());
        }
        if (resources.getConfigValue() != null) {
            resources.setConfigValue(resources.getConfigValue().trim());
        }
        if (resources.getRemark() != null) {
            String trimmedRemark = resources.getRemark().trim();
            resources.setRemark(trimmedRemark.isEmpty() ? null : trimmedRemark);
        }
        if (resources.getBuiltIn() == null) {
            resources.setBuiltIn(Boolean.FALSE);
        }
        if (resources.getConfigSort() == null) {
            resources.setConfigSort(99);
        }
    }
}
