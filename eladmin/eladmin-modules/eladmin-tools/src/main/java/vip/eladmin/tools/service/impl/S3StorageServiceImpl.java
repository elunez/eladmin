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
package vip.eladmin.tools.service.impl;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.IdUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import vip.eladmin.common.api.ConfigApi;
import vip.eladmin.common.config.properties.FileProperties;
import vip.eladmin.common.constant.SysConfigKeys;
import vip.eladmin.tools.config.AmzS3Config;
import vip.eladmin.tools.model.entity.S3Storage;
import vip.eladmin.tools.model.req.S3StorageUpdateReq;
import vip.eladmin.tools.model.resp.S3StorageExportVo;
import vip.eladmin.tools.model.resp.S3StorageVo;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.tools.repository.S3StorageRepository;
import vip.eladmin.tools.service.S3StorageService;
import vip.eladmin.tools.model.query.S3StorageQueryCriteria;
import vip.eladmin.common.utils.ExcelUtil;
import vip.eladmin.common.utils.FileUtil;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.common.utils.PageUtil;
import vip.eladmin.common.utils.QueryHelp;
import vip.eladmin.common.utils.StringUtils;
import org.apache.commons.io.IOUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.core.waiters.WaiterResponse;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.waiters.S3Waiter;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.*;

/**
* @description 服务实现
* @author Zheng Jie
* @date 2025-06-25
**/
@Slf4j
@Service
@RequiredArgsConstructor
public class S3StorageServiceImpl implements S3StorageService {

    private final S3Client s3Client;
    private final AmzS3Config amzS3Config;
    private final S3StorageRepository s3StorageRepository;
    private final FileProperties properties;
    private final ConfigApi configApi;

    @Override
    public S3Storage getById(Long id) {
        return s3StorageRepository.findById(id).orElse(null);
    }

    @Override
    public PageResult<S3StorageVo> queryAll(S3StorageQueryCriteria criteria, Pageable pageable){
        Page<S3Storage> page = s3StorageRepository.findAll((root, criteriaQuery, criteriaBuilder)
                -> QueryHelp.getPredicate(root,criteria,criteriaBuilder),pageable);
        return PageUtil.toPage(page.map(S3StorageVo::from));
    }

