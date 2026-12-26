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
package vip.eladmin.tools.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import vip.eladmin.common.annotation.AllowedSortFields;
import vip.eladmin.common.annotation.Log;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.utils.StringUtils;
import vip.eladmin.tools.config.AmzS3Config;
import vip.eladmin.tools.model.entity.S3Storage;
import vip.eladmin.tools.model.req.S3StorageUpdateReq;
import vip.eladmin.tools.model.resp.S3StorageVo;
import vip.eladmin.tools.service.S3StorageService;
import vip.eladmin.tools.model.query.S3StorageQueryCriteria;
import vip.eladmin.common.model.PageResult;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * amz S3 协议云存储管理
 * @author 郑杰
 * @date 2025-06-25
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/s3Storage")
@Tag(name = "工具：S3协议云存储管理")
public class S3StorageController {

    private final AmzS3Config amzS3Config;
    private final S3StorageService s3StorageService;

    @Operation(summary = "导出数据")
    @GetMapping(value = "/download")
    @PreAuthorize("@el.check('storage:list')")
    public void exportS3Storage(HttpServletResponse response, S3StorageQueryCriteria criteria) throws IOException {
        s3StorageService.download(s3StorageService.queryAll(criteria), response);
    }

    @GetMapping
    @Operation(summary = "查询文件")
    @PreAuthorize("@el.check('storage:list')")
    public ResponseEntity<PageResult<S3StorageVo>> queryS3Storage(S3StorageQueryCriteria criteria,
            @AllowedSortFields({"id", "createTime", "updateTime", "name", "bucket", "suffix", "type", "size"})
            Pageable pageable){
        return new ResponseEntity<>(s3StorageService.queryAll(criteria, pageable),HttpStatus.OK);
    }

    @PostMapping
    @Operation(summary = "上传文件")
    @PreAuthorize("@el.check('storage:add')")
    public ResponseEntity<S3StorageVo> uploadS3Storage(@RequestParam MultipartFile file){
        return new ResponseEntity<>(s3StorageService.upload(file), HttpStatus.OK);
    }

    @Log("下载文件")
    @Operation(summary = "下载文件")
    @GetMapping(value = "/download/{id}")
    @PreAuthorize("@el.check('storage:list')")
    public ResponseEntity<Object> downloadS3Storage(@PathVariable Long id){
        Map<String,Object> map = new HashMap<>(1);
        S3Storage storage = s3StorageService.getById(id);
        if (storage == null) {
            map.put("message", "文件不存在或已被删除");
            return new ResponseEntity<>(map, HttpStatus.NOT_FOUND);
        }
        String objectKey = StringUtils.trimToEmpty(storage.getObjectKey()).replaceAll("^/+", "");
        if (StringUtils.isBlank(objectKey)) {
            throw new BadRequestException("文件路径无效");
        }
        // 仅适合公开文件访问，私有文件可以使用服务中的 privateDownload 方法
        String domain = StringUtils.trimToEmpty(amzS3Config.getDomain()).replaceAll("/+$", "");
        String url = domain + "/" + objectKey;
        map.put("url", url);
        return new ResponseEntity<>(map,HttpStatus.OK);
    }

    @PutMapping
    @Log("修改文件")
    @Operation(summary = "修改文件")
    @PreAuthorize("@el.check('storage:edit')")
    public ResponseEntity<Object> updateS3Storage(@Validated @RequestBody S3StorageUpdateReq resources){
        s3StorageService.update(resources);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @Log("删除多个文件")
    @DeleteMapping
    @Operation(summary = "删除多个文件")
    @PreAuthorize("@el.check('storage:del')")
    public ResponseEntity<Object> deleteAllS3Storage(@RequestBody List<Long> ids) {
        s3StorageService.deleteAll(ids);
        return new ResponseEntity<>(HttpStatus.OK);
    }
}
