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

import cn.hutool.core.collection.CollectionUtil;
import lombok.RequiredArgsConstructor;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.exception.EntityExistException;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.system.model.entity.Dict;
import vip.eladmin.system.model.entity.DictDetail;
import vip.eladmin.system.model.resp.DictExportVo;
import vip.eladmin.system.model.resp.DictDetailDto;
import vip.eladmin.system.model.query.DictQueryCriteria;
import vip.eladmin.common.constant.CacheKey;
import vip.eladmin.common.utils.ExcelUtil;
import vip.eladmin.common.utils.PageUtil;
import vip.eladmin.common.utils.QueryHelp;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.common.utils.StringUtils;
import vip.eladmin.common.utils.ValidationUtil;
import vip.eladmin.system.repository.DictDetailRepository;
import vip.eladmin.system.repository.DictRepository;
import vip.eladmin.system.service.DictService;
import vip.eladmin.system.model.resp.DictDto;
import vip.eladmin.system.convert.DictDetailMapper;
import vip.eladmin.system.convert.DictMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

/**
* @author Zheng Jie
* @date 2019-04-10
*/
@Service
@RequiredArgsConstructor
public class DictServiceImpl implements DictService {

    private final DictRepository dictRepository;
    private final DictDetailRepository dictDetailRepository;
    private final DictMapper dictMapper;
    private final DictDetailMapper dictDetailMapper;
    private final RedisUtils redisUtils;

    @Override
    public PageResult<DictDto> queryAll(DictQueryCriteria dict, Pageable pageable){
        Page<Dict> page = dictRepository.findAll((root, query, cb) -> QueryHelp.getPredicate(root, dict, cb), pageable);
        List<DictDto> dtos = dictMapper.toDto(page.getContent());
        attachDetailCounts(dtos);
        return PageUtil.toPage(dtos, page.getTotalElements());
    }

