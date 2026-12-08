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
package vip.eladmin.common.config.web;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.MultipartConfigFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.unit.DataSize;
import javax.servlet.MultipartConfigElement;
import java.io.File;

/**
 * Multipart 文件上传临时目录与大小上限配置
 *
 * @date 2018-12-28
 * @author <a href="https://blog.csdn.net/llibin1024530411/article/details/79474953">...</a>
 */
@Slf4j
@Configuration
public class MultipartConfig {

    @Value("${file.maxSize:100}")
    private long maxFileSizeMb;

    /**
     * 配置文件上传临时路径及单文件/单请求大小上限
     */
    @Bean
    MultipartConfigElement multipartConfigElement() {
        MultipartConfigFactory factory = new MultipartConfigFactory();
        String location = System.getProperty("user.home") + "/.eladmin/file/tmp";
        File tmpFile = new File(location);
        if (!tmpFile.exists() && !tmpFile.mkdirs()) {
            log.warn("创建文件上传临时目录失败: {}", location);
        }
        factory.setLocation(location);
        long safeMaxMb = Math.max(1L, maxFileSizeMb);
        factory.setMaxFileSize(DataSize.ofMegabytes(safeMaxMb));
        factory.setMaxRequestSize(DataSize.ofMegabytes(safeMaxMb));
        return factory.createMultipartConfig();
    }
}
