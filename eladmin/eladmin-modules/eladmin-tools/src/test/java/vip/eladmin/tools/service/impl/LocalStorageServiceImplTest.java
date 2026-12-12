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
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import vip.eladmin.common.api.ConfigApi;
import vip.eladmin.common.config.properties.FileProperties;
import vip.eladmin.common.constant.SysConfigKeys;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.tools.model.entity.LocalStorage;
import vip.eladmin.tools.model.req.LocalStorageUpdateReq;
import vip.eladmin.tools.model.resp.LocalStorageVo;
import vip.eladmin.tools.repository.LocalStorageRepository;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class LocalStorageServiceImplTest {

    @TempDir
    Path tempDir;

    private LocalStorageRepository localStorageRepository;
    private FileProperties fileProperties;
    private ConfigApi configApi;
    private LocalStorageServiceImpl service;

    @BeforeEach
    void setUp() {
        localStorageRepository = mock(LocalStorageRepository.class);
        configApi = mock(ConfigApi.class);
        fileProperties = new FileProperties();
        fileProperties.setMaxSize(100L);
        FileProperties.ElPath elPath = new FileProperties.ElPath();
        elPath.setPath(tempDir.toString());
        fileProperties.setMac(elPath);
        fileProperties.setLinux(elPath);
        fileProperties.setWindows(elPath);

        service = new LocalStorageServiceImpl(localStorageRepository, fileProperties, configApi);
        when(configApi.getInt(eq(SysConfigKeys.FILE_MAX_SIZE), anyInt())).thenReturn(10);
    }

    @Test
    void voFormatsSizeAndNormalizesAccessUrl() {
        LocalStorage entity = new LocalStorage("系统手册", "pdf", "文档", "application/pdf", 2048L, "\\文档\\manual-1.pdf");
        entity.setId(12L);

        LocalStorageVo vo = LocalStorageVo.from(entity);
        assertEquals(12L, vo.getId().longValue());
        assertEquals(2048L, vo.getSize().longValue());
        assertEquals("2.00KB", vo.getSizeText());
        assertEquals("/file/文档/manual-1.pdf", vo.getUrl());

        LocalStorage empty = new LocalStorage();
        empty.setSize(null);
        empty.setPath("   ");
        LocalStorageVo emptyVo = LocalStorageVo.from(empty);
        assertEquals(0L, emptyVo.getSize().longValue());
        assertEquals("0B", emptyVo.getSizeText());
        assertEquals("", emptyVo.getUrl());
    }

    @Test
    void createStoresRelativePathAndReturnsVo() {
        when(localStorageRepository.save(any(LocalStorage.class))).thenAnswer(invocation -> invocation.getArgument(0));
        byte[] content = "hello-docx".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "工作汇报.DOCX",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document; charset=utf-8",
                content
        );

        LocalStorageVo vo = service.create("  季度汇报  ", file);

        ArgumentCaptor<LocalStorage> captor = ArgumentCaptor.forClass(LocalStorage.class);
        verify(localStorageRepository).save(captor.capture());
        LocalStorage saved = captor.getValue();
        assertEquals("季度汇报.docx", saved.getName());
        assertEquals("docx", saved.getSuffix());
        assertEquals("文档", saved.getType());
        assertEquals(content.length, saved.getSize().longValue());
        assertTrue(saved.getPath().startsWith("文档/"));
        assertTrue(saved.getMimeType().length() <= 128);
        assertTrue(Files.exists(tempDir.resolve(saved.getPath())));
        assertEquals("/file/" + saved.getPath(), vo.getUrl());

        MockMultipartFile defaultNameFile = new MockMultipartFile("file", "原始报表.PDF", "application/pdf", content);
        LocalStorageVo defaultVo = service.create(null, defaultNameFile);
        verify(localStorageRepository, times(2)).save(captor.capture());
        assertEquals("原始报表.PDF", captor.getValue().getName());
        assertEquals("原始报表.PDF", defaultVo.getName());
    }

    @Test
    void createRejectsOversizedFile() {
        when(configApi.getInt(eq(SysConfigKeys.FILE_MAX_SIZE), anyInt())).thenReturn(1);
        byte[] oversized = new byte[1024 * 1024 + 1];
        MockMultipartFile file = new MockMultipartFile("file", "big.bin", "application/octet-stream", oversized);

        assertThrows(BadRequestException.class, () -> service.create(null, file));
        verify(localStorageRepository, never()).save(any(LocalStorage.class));
    }

    @Test
    void updateOnlyUpdatesTrimmedNameAndRejectsSuffixChange() {
        LocalStorage existing = new LocalStorage("旧文件名.txt", "txt", "文档", "text/plain", 12L, "文档/old.txt");
        existing.setId(7L);
        when(localStorageRepository.findById(7L)).thenReturn(Optional.of(existing));

        LocalStorageUpdateReq req = new LocalStorageUpdateReq();
        req.setId(7L);
        req.setName("  新文件名.TXT  ");
        service.update(req);

        verify(localStorageRepository).save(existing);
        assertEquals("新文件名.txt", existing.getName());
        assertEquals("文档/old.txt", existing.getPath());

        LocalStorageUpdateReq changeSuffix = new LocalStorageUpdateReq();
        changeSuffix.setId(7L);
        changeSuffix.setName("新文件名.jpg");
        assertThrows(BadRequestException.class, () -> service.update(changeSuffix));

        LocalStorageUpdateReq slashName = new LocalStorageUpdateReq();
        slashName.setId(7L);
        slashName.setName("dir\\新文件名.txt");
        assertThrows(BadRequestException.class, () -> service.update(slashName));

        LocalStorageUpdateReq emptyBase = new LocalStorageUpdateReq();
        emptyBase.setId(7L);
        emptyBase.setName(" .txt ");
        assertThrows(BadRequestException.class, () -> service.update(emptyBase));
    }

    @Test
    void deleteAllDeletesManagedFileAndBlocksTraversal() throws Exception {
        Path insideDir = tempDir.resolve("图片");
        Files.createDirectories(insideDir);
        Path insideFile = Files.createTempFile(insideDir, "demo-", ".png");
        LocalStorage inside = new LocalStorage("demo", "png", "图片", "image/png", 10L, "图片/" + insideFile.getFileName());
        inside.setId(1L);

        when(localStorageRepository.findAllById(Collections.singletonList(1L)))
                .thenReturn(Collections.singletonList(inside));

        service.deleteAll(new Long[]{1L});
        assertFalse(Files.exists(insideFile));
        verify(localStorageRepository).delete(inside);

        Path outsideFile = Files.createTempFile(tempDir.getParent(), "outside-", ".txt");
        try {
            LocalStorage outside = new LocalStorage("bad", "txt", "文档", "text/plain", 10L, "../" + outsideFile.getFileName());
            outside.setId(2L);
            when(localStorageRepository.findAllById(Collections.singletonList(2L)))
                    .thenReturn(Collections.singletonList(outside));

            assertThrows(BadRequestException.class, () -> service.deleteAll(new Long[]{2L}));
            assertTrue(Files.exists(outsideFile));
            verify(localStorageRepository, never()).delete(outside);
        } finally {
            Files.deleteIfExists(outsideFile);
        }
    }

    @Test
    void downloadFileStreamsContentAndBlocksTraversal() throws Exception {
        Path insideDir = tempDir.resolve("文档");
        Files.createDirectories(insideDir);
        Path insideFile = Files.createTempFile(insideDir, "manual-", ".txt");
        byte[] content = "download-payload".getBytes(StandardCharsets.UTF_8);
        Files.write(insideFile, content);

        LocalStorage stored = new LocalStorage("使用手册", "txt", "文档", "text/plain", (long) content.length, "文档/" + insideFile.getFileName());
        stored.setId(3L);
        when(localStorageRepository.findById(3L)).thenReturn(Optional.of(stored));

        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        service.downloadFile(3L, request, response);

        assertArrayEquals(content, response.getContentAsByteArray());
        String disposition = response.getHeader("Content-Disposition");
        assertNotNull(disposition);
        assertTrue(disposition.contains("%E4%BD%BF%E7%94%A8%E6%89%8B%E5%86%8C.txt"));

        LocalStorage missing = new LocalStorage("missing.txt", "txt", "文档", "text/plain", 1L, "文档/missing.txt");
        missing.setId(4L);
        when(localStorageRepository.findById(4L)).thenReturn(Optional.of(missing));
        assertThrows(BadRequestException.class, () -> service.downloadFile(4L, new MockHttpServletRequest(), new MockHttpServletResponse()));

        Path outsideFile = Files.createTempFile(tempDir.getParent(), "leak-", ".txt");
        try {
            LocalStorage traversal = new LocalStorage("leak.txt", "txt", "文档", "text/plain", 1L, "../" + outsideFile.getFileName());
            traversal.setId(5L);
            when(localStorageRepository.findById(5L)).thenReturn(Optional.of(traversal));
            assertThrows(BadRequestException.class, () -> service.downloadFile(5L, new MockHttpServletRequest(), new MockHttpServletResponse()));
        } finally {
            Files.deleteIfExists(outsideFile);
        }
    }
}