    @Override
    public List<S3StorageVo> queryAll(S3StorageQueryCriteria criteria){
        return S3StorageVo.fromList(s3StorageRepository.findAll((root, criteriaQuery, criteriaBuilder)
                -> QueryHelp.getPredicate(root,criteria,criteriaBuilder)));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteAll(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        Set<String> checkedBuckets = new HashSet<>();
        for (Long id : ids) {
            S3Storage storage = s3StorageRepository.findById(id).orElse(null);
            if (storage == null) {
                log.warn("未找到 ID 为 {} 的文件记录，跳过删除", id);
                continue;
            }
            String bucketName = resolveBucket(storage);
            if (!checkedBuckets.contains(bucketName)) {
                if (!bucketExists(bucketName)) {
                    throw new BadRequestException("存储桶不存在，请检查配置或权限。");
                }
                checkedBuckets.add(bucketName);
            }
            try {
                if (StringUtils.isNotBlank(storage.getObjectKey())) {
                    DeleteObjectRequest deleteObjectRequest = DeleteObjectRequest.builder()
                            .bucket(bucketName)
                            .key(storage.getObjectKey())
                            .build();
                    s3Client.deleteObject(deleteObjectRequest);
                }
                s3StorageRepository.deleteById(id);
            } catch (S3Exception e) {
                log.error("从 S3 删除文件时出错: {}", e.awsErrorDetails().errorMessage(), e);
                throw new BadRequestException("从 S3 删除文件失败: " + e.awsErrorDetails().errorMessage());
            }
        }
    }

    @Override
    public S3StorageVo upload(MultipartFile file) {
        long fallbackMaxSize = properties.getMaxSize() != null && properties.getMaxSize() > 0 ? properties.getMaxSize() : 100L;
        int configuredMaxSize = configApi.getInt(SysConfigKeys.FILE_MAX_SIZE, (int) fallbackMaxSize);
        long maxSize = configuredMaxSize > 0 ? configuredMaxSize : fallbackMaxSize;
        FileUtil.checkSize(maxSize, file.getSize());

        String originalName = StorageSupport.extractOriginalFileName(file.getOriginalFilename());
        if (StringUtils.isBlank(originalName)) {
            throw new BadRequestException("文件名不能为空");
        }
        if (originalName.length() > StorageSupport.MAX_NAME_LENGTH) {
            throw new BadRequestException("文件名最多 255 个字符");
        }

        String bucketName = amzS3Config.getDefaultBucket();
        if (!bucketExists(bucketName)) {
            log.warn("存储桶 {} 不存在，尝试创建...", bucketName);
            if (createBucket(bucketName)){
                log.info("存储桶 {} 创建成功。", bucketName);
            } else {
                throw new BadRequestException("存储桶创建失败，请检查配置或权限。");
            }
        }

        String suffix = FileUtil.getUploadExtension(originalName).toLowerCase(Locale.ROOT);
        String type = FileUtil.getFileType(suffix);
        String mimeType = StorageSupport.resolveMimeType(originalName, file.getContentType());
        String folder = DateUtil.format(new Date(), amzS3Config.getTimeformat());
        String storedName = StringUtils.isBlank(suffix) ? IdUtil.simpleUUID() : IdUtil.simpleUUID() + "." + suffix;
        String objectKey = folder + "/" + storedName;

        PutObjectRequest.Builder requestBuilder = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(objectKey);
        if (StringUtils.isNotBlank(mimeType)) {
            requestBuilder.contentType(mimeType);
        }

        S3Storage s3Storage = new S3Storage();
        boolean uploaded = false;
        try (java.io.InputStream inputStream = file.getInputStream()) {
            s3Client.putObject(requestBuilder.build(), RequestBody.fromInputStream(inputStream, file.getSize()));
            uploaded = true;
            s3Storage.setName(originalName);
            s3Storage.setBucket(bucketName);
            s3Storage.setSuffix(suffix);
            s3Storage.setType(type);
            s3Storage.setMimeType(mimeType);
            s3Storage.setSize(file.getSize());
            s3Storage.setObjectKey(objectKey);
            s3Storage = s3StorageRepository.save(s3Storage);
            return S3StorageVo.from(s3Storage);
        } catch (IOException e) {
            throw new BadRequestException("上传文件失败: " + e.getMessage());
        } catch (RuntimeException e) {
            if (uploaded) {
                try {
                    s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucketName).key(objectKey).build());
                } catch (Exception cleanupError) {
                    log.warn("清理 S3 孤儿对象失败: {}", objectKey, cleanupError);
                }
            }
            throw e;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(S3StorageUpdateReq resources) {
        if (resources.getId() == null) {
            throw new BadRequestException("文件记录不存在");
        }
        S3Storage existing = s3StorageRepository.findById(resources.getId()).orElse(null);
        if (existing == null) {
            throw new BadRequestException("文件记录不存在");
        }
        String finalName = StorageSupport.normalizeUpdatedName(resources.getName(), existing.getSuffix());
        existing.setName(finalName);
        s3StorageRepository.save(existing);
    }

    @Override
    public void download(List<S3StorageVo> all, HttpServletResponse response) throws IOException {
        List<S3StorageExportVo> list = new ArrayList<>();
        for (S3StorageVo s3Storage : all) {
            S3StorageExportVo vo = new S3StorageExportVo();
            vo.setName(StorageSupport.formatDisplayName(s3Storage.getName(), s3Storage.getSuffix()));
            vo.setBucket(s3Storage.getBucket());
            vo.setType(s3Storage.getType());
            vo.setSizeText(s3Storage.getSizeText());
            vo.setCreateBy(s3Storage.getCreateBy());
            vo.setCreateTime(s3Storage.getCreateTime());
            list.add(vo);
        }
        ExcelUtil.exportExcel(list, S3StorageExportVo.class, response);
    }

    @Override
    public Map<String, String> privateDownload(Long id) {
        S3Storage storage = s3StorageRepository.findById(id).orElse(null);
        if (storage == null) {
            throw new BadRequestException("文件不存在或已被删除");
        }
        String bucketName = resolveBucket(storage);
        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                .bucket(bucketName)
                .key(storage.getObjectKey())
                .build();
        String base64Data;
        try (ResponseInputStream<GetObjectResponse> s3InputStream = s3Client.getObject(getObjectRequest)) {
            byte[] fileBytes = IOUtils.toByteArray(s3InputStream);
            base64Data = Base64.getEncoder().encodeToString(fileBytes);
        } catch (S3Exception e) {
            throw new BadRequestException("从 S3 下载文件时出错: " + e.awsErrorDetails().errorMessage());
        } catch (IOException e) {
            throw new BadRequestException("读取 S3 输入流时出错: " + e.getMessage());
        }
        Map<String, String> responseData = new HashMap<>(3);
        responseData.put("name", storage.getName());
        responseData.put("mimeType", storage.getMimeType());
        responseData.put("base64Data", base64Data);
        return responseData;
    }

    private String resolveBucket(S3Storage storage) {
        return StringUtils.isNotBlank(storage.getBucket()) ? storage.getBucket() : amzS3Config.getDefaultBucket();
    }

    /**
     * 检查云存储桶是否存在
     * @param bucketName 存储桶名称
     */
    @SuppressWarnings({"all"})
    private boolean bucketExists(String bucketName) {
        try {
            HeadBucketRequest headBucketRequest = HeadBucketRequest.builder()
                    .bucket(bucketName)
                    .build();
            s3Client.headBucket(headBucketRequest);
            return true;
        } catch (S3Exception e) {
            // 如果状态码是 404 (Not Found), 说明存储桶不存在
            if (e.statusCode() == 404) {
                log.error("存储桶 '{}' 不存在。", bucketName);
                return false;
            }
            // 其他异常 (如 403 Forbidden) 说明存在问题，但不能断定它不存在
            throw new BadRequestException("检查存储桶时出错: " + e.awsErrorDetails().errorMessage());
        }
    }

    /**
     * 创建云存储桶
     * @param bucketName 存储桶名称
     */
    private boolean createBucket(String bucketName) {
        try (S3Waiter s3Waiter = s3Client.waiter()) {
            CreateBucketRequest bucketRequest = CreateBucketRequest.builder()
                    .bucket(bucketName)
                    .acl(BucketCannedACL.PRIVATE)
                    .build();
            s3Client.createBucket(bucketRequest);
            // 等待直到存储桶创建完成
            HeadBucketRequest bucketRequestWait = HeadBucketRequest.builder()
                    .bucket(bucketName)
                    .build();
            // 使用 WaiterResponse 等待存储桶存在
            WaiterResponse<HeadBucketResponse> waiterResponse = s3Waiter.waitUntilBucketExists(bucketRequestWait);
            waiterResponse.matched().response().ifPresent(response ->
                    log.info("存储桶 '{}' 创建成功，状态: {}", bucketName, response.sdkHttpResponse().statusCode())
            );
        } catch (BucketAlreadyOwnedByYouException e) {
            log.warn("存储桶 '{}' 已经被您拥有，无需重复创建。", bucketName);
        } catch (S3Exception e) {
            throw new BadRequestException("创建存储桶时出错: " + e.awsErrorDetails().errorMessage());
        }
        return true;
    }
}
