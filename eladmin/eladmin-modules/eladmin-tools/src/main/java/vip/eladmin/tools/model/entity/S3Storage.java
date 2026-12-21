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

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import vip.eladmin.common.base.BaseEntity;
import jakarta.persistence.*;
import java.io.Serializable;

/**
* @description S3存储实体类
* @author Zheng Jie
* @date 2025-06-25
**/
@Data
@Entity
@Table(name = "tool_s3_storage")
@EqualsAndHashCode(callSuper = true)
public class S3Storage extends BaseEntity implements Serializable {

    @Id
    @Column(name = "storage_id")
    @Schema(description = "ID", hidden = true)
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Schema(description = "文件名称")
    private String name;

    @Schema(description = "存储桶")
    private String bucket;

    @Schema(description = "文件后缀")
    private String suffix;

    @Schema(description = "文件分类")
    private String type;

    @Column(name = "mime_type")
    @Schema(description = "文件MIME类型")
    private String mimeType;

    @Schema(description = "文件大小（字节）")
    private Long size;

    @JsonIgnore
    @Column(name = "object_key")
    @Schema(description = "服务端对象键", hidden = true)
    private String objectKey;
}
