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
package vip.eladmin.gen.utils;

import org.apache.commons.configuration.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * sql字段转java
 *
 * @author Zheng Jie
 * @date 2019-01-03
 */
public class ColUtil {
    private static final Logger log = LoggerFactory.getLogger(ColUtil.class);
    private static volatile PropertiesConfiguration cachedConfig;

    /**
     * 转换 mysql 数据类型为 java 数据类型
     *
     * @param type 数据库字段类型
     * @return Java 类型名称
     */
    static String cloToJava(String type) {
        Configuration config = getConfig();
        if (config == null || type == null) {
            return null;
        }
        return config.getString(type);
    }

    /**
     * 获取并缓存代码生成类型映射配置（避免逐列重读磁盘）
     */
    public static PropertiesConfiguration getConfig() {
        if (cachedConfig == null) {
            synchronized (ColUtil.class) {
                if (cachedConfig == null) {
                    try {
                        cachedConfig = new PropertiesConfiguration("gen.properties");
                    } catch (ConfigurationException e) {
                        log.error(e.getMessage(), e);
                    }
                }
            }
        }
        return cachedConfig;
    }
}
