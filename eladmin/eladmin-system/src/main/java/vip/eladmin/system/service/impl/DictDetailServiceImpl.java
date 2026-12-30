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
package vip.eladmin.system.service.impl;

import cn.hutool.core.collection.CollUtil;
import lombok.RequiredArgsConstructor;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.exception.EntityExistException;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.system.model.entity.Dict;
import vip.eladmin.system.model.entity.DictDetail;
import vip.eladmin.system.repository.DictRepository;
import vip.eladmin.system.model.query.DictDetailQueryCriteria;
import vip.eladmin.common.constant.CacheKey;
import vip.eladmin.common.utils.PageUtil;
import vip.eladmin.common.utils.QueryHelp;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.common.utils.StringUtils;
import vip.eladmin.common.utils.ValidationUtil;
import vip.eladmin.system.repository.DictDetailRepository;
import vip.eladmin.system.service.DictDetailService;
import vip.eladmin.system.model.resp.DictDetailDto;
import vip.eladmin.system.convert.DictDetailMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
* @author Zheng Jie
* @date 2019-04-10
*/
@Service
@RequiredArgsConstructor
public class DictDetailServiceImpl implements DictDetailService {

    private static final Set<String> ALLOWED_TAG_TYPES = new HashSet<>(
            Arrays.asList("primary", "success", "warning", "danger", "info"));

    private final DictRepository dictRepository;
    private final DictDetailRepository dictDetailRepository;
    private final DictDetailMapper dictDetailMapper;
    private final RedisUtils redisUtils;

    @Override
    public PageResult<DictDetailDto> queryAll(DictDetailQueryCriteria criteria, Pageable pageable) {
        Page<DictDetail> page = dictDetailRepository.findAll((root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root,criteria,criteriaBuilder),pageable);
        return PageUtil.toPage(page.map(dictDetailMapper::toDto));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(DictDetail resources) {
        if (resources.getDict() == null || resources.getDict().getId() == null) {
            throw new BadRequestException("所属字典不能为空");
        }
        Dict dict = dictRepository.findById(resources.getDict().getId()).orElseGet(Dict::new);
        ValidationUtil.isNull(dict.getId(), "字典", "id", resources.getDict().getId());

        String label = normalizeRequired(resources.getLabel(), "字典标签不能为空");
        String value = normalizeRequired(resources.getValue(), "字典值不能为空");
        if (dictDetailRepository.findByDictIdAndValue(dict.getId(), value) != null) {
            throw new EntityExistException("字典值 [" + value + "] 已存在");
        }

        resources.setDict(dict);
        resources.setLabel(label);
        resources.setValue(value);
        resources.setTagType(normalizeTagType(resources.getTagType()));
        if (resources.getDictSort() == null) {
            resources.setDictSort(999);
        }
        if (resources.getEnabled() == null) {
            resources.setEnabled(Boolean.TRUE);
        }
        dictDetailRepository.save(resources);
        // 清理缓存
        delCacheByDictName(dict.getName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(DictDetail resources) {
        DictDetail dictDetail = dictDetailRepository.findById(resources.getId()).orElseGet(DictDetail::new);
        ValidationUtil.isNull(dictDetail.getId(), "字典详情", "id", resources.getId());
        Dict dict = dictDetail.getDict();
        if (dict == null || dict.getId() == null) {
            throw new BadRequestException("所属字典不存在");
        }

        String label = normalizeRequired(resources.getLabel(), "字典标签不能为空");
        String value = normalizeRequired(resources.getValue(), "字典值不能为空");
        DictDetail existing = dictDetailRepository.findByDictIdAndValue(dict.getId(), value);
        if (existing != null && !existing.getId().equals(dictDetail.getId())) {
            throw new EntityExistException("字典值 [" + value + "] 已存在");
        }

        dictDetail.setLabel(label);
        dictDetail.setValue(value);
        dictDetail.setTagType(normalizeTagType(resources.getTagType()));
        if (resources.getDictSort() != null) {
            dictDetail.setDictSort(resources.getDictSort());
        }
        if (resources.getEnabled() != null) {
            dictDetail.setEnabled(resources.getEnabled());
        }
        dictDetailRepository.save(dictDetail);
        // 清理缓存
        delCacheByDictName(dict.getName());
    }

    @Override
    public List<DictDetailDto> getDictByName(String name) {
        String key = CacheKey.DICT_NAME + name;
        List<DictDetailDto> dictDetails = redisUtils.getList(key, DictDetailDto.class);
        if (CollUtil.isEmpty(dictDetails)) {
            dictDetails = dictDetailMapper.toDto(dictDetailRepository.findByDictNameOrderByDictSortAscIdAsc(name));
            redisUtils.set(key, dictDetails, 1, TimeUnit.DAYS);
        }
        return dictDetails;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        DictDetail dictDetail = dictDetailRepository.findById(id).orElse(null);
        if (dictDetail == null) {
            return;
        }
        // 清理缓存
        delCaches(dictDetail);
        dictDetailRepository.deleteById(id);
    }

    private String normalizeRequired(String text, String message) {
        if (StringUtils.isBlank(text)) {
            throw new BadRequestException(message);
        }
        return text.trim();
    }

    private String normalizeTagType(String tagType) {
        if (StringUtils.isBlank(tagType)) {
            return null;
        }
        String normalized = tagType.trim().toLowerCase(Locale.ROOT);
        if (!ALLOWED_TAG_TYPES.contains(normalized)) {
            throw new BadRequestException("不支持的标签样式：" + tagType);
        }
        return normalized;
    }

    public void delCaches(DictDetail dictDetail){
        if (dictDetail == null || dictDetail.getDict() == null || dictDetail.getDict().getId() == null) {
            return;
        }
        Dict dict = dictRepository.findById(dictDetail.getDict().getId()).orElse(null);
        if (dict != null) {
            delCacheByDictName(dict.getName());
        }
    }

    private void delCacheByDictName(String dictName) {
        if (StringUtils.isNotBlank(dictName)) {
            redisUtils.del(CacheKey.DICT_NAME + dictName);
        }
    }
}
