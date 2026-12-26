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
package vip.eladmin.tools.model.resp;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import vip.eladmin.common.utils.FileUtil;
import vip.eladmin.tools.model.entity.S3Storage;
import java.io.Serializable;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * S3 对象存储列表与上传响应视图对象
 *
 * @author Zheng Jie
 */
@Getter
@Setter
public class S3StorageVo implements Serializable {

    @Schema(description = "ID")
    private Long id;

    @Schema(description = "文件名称")
    private String name;

    @Schema(description = "存储桶")
    private String bucket;

    @Schema(description = "文件后缀")
    private String suffix;

    @Schema(description = "文件分类")
    private String type;

    @Schema(description = "文件大小（字节）")
    private Long size;

    @Schema(description = "文件大小（格式化）")
    private String sizeText;

    @Schema(description = "上传人")
    private String createBy;

    @Schema(description = "上传时间")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private Timestamp createTime;

    /**
     * 将实体转换为对外返回视图对象
     *
     * @param entity S3 存储实体
     * @return 视图对象
     */
    public static S3StorageVo from(S3Storage entity) {
        if (entity == null) {
            return null;
        }
        long safeSize = entity.getSize() != null && entity.getSize() > 0 ? entity.getSize() : 0L;
        S3StorageVo vo = new S3StorageVo();
        vo.setId(entity.getId());
        vo.setName(entity.getName());
        vo.setBucket(entity.getBucket());
        vo.setSuffix(entity.getSuffix());
        vo.setType(entity.getType());
        vo.setSize(safeSize);
        vo.setSizeText(FileUtil.getSize(safeSize));
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime());
        return vo;
    }

    /**
     * 批量转换实体列表
     *
     * @param entities S3 存储实体列表
     * @return 视图对象列表
     */
    public static List<S3StorageVo> fromList(List<S3Storage> entities) {
        if (entities == null || entities.isEmpty()) {
            return Collections.emptyList();
        }
        List<S3StorageVo> result = new ArrayList<>(entities.size());
        for (S3Storage entity : entities) {
            result.add(from(entity));
        }
        return result;
    }
}
