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
package vip.eladmin.system.service;

import org.springframework.data.domain.Pageable;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.system.model.entity.SysConfig;
import vip.eladmin.system.model.query.SysConfigQueryCriteria;
import vip.eladmin.system.model.resp.SysConfigDto;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Set;

/**
 * 系统参数配置服务接口
 *
 * @author Zheng Jie
 * @date 2026-12-11
 */
public interface SysConfigService {

    /**
     * 分页查询参数配置
     *
     * @param criteria 查询条件
     * @param pageable 分页与排序参数
     * @return 参数配置分页结果
     */
    PageResult<SysConfigDto> queryAll(SysConfigQueryCriteria criteria, Pageable pageable);

    /**
     * 查询全部匹配的参数配置
     *
     * @param criteria 查询条件
     * @return 参数配置 DTO 列表
     */
    List<SysConfigDto> queryAll(SysConfigQueryCriteria criteria);

    /**
     * 按 ID 查询参数配置
     *
     * @param id 参数 ID
     * @return 参数配置 DTO
     */
    SysConfigDto findById(Long id);

    /**
     * 新增参数配置
     *
     * @param resources 参数配置实体
     */
    void create(SysConfig resources);

    /**
     * 修改参数配置
     *
     * @param resources 参数配置实体
     */
    void update(SysConfig resources);

    /**
     * 批量删除参数配置（禁止删除系统内置参数）
     *
     * @param ids 参数 ID 集合
     */
    void delete(Set<Long> ids);

    /**
     * 清空并重建参数配置缓存
     */
    void refreshCache();

    /**
     * 导出参数配置数据
     *
     * @param configs 待导出参数列表
     * @param response HTTP 响应
     * @throws IOException IO 异常
     */
    void download(List<SysConfigDto> configs, HttpServletResponse response) throws IOException;
}
