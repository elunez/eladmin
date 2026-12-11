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
package vip.eladmin.system.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import vip.eladmin.system.model.entity.SysConfig;
import java.util.List;
import java.util.Set;

/**
 * 系统参数配置 Repository
 *
 * @author Zheng Jie
 * @date 2026-12-11
 */
public interface SysConfigRepository extends JpaRepository<SysConfig, Long>, JpaSpecificationExecutor<SysConfig> {

    /**
     * 按参数键名查询唯一记录
     *
     * @param configKey 参数键名
     * @return 参数配置实体
     */
    SysConfig findByConfigKey(String configKey);

    /**
     * 按 ID 集合查询参数配置列表
     *
     * @param ids 参数 ID 集合
     * @return 参数配置列表
     */
    List<SysConfig> findAllByIdIn(Set<Long> ids);

    /**
     * 按 ID 集合批量删除参数配置
     *
     * @param ids 参数 ID 集合
     */
    void deleteAllByIdIn(Set<Long> ids);
}
