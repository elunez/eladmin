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
package vip.eladmin.modules.maint.util;

import vip.eladmin.exception.BadRequestException;

public final class DeployFilePaths {
    private DeployFilePaths() {
    }

    public static String application(String baseDirectory, String appName) {
        return directory(baseDirectory) + "/" + appName(appName);
    }

    public static String appName(String appName) {
        if (appName == null || appName.trim().isEmpty() || ".".equals(appName) || "..".equals(appName)
                || appName.indexOf('/') >= 0 || appName.indexOf('\\') >= 0
                || appName.indexOf(';') >= 0 || appName.indexOf('|') >= 0 || appName.indexOf('&') >= 0
                || appName.chars().anyMatch(Character::isISOControl)) {
            throw new BadRequestException("应用文件名不合法");
        }
        return appName;
    }

    public static String directory(String value) {
        if (value == null || value.indexOf('\\') >= 0 || value.chars().anyMatch(Character::isISOControl)) {
            throw new BadRequestException("部署目录不合法");
        }
        String directory = value.replaceAll("/{2,}", "/").replaceFirst("/+$", "");
        if (!("/opt".equals(directory) || directory.startsWith("/opt/")
                || "/home".equals(directory) || directory.startsWith("/home/"))) {
            throw new BadRequestException("部署目录必须位于 /opt 或 /home");
        }
        for (String segment : directory.split("/")) {
            if (".".equals(segment) || "..".equals(segment)) {
                throw new BadRequestException("部署目录不能包含当前目录或上级目录");
            }
        }
        return directory;
    }

    public static String shellArgument(String value) {
        return "'" + value.replace("'", "'\"'\"'") + "'";
    }
}
