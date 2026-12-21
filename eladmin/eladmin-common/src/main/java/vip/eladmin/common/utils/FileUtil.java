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
package vip.eladmin.common.utils;

import cn.hutool.core.util.IdUtil;
import lombok.extern.slf4j.Slf4j;
import vip.eladmin.common.exception.BadRequestException;
import org.springframework.web.multipart.MultipartFile;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.text.DecimalFormat;
import java.util.*;

/**
 * File工具类，扩展 hutool 工具包
 *
 * @author Zheng Jie
 * @date 2018-12-27
 */
@Slf4j
public class FileUtil extends cn.hutool.core.io.FileUtil {

    /**
     * 系统临时目录
     * <br>
     * windows 包含路径分割符，但Linux 不包含,
     * 在windows \\==\ 前提下，
     * 为安全起见 同意拼装 路径分割符，
     * <pre>
     *       java.io.tmpdir
     *       windows : C:\Users/xxx\AppData\Local\Temp\
     *       linux: /temp
     * </pre>
     */
    public static final String SYS_TEM_DIR = System.getProperty("java.io.tmpdir") + File.separator;
    /**
     * 定义GB的计算常量
     */
    private static final int GB = 1024 * 1024 * 1024;
    /**
     * 定义MB的计算常量
     */
    private static final int MB = 1024 * 1024;
    /**
     * 定义KB的计算常量
     */
    private static final int KB = 1024;

    /**
     * 线程安全的小数格式化器
     */
    private static final ThreadLocal<DecimalFormat> DF = ThreadLocal.withInitial(() -> new DecimalFormat("0.00"));

    public static final String IMAGE = "图片";
    public static final String TXT = "文档";
    public static final String MUSIC = "音乐";
    public static final String VIDEO = "视频";
    public static final String OTHER = "其他";


    /**
     * MultipartFile转File
     */
    public static File toFile(MultipartFile multipartFile) {
        // 获取文件名
        String fileName = multipartFile.getOriginalFilename();
        // 获取文件后缀
        String prefix = "." + getExtensionName(fileName);
        File file = null;
        try {
            // 用uuid作为文件名，防止生成的临时文件重复
            file = new File(SYS_TEM_DIR + IdUtil.simpleUUID() + prefix);
            // MultipartFile to File
            multipartFile.transferTo(file);
        } catch (IOException e) {
            log.error(e.getMessage(), e);
        }
        return file;
    }

    /**
     * 获取文件扩展名，不带 .
     */
    public static String getExtensionName(String filename) {
        if ((filename != null) && (!filename.isEmpty())) {
            int dot = filename.lastIndexOf('.');
            if ((dot > -1) && (dot < (filename.length() - 1))) {
                return filename.substring(dot + 1);
            }
        }
        return filename;
    }

    /**
     * Java文件操作 获取不带扩展名的文件名
     */
    public static String getFileNameNoEx(String filename) {
        if ((filename != null) && (!filename.isEmpty())) {
            int dot = filename.lastIndexOf('.');
            if (dot > -1) {
                return filename.substring(0, dot);
            }
        }
        return filename;
    }

    /**
     * 文件大小转换
     */
    public static String getSize(long size) {
        DecimalFormat df = DF.get();
        String resultSize;
        if (size / GB >= 1) {
            // 如果当前 Byte 的值大于等于 1GB
            resultSize = df.format(size / (float) GB) + "GB";
        } else if (size / MB >= 1) {
            // 如果当前 Byte 的值大于等于 1MB
            resultSize = df.format(size / (float) MB) + "MB";
        } else if (size / KB >= 1) {
            // 如果当前 Byte 的值大于等于 1KB
            resultSize = df.format(size / (float) KB) + "KB";
        } else {
            resultSize = size + "B";
        }
        return resultSize;
    }

    /**
     * 上传文件到指定目录
     *
     * @param file     上传文件
     * @param filePath 目标根目录
     * @return 保存后的文件对象
     */
    public static File upload(MultipartFile file, String filePath) {
        return upload(file, filePath, null);
    }

