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
package vip.eladmin.tools.model.entity;

import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vip.eladmin.common.base.BaseEntity;
import javax.persistence.*;
import java.io.Serializable;

/**
* @author Zheng Jie
* @date 2019-09-05
*/
@Getter
@Setter
@Entity
@Table(name="tool_local_storage")
@NoArgsConstructor
public class LocalStorage extends BaseEntity implements Serializable {

    @Id
    @Column(name = "storage_id")
    @ApiModelProperty(value = "ID", hidden = true)
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ApiModelProperty(value = "文件名称")
    private String name;

    @ApiModelProperty(value = "文件后缀")
    private String suffix;

    @ApiModelProperty(value = "文件分类")
    private String type;

    @Column(name = "mime_type")
    @ApiModelProperty(value = "文件MIME类型")
    private String mimeType;

    @ApiModelProperty(value = "文件大小（字节）")
    private Long size;

    @JsonIgnore
    @JSONField(serialize = false, deserialize = false)
    @ApiModelProperty(value = "相对存储路径", hidden = true)
    private String path;

    public LocalStorage(String name, String suffix, String type, String mimeType, Long size, String path) {
        this.name = name;
        this.suffix = suffix;
        this.type = type;
        this.mimeType = mimeType;
        this.size = size;
        this.path = path;
    }
}
