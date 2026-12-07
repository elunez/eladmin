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

import cn.hutool.core.io.IoUtil;
import com.jcraft.jsch.ChannelExec;
import com.jcraft.jsch.ChannelShell;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.Session;
import lombok.extern.slf4j.Slf4j;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Vector;

/**
 * 基于 JSch 的远程 SSH Shell 命令执行工具类
 *
 * @author ZhangHouYing
 * @date 2019/8/10
 */
@Slf4j
public class ExecuteShellUtil {

	private static final long EXEC_TIMEOUT_MILLIS = 60_000L;

	private Vector<String> stdout;

	Session session;

	/**
	 * 创建并建立到目标主机的 SSH 会话
	 */
	public ExecuteShellUtil(final String ipAddress, final String username, final String password, int port) {
		try {
			JSch jsch = new JSch();
			session = jsch.getSession(username, ipAddress, port);
			session.setPassword(password);
			session.setConfig("StrictHostKeyChecking", "no");
			session.connect(3000);
		} catch (Exception e) {
			log.error(e.getMessage(), e);
		}
	}

	/**
	 * 通过交互式 Shell 通道执行远程命令并收集标准输出
	 *
	 * @param command 待执行的 Shell 命令
	 * @return 0 表示执行完成，-1 表示执行异常
	 */
	public int execute(final String command) {
		int returnCode = 0;
		ChannelShell channel = null;
		PrintWriter printWriter = null;
		BufferedReader input = null;
		stdout = new Vector<>();
		if (session == null || !session.isConnected()) {
			return -1;
		}
		try {
			channel = (ChannelShell) session.openChannel("shell");
			channel.connect(3000);
			input = new BufferedReader(new InputStreamReader(channel.getInputStream(), StandardCharsets.UTF_8));
			printWriter = new PrintWriter(new OutputStreamWriter(channel.getOutputStream(), StandardCharsets.UTF_8));
			printWriter.println(command);
			printWriter.println("exit");
			printWriter.flush();
			String line;
			while ((line = input.readLine()) != null) {
				stdout.add(line);
				log.debug("SSH stdout: {}", line);
			}
		} catch (Exception e) {
			log.error(e.getMessage(), e);
			return -1;
		} finally {
			IoUtil.close(printWriter);
			IoUtil.close(input);
			if (channel != null) {
				channel.disconnect();
			}
		}
		return returnCode;
	}

	/**
	 * 通过 Exec 通道执行单条命令并返回进程退出码（带超时与输出排空防护）
	 *
	 * @param command 待执行命令
	 * @return 进程退出码，超时或异常时返回 -1
	 */
	public int executeWithExitStatus(String command) {
		if (session == null || !session.isConnected()) {
			return -1;
		}
		ChannelExec channel = null;
		try {
			channel = (ChannelExec) session.openChannel("exec");
			channel.setCommand(command);
			channel.setInputStream(null);
			channel.setOutputStream(new ByteArrayOutputStream());
			channel.setErrStream(new ByteArrayOutputStream());
			channel.connect(3000);
			long deadline = System.currentTimeMillis() + EXEC_TIMEOUT_MILLIS;
			while (!channel.isClosed()) {
				if (System.currentTimeMillis() > deadline) {
					log.warn("远程命令执行超时（{}ms）", EXEC_TIMEOUT_MILLIS);
					return -1;
				}
				Thread.sleep(50);
			}
			return channel.getExitStatus();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return -1;
		} catch (JSchException e) {
			log.error("远程命令执行失败", e);
			return -1;
		} finally {
			if (channel != null) {
				channel.disconnect();
			}
		}
	}

	/**
	 * 关闭底层 SSH 会话连接
	 */
	public void close() {
		if (session != null) {
			session.disconnect();
		}
	}

	/**
	 * 执行远程命令并返回拼接后的输出文本
	 *
	 * @param command 待执行命令
	 * @return 拼接后的标准输出
	 */
	public String executeForResult(String command) {
		execute(command);
		StringBuilder sb = new StringBuilder();
		if (stdout != null) {
			for (String str : stdout) {
				sb.append(str);
			}
		}
		return sb.toString();
	}
}