    @Override
    public List<DictDto> queryAll(DictQueryCriteria dict) {
        List<Dict> list = dictRepository.findAll((root, query, cb) -> QueryHelp.getPredicate(root, dict, cb));
        return dictMapper.toDto(list);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(Dict resources) {
        String name = normalizeName(resources.getName());
        if (dictRepository.findByName(name) != null) {
            throw new EntityExistException("字典编码 [" + name + "] 已存在");
        }
        resources.setName(name);
        dictRepository.save(resources);
        delCacheByName(name);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Dict resources) {
        Dict dict = dictRepository.findById(resources.getId()).orElseGet(Dict::new);
        ValidationUtil.isNull(dict.getId(), "字典", "id", resources.getId());
        String oldName = dict.getName();
        String newName = normalizeName(resources.getName());
        Dict existing = dictRepository.findByName(newName);
        if (existing != null && !existing.getId().equals(dict.getId())) {
            throw new EntityExistException("字典编码 [" + newName + "] 已存在");
        }
        dict.setName(newName);
        dict.setDescription(resources.getDescription());
        dictRepository.save(dict);
        // 清理旧、新字典编码缓存，防止改名后旧缓存残留
        delCacheByName(oldName);
        if (!Objects.equals(oldName, newName)) {
            delCacheByName(newName);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Set<Long> ids) {
        // 清理缓存
        List<Dict> dicts = dictRepository.findByIdIn(ids);
        for (Dict dict : dicts) {
            delCaches(dict);
        }
        dictRepository.deleteByIdIn(ids);
    }

    @Override
    public void download(List<DictDto> dictDtos, HttpServletResponse response) throws IOException {
        if (CollectionUtil.isNotEmpty(dictDtos) && dictDtos.stream().anyMatch(d -> d.getDictDetails() == null)) {
            attachDictDetails(dictDtos);
        }
        List<DictExportVo> list = new ArrayList<>();
        for (DictDto dictDTO : dictDtos) {
            if (CollectionUtil.isNotEmpty(dictDTO.getDictDetails())) {
                for (DictDetailDto dictDetail : dictDTO.getDictDetails()) {
                    DictExportVo vo = new DictExportVo();
                    vo.setName(dictDTO.getName());
                    vo.setDescription(dictDTO.getDescription());
                    vo.setLabel(dictDetail.getLabel());
                    vo.setValue(dictDetail.getValue());
                    vo.setEnabled(Boolean.FALSE.equals(dictDetail.getEnabled()) ? "停用" : "启用");
                    vo.setCreateTime(dictDetail.getCreateTime());
                    list.add(vo);
                }
            } else {
                DictExportVo vo = new DictExportVo();
                vo.setName(dictDTO.getName());
                vo.setDescription(dictDTO.getDescription());
                vo.setCreateTime(dictDTO.getCreateTime());
                list.add(vo);
            }
        }
        ExcelUtil.exportExcel(list, DictExportVo.class, response);
    }

    /**
     * 批量统计字典列表每行对应的字典项数量（列表不回传字典明细，点击抽屉再分页加载）
     */
    private void attachDetailCounts(List<DictDto> dictDtos) {
        if (CollectionUtil.isEmpty(dictDtos)) {
            return;
        }
        Set<Long> dictIds = dictDtos.stream()
                .map(DictDto::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Integer> countMap = new HashMap<>();
        if (!dictIds.isEmpty()) {
            List<Object[]> rows = dictDetailRepository.countByDictIds(dictIds);
            if (rows != null) {
                for (Object[] row : rows) {
                    if (row != null && row.length >= 2) {
                        Long dictId = toLong(row[0]);
                        Integer count = toInt(row[1]);
                        if (dictId != null && count != null) {
                            countMap.put(dictId, count);
                        }
                    }
                }
            }
        }
        for (DictDto dto : dictDtos) {
            dto.setDictDetails(null);
            dto.setDetailCount(countMap.getOrDefault(dto.getId(), 0));
        }
    }

    /**
     * 按字典 ID 集合批量回填字典明细（供导出完整数据使用）
     */
    private void attachDictDetails(List<DictDto> dictDtos) {
        if (CollectionUtil.isEmpty(dictDtos)) {
            return;
        }
        Set<Long> dictIds = dictDtos.stream()
                .map(DictDto::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (dictIds.isEmpty()) {
            dictDtos.forEach(d -> d.setDictDetails(Collections.emptyList()));
            return;
        }
        List<DictDetail> details = dictDetailRepository.findByDictIds(dictIds);
        Map<Long, List<DictDetailDto>> grouped = new HashMap<>();
        if (details != null) {
            for (DictDetail detail : details) {
                if (detail == null || detail.getDict() == null || detail.getDict().getId() == null) {
                    continue;
                }
                grouped.computeIfAbsent(detail.getDict().getId(), k -> new ArrayList<>())
                        .add(dictDetailMapper.toDto(detail));
            }
        }
        for (DictDto dto : dictDtos) {
            dto.setDictDetails(grouped.getOrDefault(dto.getId(), Collections.emptyList()));
        }
    }

    private Long toLong(Object val) {
        if (val == null) {
            return null;
        }
        if (val instanceof Number) {
            return ((Number) val).longValue();
        }
        return Long.valueOf(val.toString());
    }

    private Integer toInt(Object val) {
        if (val == null) {
            return null;
        }
        if (val instanceof Number) {
            return ((Number) val).intValue();
        }
        return Integer.valueOf(val.toString());
    }

    private String normalizeName(String name) {
        if (StringUtils.isBlank(name)) {
            throw new BadRequestException("字典编码不能为空");
        }
        return name.trim();
    }

    public void delCaches(Dict dict){
        if (dict != null) {
            delCacheByName(dict.getName());
        }
    }

    private void delCacheByName(String name) {
        if (StringUtils.isNotBlank(name)) {
            redisUtils.del(CacheKey.DICT_NAME + name);
        }
    }
}
