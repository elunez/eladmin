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
package vip.eladmin.common.config.properties;

import lombok.Data;
import vip.eladmin.common.constant.ElConstant;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 本地文件上传路径与大小限制配置属性
 *
 * @author Zheng Jie
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "file")
public class FileProperties {

    /** 文件大小限制（MB） */
    private Long maxSize;

    /** 头像大小限制（MB） */
    private Long avatarMaxSize;

    private ElPath mac;

    private ElPath linux;

    private ElPath windows;

    /**
     * 根据当前操作系统返回对应的文件存储路径配置
     */
    public ElPath getPath(){
        String os = System.getProperty("os.name");
        if(os.toLowerCase().startsWith(ElConstant.WIN)) {
            return windows;
        } else if(os.toLowerCase().startsWith(ElConstant.MAC)){
            return mac;
        }
        return linux;
    }

    @Data
    public static class ElPath{

        private String path;

        private String avatar;

        /**
         * 返回普通文件存储路径，自动展开前导 ~/ 为当前用户主目录
         */
        public String getPath() {
            return expandUserHome(path);
        }

        /**
         * 返回头像存储路径，自动展开前导 ~/ 为当前用户主目录
         */
        public String getAvatar() {
            return expandUserHome(avatar);
        }

        private static String expandUserHome(String raw) {
            if (raw != null && (raw.startsWith("~/") || raw.startsWith("~\\"))) {
                return System.getProperty("user.home") + raw.substring(1);
            }
            return raw;
        }
    }
}
