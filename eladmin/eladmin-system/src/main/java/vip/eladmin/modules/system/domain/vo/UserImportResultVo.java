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
package vip.eladmin.modules.system.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 用户批量导入结果汇总对象
 *
 * @author Zheng Jie
 */
@Data
public class UserImportResultVo {

    /**
     * 有效解析总行数（不含表头与全空行）
     */
    private int totalCount;

    /**
     * 新增成功条数
     */
    private int createdCount;

    /**
     * 覆盖更新成功条数
     */
    private int updatedCount;

    /**
     * 失败条数
     */
    private int failureCount;

    /**
     * 逐行失败明细
     */
    private List<RowError> errors = new ArrayList<>();

    public void addError(int rowNum, String username, String reason) {
        this.failureCount++;
        this.errors.add(new RowError(rowNum, username, reason));
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RowError {

        /**
         * Excel 行号（表头为第 1 行，数据从第 2 行开始）
         */
        private int rowNum;

        /**
         * 对应行的用户名
         */
        private String username;

        /**
         * 失败原因说明
         */
        private String reason;
    }
}
