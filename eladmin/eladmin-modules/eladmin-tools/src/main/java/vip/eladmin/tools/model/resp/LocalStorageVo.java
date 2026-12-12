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
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;
import vip.eladmin.common.utils.FileUtil;
import vip.eladmin.common.utils.StringUtils;
import vip.eladmin.tools.model.entity.LocalStorage;
import java.io.Serializable;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 本地存储列表与上传响应视图对象
 *
 * @author Zheng Jie
 */
@Getter
@Setter
public class LocalStorageVo implements Serializable {

    @ApiModelProperty(value = "ID")
    private Long id;

    @ApiModelProperty(value = "文件名称")
    private String name;

    @ApiModelProperty(value = "文件后缀")
    private String suffix;

    @ApiModelProperty(value = "文件分类")
    private String type;

    @ApiModelProperty(value = "文件大小（字节）")
    private Long size;

    @ApiModelProperty(value = "文件大小（格式化）")
    private String sizeText;

    @ApiModelProperty(value = "相对访问路径")
    private String url;

    @ApiModelProperty(value = "上传人")
    private String createBy;

    @ApiModelProperty(value = "上传时间")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private Timestamp createTime;

    /**
     * 将实体转换为对外返回视图对象
     *
     * @param entity 本地存储实体
     * @return 视图对象
     */
    public static LocalStorageVo from(LocalStorage entity) {
        if (entity == null) {
            return null;
        }
        long safeSize = entity.getSize() != null && entity.getSize() > 0 ? entity.getSize() : 0L;
        LocalStorageVo vo = new LocalStorageVo();
        vo.setId(entity.getId());
        vo.setName(entity.getName());
        vo.setSuffix(entity.getSuffix());
        vo.setType(entity.getType());
        vo.setSize(safeSize);
        vo.setSizeText(FileUtil.getSize(safeSize));
        vo.setUrl(buildAccessUrl(entity.getPath()));
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime());
        return vo;
    }

    /**
     * 批量转换实体列表
     *
     * @param entities 本地存储实体列表
     * @return 视图对象列表
     */
    public static List<LocalStorageVo> fromList(List<LocalStorage> entities) {
        if (entities == null || entities.isEmpty()) {
            return Collections.emptyList();
        }
        List<LocalStorageVo> result = new ArrayList<>(entities.size());
        for (LocalStorage entity : entities) {
            result.add(from(entity));
        }
        return result;
    }

    private static String buildAccessUrl(String path) {
        if (StringUtils.isBlank(path)) {
            return "";
        }
        String normalized = path.trim().replace('\\', '/');
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        if (normalized.isEmpty()) {
            return "";
        }
        return normalized.startsWith("file/") ? "/" + normalized : "/file/" + normalized;
    }
}
