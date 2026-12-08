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
package vip.eladmin.maint.utils;

import ch.ethz.ssh2.Connection;
import ch.ethz.ssh2.SCPClient;
import lombok.extern.slf4j.Slf4j;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.utils.StringUtils;
import java.io.IOException;

/**
 * 基于 SCP 协议的远程文件传输工具类
 *
 * @author ZhangHouYing
 * @date 2019-08-10 10:06
 */
@Slf4j
public class ScpClientUtil {

	private static final int CONNECT_TIMEOUT_MS = 10_000;
	private static final int KEX_TIMEOUT_MS = 10_000;

	private final String ip;
	private final int port;
	private final String username;
	private final String password;

	public ScpClientUtil(String ip, int port, String username, String password) {
		this.ip = ip;
		this.port = port;
		this.username = username;
		this.password = password;
	}

	/**
	 * 从远程服务器下载文件到本地目标目录
	 *
	 * @param remoteFile           远程文件绝对路径
	 * @param localTargetDirectory 本地保存目录
	 */
	public void getFile(String remoteFile, String localTargetDirectory) {
		Connection conn = new Connection(ip, port);
		try {
			conn.connect(null, CONNECT_TIMEOUT_MS, KEX_TIMEOUT_MS);
			if (!conn.authenticateWithPassword(username, password)) {
				throw new BadRequestException("下载文件失败，服务器认证未通过");
			}
			SCPClient client = new SCPClient(conn);
			client.get(remoteFile, localTargetDirectory);
		} catch (IOException ex) {
			log.error("下载远程文件失败: {}", remoteFile, ex);
			throw new BadRequestException("下载远程文件失败");
		} finally {
			conn.close();
		}
	}

	/**
	 * 上传本地文件到远程目标目录（保持原文件名）
	 */
	public void putFile(String localFile, String remoteTargetDirectory) {
		putFile(localFile, null, remoteTargetDirectory);
	}

	/**
	 * 上传本地文件到远程目标目录并指定远程文件名（默认权限 0600）
	 */
	public void putFile(String localFile, String remoteFileName, String remoteTargetDirectory) {
		putFile(localFile, remoteFileName, remoteTargetDirectory, null);
	}

	/**
	 * 上传本地文件到远程目标目录并指定文件名与 POSIX 权限模式
	 */
	public void putFile(String localFile, String remoteFileName, String remoteTargetDirectory, String mode) {
		String directoryArgument = DeployFilePaths.shellArgument(DeployFilePaths.directory(remoteTargetDirectory));
		Connection conn = new Connection(ip, port);
		try {
			conn.connect(null, CONNECT_TIMEOUT_MS, KEX_TIMEOUT_MS);
			if (!conn.authenticateWithPassword(username, password)) {
				throw new BadRequestException("上传文件失败，服务器认证未通过");
			}
			SCPClient client = new SCPClient(conn);
			if (StringUtils.isBlank(mode)) {
				mode = "0600";
			}
			// SCP 库会把目录参数拼接到远程命令中
			if (remoteFileName == null) {
				client.put(localFile, directoryArgument);
			} else {
				client.put(localFile, remoteFileName, directoryArgument, mode);
			}
		} catch (IOException ex) {
			log.error("上传部署文件失败", ex);
			throw new BadRequestException("上传部署文件失败");
		} finally {
			conn.close();
		}
	}
}
