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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import vip.eladmin.common.api.ConfigApi;
import vip.eladmin.common.config.properties.FileProperties;
import vip.eladmin.common.constant.SysConfigKeys;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.tools.config.AmzS3Config;
import vip.eladmin.tools.model.entity.S3Storage;
import vip.eladmin.tools.model.req.S3StorageUpdateReq;
import vip.eladmin.tools.model.resp.S3StorageVo;
import vip.eladmin.tools.repository.S3StorageRepository;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class S3StorageServiceImplTest {

    private S3Client s3Client;
    private AmzS3Config amzS3Config;
    private S3StorageRepository s3StorageRepository;
    private FileProperties fileProperties;
    private ConfigApi configApi;
    private S3StorageServiceImpl service;

    @BeforeEach
    void setUp() {
        s3Client = mock(S3Client.class);
        s3StorageRepository = mock(S3StorageRepository.class);
        configApi = mock(ConfigApi.class);
        fileProperties = new FileProperties();
        fileProperties.setMaxSize(100L);

        amzS3Config = new AmzS3Config();
        amzS3Config.setDefaultBucket("default-bucket");
        amzS3Config.setTimeformat("yyyy-MM");
        amzS3Config.setDomain("https://cdn.example.com");

        service = new S3StorageServiceImpl(s3Client, amzS3Config, s3StorageRepository, fileProperties, configApi);
        when(configApi.getInt(eq(SysConfigKeys.FILE_MAX_SIZE), anyInt())).thenReturn(10);
        when(s3Client.headBucket(any(HeadBucketRequest.class))).thenReturn(HeadBucketResponse.builder().build());
        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());
        when(s3Client.deleteObject(any(DeleteObjectRequest.class)))
                .thenReturn(DeleteObjectResponse.builder().build());
        when(s3StorageRepository.save(any(S3Storage.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void uploadPopulatesBucketTypeSizeAndHandlesExtensionlessAndLongMime() {
        byte[] data = "docx-body".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile docx = new MockMultipartFile(
                "file",
                "合同模板.DOCX",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                data
        );

        S3StorageVo vo = service.upload(docx);
        ArgumentCaptor<S3Storage> captor = ArgumentCaptor.forClass(S3Storage.class);
        verify(s3StorageRepository).save(captor.capture());

        S3Storage saved = captor.getValue();
        assertEquals("合同模板.DOCX", saved.getName());
        assertEquals("default-bucket", saved.getBucket());
        assertEquals("docx", saved.getSuffix());
        assertEquals("文档", saved.getType());
        assertEquals(data.length, saved.getSize().longValue());
        assertTrue(saved.getObjectKey().endsWith(".docx"));
        assertTrue(saved.getMimeType().length() <= 128);
        assertEquals("default-bucket", vo.getBucket());
        assertEquals("9B", vo.getSizeText());

        MockMultipartFile noExt = new MockMultipartFile("file", "README", null, "abc".getBytes(StandardCharsets.UTF_8));
        service.upload(noExt);
        verify(s3StorageRepository, times(2)).save(captor.capture());
        S3Storage noExtSaved = captor.getValue();
        assertEquals("", noExtSaved.getSuffix());
        assertEquals("其他", noExtSaved.getType());
        assertFalse(noExtSaved.getObjectKey().endsWith("."));
    }

    @Test
    void uploadRejectsOversizedFile() {
        when(configApi.getInt(eq(SysConfigKeys.FILE_MAX_SIZE), anyInt())).thenReturn(1);
        MockMultipartFile oversized = new MockMultipartFile("file", "big.png", "image/png", new byte[1024 * 1024 + 1]);

        assertThrows(BadRequestException.class, () -> service.upload(oversized));
        verify(s3Client, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
        verify(s3StorageRepository, never()).save(any(S3Storage.class));
    }

    @Test
    void deleteAllUsesRecordBucketAndFallsBackToDefaultBucket() {
        S3Storage customBucket = new S3Storage();
        customBucket.setId(1L);
        customBucket.setBucket("archive-bucket");
        customBucket.setObjectKey("2026-12/a.png");

        S3Storage legacyRecord = new S3Storage();
        legacyRecord.setId(2L);
        legacyRecord.setBucket("");
        legacyRecord.setObjectKey("2025-06/b.png");

        when(s3StorageRepository.findById(1L)).thenReturn(Optional.of(customBucket));
        when(s3StorageRepository.findById(2L)).thenReturn(Optional.of(legacyRecord));

        service.deleteAll(Arrays.asList(1L, 2L));

        ArgumentCaptor<DeleteObjectRequest> deleteCaptor = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3Client, times(2)).deleteObject(deleteCaptor.capture());
        assertEquals("archive-bucket", deleteCaptor.getAllValues().get(0).bucket());
        assertEquals("2026-12/a.png", deleteCaptor.getAllValues().get(0).key());
        assertEquals("default-bucket", deleteCaptor.getAllValues().get(1).bucket());
        assertEquals("2025-06/b.png", deleteCaptor.getAllValues().get(1).key());
        verify(s3StorageRepository).deleteById(1L);
        verify(s3StorageRepository).deleteById(2L);
    }

    @Test
    void updateOnlyUpdatesNameAndRejectsSuffixChange() {
        S3Storage existing = new S3Storage();
        existing.setId(9L);
        existing.setName("合同.docx");
        existing.setSuffix("docx");
        existing.setObjectKey("2026-12/uuid.docx");
        when(s3StorageRepository.findById(9L)).thenReturn(Optional.of(existing));

        S3StorageUpdateReq req = new S3StorageUpdateReq();
        req.setId(9L);
        req.setName("  正式合同.DOCX  ");
        service.update(req);

        verify(s3StorageRepository).save(existing);
        assertEquals("正式合同.docx", existing.getName());
        assertEquals("2026-12/uuid.docx", existing.getObjectKey());

        S3StorageUpdateReq wrongSuffix = new S3StorageUpdateReq();
        wrongSuffix.setId(9L);
        wrongSuffix.setName("正式合同.pdf");
        assertThrows(BadRequestException.class, () -> service.update(wrongSuffix));

        S3StorageUpdateReq missing = new S3StorageUpdateReq();
        missing.setId(999L);
        missing.setName("缺失.docx");
        assertThrows(BadRequestException.class, () -> service.update(missing));
    }
}
