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
package vip.eladmin.system.repository;

import vip.eladmin.system.model.entity.DictDetail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Set;

/**
* @author Zheng Jie
* @date 2019-04-10
*/
public interface DictDetailRepository extends JpaRepository<DictDetail, Long>, JpaSpecificationExecutor<DictDetail> {

    /**
     * 根据字典名称查询并按排序号升序返回
     * @param name 字典编码
     * @return 字典详情列表
     */
    List<DictDetail> findByDictNameOrderByDictSortAscIdAsc(String name);

    /**
     * 按字典ID和字典值查询，用于唯一性校验
     * @param dictId 字典ID
     * @param value 字典值
     * @return 字典详情
     */
    DictDetail findByDictIdAndValue(Long dictId, String value);

    /**
     * 批量统计多个字典下的字典项数量（[dictId, detailCount]，用于字典列表轻量展示）
     *
     * @param dictIds 字典 ID 集合
     * @return 字典 ID 与字典项数量二元组列表
     */
    @Query("SELECT d.dict.id, COUNT(d.id) FROM DictDetail d WHERE d.dict.id IN ?1 GROUP BY d.dict.id")
    List<Object[]> countByDictIds(Set<Long> dictIds);

    /**
     * 按字典 ID 集合批量查询字典详情（导出用，预抓取所属字典避免 N+1）
     *
     * @param dictIds 字典 ID 集合
     * @return 排序后的字典详情列表
     */
    @Query("SELECT d FROM DictDetail d JOIN FETCH d.dict WHERE d.dict.id IN ?1 ORDER BY d.dict.id ASC, d.dictSort ASC, d.id ASC")
    List<DictDetail> findByDictIds(Set<Long> dictIds);
}
