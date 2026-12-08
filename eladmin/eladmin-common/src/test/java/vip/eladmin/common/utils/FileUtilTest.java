package vip.eladmin.common.utils;

import vip.eladmin.common.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import static vip.eladmin.common.utils.FileUtil.*;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

public class FileUtilTest {

    @Test
    public void testToFile() {
        byte[] content = "eladmin".getBytes(StandardCharsets.UTF_8);
        File file = toFile(new MockMultipartFile("foo", "foo.txt", "text/plain", content));
        assertNotNull(file);
        assertTrue(file.exists(), "临时文件未生成: " + file);
        // 文件名随机，但后缀取自原始文件名
        assertTrue(file.getName().endsWith(".txt"), "后缀丢失: " + file.getName());
        assertEquals(content.length, file.length());
        assertTrue(file.delete(), "临时文件清理失败: " + file);
    }

    @Test
    public void testGetExtensionName() {
        assertEquals("foo", getExtensionName("foo"));
        assertEquals("exe", getExtensionName("bar.exe"));
    }

    @Test
    public void testGetFileNameNoEx() {
        assertEquals("foo", getFileNameNoEx("foo"));
        assertEquals("bar", getFileNameNoEx("bar.txt"));
    }

    @Test
    public void uploadsWithNormalizedNamesInsideConfiguredDirectory(@TempDir Path temp) throws IOException {
        byte[] content = "eladmin".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile("file", "client\\reports\\报告.TXT", "text/plain", content);
        Path root = temp.resolve("uploads");
        Path first = upload(file, root.toString(), "documents").toPath();
        Path second = upload(file, root.toString(), "documents").toPath();

        assertEquals(root.resolve("documents").toRealPath(), first.getParent());
        assertEquals(first.getParent(), second.getParent());
        assertNotEquals(first, second);
        assertTrue(first.getFileName().toString().startsWith("报告-"));
        assertTrue(first.getFileName().toString().endsWith(".TXT"));
        assertEquals("TXT", getUploadExtension(file.getOriginalFilename()));
        assertArrayEquals(content, Files.readAllBytes(first));
        assertArrayEquals(content, Files.readAllBytes(second));
    }

    @Test
    public void treatsTrailingDotsAsAnExtensionlessFilename(@TempDir Path temp) {
        MockMultipartFile file = new MockMultipartFile("file", "notes.", null, new byte[0]);
        assertEquals("", getUploadExtension(file.getOriginalFilename()));
        assertFalse(upload(file, temp.toString()).getName().contains("."));
    }

    @Test
    public void rejectsCategorySymlinkOutsideConfiguredDirectory(@TempDir Path temp) throws IOException {
        Path root = Files.createDirectory(temp.resolve("uploads"));
        Path outside = Files.createDirectory(temp.resolve("outside"));
        try {
            Files.createSymbolicLink(root.resolve("documents"), outside);
        } catch (IOException | UnsupportedOperationException | SecurityException e) {
            assumeTrue(false, "当前环境无法创建符号链接");
        }

        MockMultipartFile file = new MockMultipartFile("file", "notes.txt", null, new byte[0]);
        assertThrows(BadRequestException.class, () -> upload(file, root.toString(), "documents"));
        try (Stream<Path> files = Files.list(outside)) {
            assertEquals(0, files.count());
        }
    }

    @Test
    public void removesTheReservedFileWhenUploadFails(@TempDir Path temp) throws IOException {
        MockMultipartFile file = new MockMultipartFile("file", "notes.txt", null, new byte[0]) {
            @Override
            public InputStream getInputStream() throws IOException {
                throw new IOException("测试用读流失败");
            }
        };
        assertThrows(BadRequestException.class, () -> upload(file, temp.toString()));
        try (Stream<Path> files = Files.list(temp)) {
            assertEquals(0, files.count());
        }
    }

    @Test
    public void testGetSize() {
        assertEquals("1000B", getSize(1000));
        assertEquals("1.00KB", getSize(1024));
        assertEquals("1.00MB", getSize(1048576));
        assertEquals("1.00GB", getSize(1073741824));
    }
}