    /**
     * 将文件写入配置目录，分类目录只允许是上传根目录的下级目录。
     */
    public static File upload(MultipartFile file, String filePath, String category) {
        String filename = normalizeUploadFilename(file.getOriginalFilename());
        String name = getFileNameNoEx(filename);
        if (filePath == null || filePath.trim().isEmpty()) {
            throw new BadRequestException("上传目录未配置");
        }

        try {
            Path root = Paths.get(filePath).toAbsolutePath().normalize();
            if (!Files.isDirectory(root)) {
                Files.createDirectories(root);
            }
            root = root.toRealPath();
            Path directory = root;
            if (category != null) {
                directory = root.resolve(category).normalize();
                if (!root.equals(directory.getParent())) {
                    throw new BadRequestException("上传目录不合法");
                }
                if (!Files.isDirectory(directory)) {
                    Files.createDirectories(directory);
                }
                directory = directory.toRealPath();
                if (directory.equals(root) || !directory.startsWith(root)) {
                    throw new BadRequestException("上传目录不合法");
                }
            }
            Path destination = Files.createTempFile(directory, name.replace(".", "") + "-", filename.substring(name.length()));
            try (InputStream input = file.getInputStream();
                 OutputStream output = Files.newOutputStream(destination, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) {
                copyStream(input, output);
            } catch (IOException | RuntimeException e) {
                try {
                    Files.deleteIfExists(destination);
                } catch (IOException cleanupError) {
                    e.addSuppressed(cleanupError);
                }
                throw e;
            }
            return destination.toFile();
        } catch (IOException | InvalidPathException e) {
            log.error("保存上传文件失败", e);
            throw new BadRequestException("上传失败");
        }
    }

    /**
     * 获取实际用于上传的后缀，无后缀时返回空字符串。
     */
    public static String getUploadExtension(String originalFilename) {
        String filename = normalizeUploadFilename(originalFilename);
        int dot = filename.lastIndexOf('.');
        return dot < 0 ? "" : filename.substring(dot + 1);
    }

    private static String normalizeUploadFilename(String originalFilename) {
        if (originalFilename == null) {
            throw new BadRequestException("上传文件名无效");
        }
        int separator = Math.max(originalFilename.lastIndexOf('/'), originalFilename.lastIndexOf('\\'));
        String filename = originalFilename.substring(separator + 1)
                .replaceAll("[\\\\/:*?\"<>|~\\s\\p{Cntrl}]", "")
                .replaceAll("^\\.+|\\.+$", "");
        if (filename.isEmpty()) {
            throw new BadRequestException("上传文件名无效");
        }
        return filename;
    }

    /**
     * 防止 CSV/XLSX 注入（CWE-1236）
     * <p>
     * 当单元格值以 {@code = + - @ \t \r} 开头时，电子表格软件可能将其解释为公式。
     * 本方法在这类值前添加单引号前缀，并转义值中已有的单引号，防止公式注入攻击。
     * </p>
     *
     * @param value 原始单元格值
     * @return 经过安全处理的单元格值
     * @see <a href="https://owasp.org/www-community/attacks/CSV_Injection">OWASP CSV Injection</a>
     */
    public static String sanitizeCellValue(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        char first = value.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@'
                || first == '\t' || first == '\r') {
            // 转义值中已有的单引号，防止攻击者利用单引号逃逸
            return "'" + value.replace("'", "''");
        }
        return value;
    }

    /**
     * 导出 Excel（兼容历史动态 Map 调用，新业务请直接使用 {@link ExcelUtil#exportExcel(List, Class, HttpServletResponse)}）
     *
     * @deprecated 请改用 {@link ExcelUtil#exportExcel(List, Class, HttpServletResponse)} 配合 {@code @ExcelProperty} 模型导出
     */
    @Deprecated
    public static void downloadExcel(List<Map<String, Object>> list, HttpServletResponse response) throws IOException {
        ExcelUtil.exportDynamicExcel(list, response);
    }

    /**
     * 根据扩展名归类文件类型
     *
     * @param type 文件扩展名
     * @return 文件类型中文分类
     */
    public static String getFileType(String type) {
        if (type == null || type.isEmpty()) {
            return OTHER;
        }
        String extension = type.toLowerCase(Locale.ROOT);
        List<String> documents = Arrays.asList("txt doc pdf ppt pps xlsx xls docx".split(" "));
        List<String> music = Arrays.asList("mp3 wav wma mpa ram ra aac aif m4a".split(" "));
        List<String> video = Arrays.asList("avi mpg mpe mpeg asf wmv mov qt rm mp4 flv m4v webm ogv ogg".split(" "));
        List<String> image = Arrays.asList("bmp dib pcp dif wmf gif jpg tif eps psd cdr iff tga pcd mpt png jpeg".split(" "));
        if (image.contains(extension)) {
            return IMAGE;
        } else if (documents.contains(extension)) {
            return TXT;
        } else if (music.contains(extension)) {
            return MUSIC;
        } else if (video.contains(extension)) {
            return VIDEO;
        } else {
            return OTHER;
        }
    }

    /**
     * 校验上传文件大小是否超过上限
     *
     * @param maxSize 最大允许体积（MB）
     * @param size    当前文件体积（字节）
     */
    public static void checkSize(long maxSize, long size) {
        // 1M
        int len = 1024 * 1024;
        if (size > (maxSize * len)) {
            throw new BadRequestException("文件超出规定大小:" + maxSize + "MB");
        }
    }

