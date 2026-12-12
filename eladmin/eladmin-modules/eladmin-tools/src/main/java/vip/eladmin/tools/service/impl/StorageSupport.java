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

import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.utils.FileUtil;
import vip.eladmin.common.utils.StringUtils;
import java.util.Locale;

/**
 * 存储文件名校验与 MIME 解析公共辅助类
 */
final class StorageSupport {

    static final int MAX_NAME_LENGTH = 255;
    static final int MAX_MIME_LENGTH = 128;

    private StorageSupport() {
    }

    /**
     * 剥离上传原始文件名可能携带的路径前缀
     */
    static String extractOriginalFileName(String originalFilename) {
        if (StringUtils.isBlank(originalFilename)) {
            return "";
        }
        String trimmed = originalFilename.trim();
        int sep = Math.max(trimmed.lastIndexOf('/'), trimmed.lastIndexOf('\\'));
        return sep >= 0 ? trimmed.substring(sep + 1).trim() : trimmed;
    }

    /**
     * 构造并校验上传时的展示文件名（确保有后缀的文件保留后缀，允许返回空以便后续回退）
     */
    static String resolveCreateDisplayName(String customName, String originalFilename, String suffix) {
        String ext = suffix == null ? "" : suffix.toLowerCase(Locale.ROOT);
        String trimmedCustom = StringUtils.trim(customName);
        if (StringUtils.isNotBlank(trimmedCustom)) {
            rejectPathSeparator(trimmedCustom);
            String finalName;
            if (StringUtils.isNotBlank(ext)) {
                String dotExt = "." + ext;
                if (trimmedCustom.toLowerCase(Locale.ROOT).endsWith(dotExt)) {
                    String baseName = trimmedCustom.substring(0, trimmedCustom.length() - dotExt.length()).trim();
                    if (StringUtils.isBlank(baseName)) {
                        throw new BadRequestException("文件名不能为空");
                    }
                    finalName = baseName + dotExt;
                } else {
                    finalName = trimmedCustom + dotExt;
                }
            } else {
                finalName = trimmedCustom;
            }
            if (finalName.length() > MAX_NAME_LENGTH) {
                throw new BadRequestException("文件名最多 255 个字符");
            }
            return finalName;
        }
        String cleanOriginal = extractOriginalFileName(originalFilename);
        if (cleanOriginal.length() > MAX_NAME_LENGTH) {
            throw new BadRequestException("文件名最多 255 个字符");
        }
        return cleanOriginal;
    }

    /**
     * 校验并返回编辑后的完整文件名（禁止修改已有后缀和包含路径分隔符）
     */
    static String normalizeUpdatedName(String rawName, String expectedSuffix) {
        String trimmed = StringUtils.trim(rawName);
        if (StringUtils.isBlank(trimmed) || trimmed.length() > MAX_NAME_LENGTH) {
            throw new BadRequestException("请输入文件名，最多 255 个字符");
        }
        rejectPathSeparator(trimmed);
        String ext = StringUtils.trimToEmpty(expectedSuffix).toLowerCase(Locale.ROOT);
        if (StringUtils.isNotBlank(ext)) {
            String dotExt = "." + ext;
            if (!trimmed.toLowerCase(Locale.ROOT).endsWith(dotExt)) {
                throw new BadRequestException("不允许修改文件后缀，请保持 " + dotExt);
            }
            String baseName = trimmed.substring(0, trimmed.length() - dotExt.length()).trim();
            if (StringUtils.isBlank(baseName)) {
                throw new BadRequestException("文件名不能为空");
            }
            return baseName + dotExt;
        }
        return trimmed;
    }

    /**
     * 格式化导出展示文件名（兼容未带后缀的历史记录）
     */
    static String formatDisplayName(String name, String suffix) {
        if (StringUtils.isBlank(name) || StringUtils.isBlank(suffix)) {
            return name;
        }
        String dotExt = "." + suffix.toLowerCase(Locale.ROOT);
        return name.toLowerCase(Locale.ROOT).endsWith(dotExt) ? name : name + dotExt;
    }

    /**
     * 解析并截断 MIME 类型
     */
    static String resolveMimeType(String filename, String contentType) {
        String mimeType = FileUtil.getMimeType(filename);
        if (StringUtils.isBlank(mimeType)) {
            mimeType = StringUtils.trimToEmpty(contentType);
            int semicolon = mimeType.indexOf(';');
            if (semicolon >= 0) {
                mimeType = mimeType.substring(0, semicolon).trim();
            }
        }
        if (StringUtils.isBlank(mimeType)) {
            return "";
        }
        return mimeType.length() > MAX_MIME_LENGTH ? mimeType.substring(0, MAX_MIME_LENGTH) : mimeType;
    }

    private static void rejectPathSeparator(String name) {
        if (name.indexOf('/') >= 0 || name.indexOf('\\') >= 0) {
            throw new BadRequestException("文件名不能包含路径分隔符");
        }
    }
}