    /**
     * 将本地文件以附件流形式写入 HTTP 响应，下载结束后按需立即删除临时文件
     *
     * @param request      HTTP 请求
     * @param response     HTTP 响应
     * @param file         待下载文件
     * @param deleteOnExit 下载完成后是否立即删除该临时文件
     */
    public static void downloadFile(HttpServletRequest request, HttpServletResponse response, File file, boolean deleteOnExit) {
        response.setCharacterEncoding(StringUtils.defaultIfBlank(request.getCharacterEncoding(), "UTF-8"));
        response.setContentType("application/octet-stream");
        try (FileInputStream fis = new FileInputStream(file)) {
            String encodedName = java.net.URLEncoder.encode(file.getName(), "UTF-8").replaceAll("\\+", "%20");
            response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + encodedName);
            copyStream(fis, response.getOutputStream());
            response.flushBuffer();
        } catch (Exception e) {
            log.error(e.getMessage(), e);
        } finally {
            if (deleteOnExit && file != null && file.exists()) {
                FileUtil.del(file);
            }
        }
    }

    /**
     * 验证并过滤非法的文件名
     * @param fileName 文件名
     * @return 安全文件名
     */
    public static String verifyFilename(String fileName) {
        if (fileName == null) {
            return "";
        }
        // 过滤掉特殊字符
        fileName = fileName.replaceAll("[\\\\/:*?\"<>|~\\s]", "");

        // 去掉文件名开头和结尾的空格和点
        fileName = fileName.trim().replaceAll("^[. ]+|[. ]+$", "");

        // 不允许文件名超过255（在Mac和Linux中）或260（在Windows中）个字符
        int maxFileNameLength = 255;
        if (System.getProperty("os.name").startsWith("Windows")) {
            maxFileNameLength = 260;
        }
        if (fileName.length() > maxFileNameLength) {
            fileName = fileName.substring(0, maxFileNameLength);
        }

        // 过滤掉控制字符
        fileName = fileName.replaceAll("[\\p{Cntrl}]", "");

        // 过滤掉 ".." 路径
        fileName = fileName.replaceAll("\\.{2,}", "");

        // 去掉文件名开头的 ".."
        fileName = fileName.replaceAll("^\\.+/", "");

        // 仅保留文件名中最后一个 "."（无扩展名时不重复拼接）
        int lastDot = fileName.lastIndexOf('.');
        if (lastDot > 0) {
            String baseName = fileName.substring(0, lastDot).replace(".", "");
            String ext = fileName.substring(lastDot);
            fileName = baseName + ext;
        }

        return fileName;
    }

    /**
     * 校验两个文件的内容 MD5 是否一致
     *
     * @param file1 文件 1
     * @param file2 文件 2
     * @return 内容一致返回 true
     */
    public static boolean check(File file1, File file2) {
        String md51 = getMd5(file1);
        String md52 = getMd5(file2);
        return md51 != null && md51.equalsIgnoreCase(md52);
    }

    /**
     * 校验两个 MD5 摘要字符串是否一致（忽略大小写）
     *
     * @param file1Md5 文件 1 的 MD5
     * @param file2Md5 文件 2 的 MD5
     * @return 一致返回 true
     */
    public static boolean check(String file1Md5, String file2Md5) {
        return file1Md5 != null && file1Md5.equalsIgnoreCase(file2Md5);
    }

    /**
     * 流式计算文件的 32 位小写 MD5 摘要，避免大文件一次性读入内存导致 OOM
     *
     * @param file 目标文件
     * @return 32 位十六进制 MD5 字符串；文件无效或读取失败时返回 null
     */
    public static String getMd5(File file) {
        if (file == null || !file.isFile()) {
            return null;
        }
        try (InputStream in = Files.newInputStream(file.toPath())) {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = in.read(buffer)) != -1) {
                md.update(buffer, 0, bytesRead);
            }
            byte[] digest = md.digest();
            char[] hexDigits = {'0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'};
            char[] chars = new char[digest.length * 2];
            int k = 0;
            for (byte b : digest) {
                chars[k++] = hexDigits[(b >>> 4) & 0xf];
                chars[k++] = hexDigits[b & 0xf];
            }
            return new String(chars);
        } catch (Exception e) {
            log.error("计算文件 MD5 失败: {}", file.getAbsolutePath(), e);
            return null;
        }
    }

    private static void copyStream(InputStream input, OutputStream output) throws IOException {
        byte[] buffer = new byte[8192];
        int bytesRead;
        while ((bytesRead = input.read(buffer)) != -1) {
            output.write(buffer, 0, bytesRead);
        }
    }
}
