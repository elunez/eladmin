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
package vip.eladmin.maint.service.impl;

import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.DateUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.maint.model.entity.App;
import vip.eladmin.maint.model.entity.Deploy;
import vip.eladmin.maint.model.entity.DeployHistory;
import vip.eladmin.maint.model.entity.ServerDeploy;
import vip.eladmin.maint.model.resp.DeployExportVo;
import vip.eladmin.maint.repository.DeployRepository;
import vip.eladmin.maint.service.DeployHistoryService;
import vip.eladmin.maint.service.DeployService;
import vip.eladmin.maint.service.ServerDeployService;
import vip.eladmin.maint.model.resp.AppDto;
import vip.eladmin.maint.model.resp.DeployDto;
import vip.eladmin.maint.model.resp.DeployHistoryDto;
import vip.eladmin.maint.model.query.DeployQueryCriteria;
import vip.eladmin.maint.model.resp.ServerDeployDto;
import vip.eladmin.maint.convert.DeployMapper;
import vip.eladmin.maint.utils.DeployFilePaths;
import vip.eladmin.maint.utils.ExecuteShellUtil;
import vip.eladmin.maint.utils.ScpClientUtil;
import vip.eladmin.maint.websocket.MsgType;
import vip.eladmin.maint.websocket.SocketMsg;
import vip.eladmin.maint.websocket.WebSocketServer;
import vip.eladmin.common.utils.ExcelUtil;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.common.utils.PageUtil;
import vip.eladmin.common.utils.QueryHelp;
import vip.eladmin.common.utils.SecurityUtils;
import vip.eladmin.common.utils.ValidationUtil;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * @author zhanghouying
 * @date 2019-08-24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeployServiceImpl implements DeployService {

	private final DeployRepository deployRepository;
	private final DeployMapper deployMapper;
	private final ServerDeployService serverDeployService;
	private final DeployHistoryService deployHistoryService;
	/**
	 * 循环次数
	 */
	private final Integer count = 30;


	@Override
	public PageResult<DeployDto> queryAll(DeployQueryCriteria criteria, Pageable pageable) {
		Page<Deploy> page = deployRepository.findAll((root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root, criteria, criteriaBuilder), pageable);
		return PageUtil.toPage(page.map(deployMapper::toDto));
	}

	@Override
	public List<DeployDto> queryAll(DeployQueryCriteria criteria) {
		return deployMapper.toDto(deployRepository.findAll((root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root, criteria, criteriaBuilder)));
	}

	@Override
	public DeployDto findById(Long id) {
		Deploy deploy = deployRepository.findById(id).orElseGet(Deploy::new);
		ValidationUtil.isNull(deploy.getId(), "Deploy", "id", id);
		return deployMapper.toDto(deploy);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void create(Deploy resources) {
		deployRepository.save(resources);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void update(Deploy resources) {
		Deploy deploy = deployRepository.findById(resources.getId()).orElseGet(Deploy::new);
		ValidationUtil.isNull(deploy.getId(), "Deploy", "id", resources.getId());
		deploy.copy(resources);
		deployRepository.save(deploy);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void delete(Set<Long> ids) {
		for (Long id : ids) {
			deployRepository.deleteById(id);
		}
	}

	@Override
	public void deploy(String fileSavePath, Long id) {
		deployApp(fileSavePath, id);
	}

	/**
	 * @param fileSavePath 本机路径
	 * @param id ID
	 */
	private void deployApp(String fileSavePath, Long id) {
		DeployDto deployment = findById(id);
		if (deployment == null) {
			throw new BadRequestException("部署信息不存在");
		}
		AppDto app = deployment.getApp();
		if (app == null) {
			throw new BadRequestException("包对应应用信息不存在");
		}
		Integer port = app.getPort();
		String deployScript = app.getDeployScript();
		if (port == null || port < 1 || port > 65535 || deployScript == null || deployScript.trim().isEmpty()) {
			throw new BadRequestException("应用端口或部署脚本配置无效");
		}

		String appName = DeployFilePaths.appName(app.getName());
		String uploadPath = DeployFilePaths.directory(app.getUploadPath());
		String deployPath = DeployFilePaths.directory(app.getDeployPath());
		String backupPath = DeployFilePaths.directory(app.getBackupPath());
		String deployedFile = DeployFilePaths.application(deployPath, appName);
		String backupAppPath = DeployFilePaths.application(backupPath, appName);
		if (backupAppPath.startsWith(deployedFile + "/") || backupAppPath.equals(deployedFile)) {
			throw new BadRequestException("备份目录不能位于待备份的应用文件或目录内");
		}

		Set<ServerDeployDto> servers = deployment.getDeploys();
		validateServers(servers);
		String directories = DeployFilePaths.shellArgument(uploadPath) + " "
				+ DeployFilePaths.shellArgument(deployPath) + " " + DeployFilePaths.shellArgument(backupPath);
		String deployedFileArgument = DeployFilePaths.shellArgument(deployedFile);
		for (ServerDeployDto server : servers) {
			String ip = server.getIp();
			ExecuteShellUtil shell = new ExecuteShellUtil(ip, server.getAccount(), server.getPassword(), server.getPort());
			try {
				if (shell.executeWithExitStatus("mkdir -p -- " + directories) != 0) {
					throw new BadRequestException("创建远程部署目录失败");
				}
				int existing = shell.executeWithExitStatus("test -e " + deployedFileArgument + " || test -L " + deployedFileArgument);
				if (existing != 0 && existing != 1) {
					throw new BadRequestException("检查远程应用文件失败");
				}

				ScpClientUtil scpClient = new ScpClientUtil(ip, server.getPort(), server.getAccount(), server.getPassword());
				sendMsg("上传文件到服务器 " + HtmlUtils.htmlEscape(ip) + "<br>目录 " + HtmlUtils.htmlEscape(uploadPath), MsgType.INFO);
				scpClient.putFile(fileSavePath, uploadPath);
				if (existing == 0) {
					sendMsg("停止原来应用", MsgType.INFO);
					stopApp(port, shell);
					sendMsg("备份原来应用", MsgType.INFO);
					backupApp(shell, ip, deployedFile, backupAppPath, appName, id);
				}

				sendMsg("部署应用", MsgType.INFO);
				shell.execute(deployScript);
				sleep(3);
				sendMsg("应用部署中，请耐心等待部署结果，或者稍后手动查看部署状态", MsgType.INFO);
				boolean running = false;
				for (int i = 0; i < count; i++) {
					running = checkIsRunningStatus(port, shell);
					if (running) {
						break;
					}
					sleep(6);
				}
				StringBuilder message = new StringBuilder("服务器:").append(HtmlUtils.htmlEscape(Objects.toString(server.getName(), "")))
						.append("<br>应用:").append(HtmlUtils.htmlEscape(appName));
				sendResultMsg(running, message);
			} finally {
				shell.close();
			}
		}
	}

	private void validateServers(Set<ServerDeployDto> servers) {
		if (servers == null || servers.isEmpty()) {
			throw new BadRequestException("部署未关联服务器");
		}
		if (servers.stream().anyMatch(server -> server == null || server.getIp() == null || server.getIp().trim().isEmpty()
				|| server.getPort() == null || server.getPort() < 1 || server.getPort() > 65535
				|| server.getAccount() == null || server.getAccount().trim().isEmpty())) {
			throw new BadRequestException("部署关联的服务器配置无效");
		}
	}

	private void sleep(int second) {
		try {
			Thread.sleep(second * 1000);
		} catch (InterruptedException e) {
			log.error(e.getMessage(),e);
		}
	}

	private void backupApp(ExecuteShellUtil shell, String ip, String deployedFile, String backupAppPath, String appName, Long id) {
		Timestamp backupTime = Timestamp.from(Instant.now().truncatedTo(ChronoUnit.SECONDS));
		String version = DateUtil.format(backupTime, DatePattern.PURE_DATETIME_PATTERN);
		String versionPath = backupAppPath + "/" + version;
		String backupCommand = "mkdir -p -- " + DeployFilePaths.shellArgument(backupAppPath)
				+ " && mkdir -- " + DeployFilePaths.shellArgument(versionPath)
				+ " && mv -T -- " + DeployFilePaths.shellArgument(deployedFile)
				+ " " + DeployFilePaths.shellArgument(versionPath + "/" + appName);
		if (shell.executeWithExitStatus(backupCommand) != 0) {
			throw new BadRequestException("备份原应用失败，已中止部署");
		}

		DeployHistory deployHistory = new DeployHistory();
		deployHistory.setAppName(appName);
		deployHistory.setDeployUser(SecurityUtils.getCurrentUsername());
		deployHistory.setIp(ip);
		deployHistory.setDeployId(id);
		deployHistory.setDeployDate(backupTime);
		deployHistoryService.create(deployHistory);
	}

	/**
	 * 停App
	 *
	 * @param port 端口
	 * @param executeShellUtil /
	 */
	private void stopApp(int port, ExecuteShellUtil executeShellUtil) {
		//发送停止命令
		executeShellUtil.execute(String.format("lsof -i :%d|grep -v \"PID\"|awk '{print \"kill -9\",$2}'|sh", port));

	}

	/**
	 * 指定端口程序是否在运行
	 *
	 * @param port 端口
	 * @param executeShellUtil /
	 * @return true 正在运行  false 已经停止
	 */
	private boolean checkIsRunningStatus(int port, ExecuteShellUtil executeShellUtil) {
		String result = executeShellUtil.executeForResult(String.format("fuser -n tcp %d", port));
		return result.indexOf("/tcp:")>0;
	}

	private void sendMsg(String msg, MsgType msgType) {
		try {
			WebSocketServer.sendInfo(new SocketMsg(msg, msgType), "deploy");
		} catch (IOException e) {
			log.error(e.getMessage(),e);
		}
	}

	@Override
	public String serverStatus(Deploy resources) {
		if (resources == null || resources.getId() == null || resources.getId() < 1) {
			throw new BadRequestException("请选择要查询的部署");
		}
		DeployDto deployment = findById(resources.getId());
		AppDto app = deployment.getApp();
		if (app == null || app.getPort() == null || app.getPort() < 1 || app.getPort() > 65535) {
			throw new BadRequestException("应用端口配置无效");
		}
		Set<ServerDeployDto> serverDeploys = deployment.getDeploys();
		validateServers(serverDeploys);
		for (ServerDeployDto serverDeploy : serverDeploys) {
			ExecuteShellUtil executeShellUtil = new ExecuteShellUtil(
					serverDeploy.getIp(), serverDeploy.getAccount(), serverDeploy.getPassword(), serverDeploy.getPort());
			try {
				StringBuilder sb = new StringBuilder();
				sb.append("服务器:").append(HtmlUtils.htmlEscape(Objects.toString(serverDeploy.getName(), "")))
						.append("<br>应用:").append(HtmlUtils.htmlEscape(Objects.toString(app.getName(), "")));
				boolean result = checkIsRunningStatus(app.getPort(), executeShellUtil);
				if (result) {
					sb.append("<br>正在运行");
					sendMsg(sb.toString(), MsgType.INFO);
				} else {
					sb.append("<br>已停止!");
					sendMsg(sb.toString(), MsgType.ERROR);
				}
				log.info(sb.toString());
			} finally {
				executeShellUtil.close();
			}
		}
		return "执行完毕";
	}

	@Override
	public String startServer(Long deployId) {
		if (deployId == null || deployId < 1) {
			throw new BadRequestException("请选择要启动的部署");
		}
		DeployDto deployment = findById(deployId);
		AppDto app = deployment.getApp();
		if (app == null) {
			throw new BadRequestException("应用信息不存在");
		}
		Integer port = app.getPort();
		String startScript = app.getStartScript();
		if (port == null || port < 1 || port > 65535 || startScript == null || startScript.trim().isEmpty()) {
			throw new BadRequestException("应用端口或启动脚本配置无效");
		}

		Set<ServerDeployDto> servers = deployment.getDeploys();
		validateServers(servers);

		for (ServerDeployDto server : servers) {
			ExecuteShellUtil shell = new ExecuteShellUtil(
					server.getIp(), server.getAccount(), server.getPassword(), server.getPort());
			try {
				StringBuilder resultMessage = new StringBuilder("服务器:");
				resultMessage.append(HtmlUtils.htmlEscape(Objects.toString(server.getName(), "")))
						.append("<br>应用:").append(HtmlUtils.htmlEscape(Objects.toString(app.getName(), "")));
				// 防止重复启动，先停止该应用。
				stopApp(port, shell);
				sendMsg("下发启动命令", MsgType.INFO);
				shell.execute(startScript);
				sleep(3);
				sendMsg("应用启动中，请耐心等待启动结果，或者稍后手动查看运行状态", MsgType.INFO);
				boolean running = false;
				for (int i = 0; i < count; i++) {
					running = checkIsRunningStatus(port, shell);
					if (running) {
						break;
					}
					sleep(6);
				}
				sendResultMsg(running, resultMessage);
				log.info(resultMessage.toString());
			} finally {
				shell.close();
			}
		}
		return "执行完毕";
	}

	/**
	 * 停止服务（仅信任数据库中的部署、应用端口与受管服务器配置）
	 * @param resources 部署请求对象（仅使用 id）
	 * @return 执行结果
	 */
	@Override
	public String stopServer(Deploy resources) {
		if (resources == null || resources.getId() == null || resources.getId() < 1) {
			throw new BadRequestException("请选择要停止的部署");
		}
		DeployDto deployment = findById(resources.getId());
		AppDto app = deployment.getApp();
		if (app == null || app.getPort() == null || app.getPort() < 1 || app.getPort() > 65535) {
			throw new BadRequestException("应用端口配置无效");
		}
		Set<ServerDeployDto> deploys = deployment.getDeploys();
		validateServers(deploys);
		for (ServerDeployDto deploy : deploys) {
			ExecuteShellUtil executeShellUtil = new ExecuteShellUtil(
					deploy.getIp(), deploy.getAccount(), deploy.getPassword(), deploy.getPort());
			try {
				StringBuilder sb = new StringBuilder();
				sb.append("服务器:").append(HtmlUtils.htmlEscape(Objects.toString(deploy.getName(), "")))
						.append("<br>应用:").append(HtmlUtils.htmlEscape(Objects.toString(app.getName(), "")));
				sendMsg("下发停止命令", MsgType.INFO);
				// 停止应用
				stopApp(app.getPort(), executeShellUtil);
				sleep(1);
				boolean result = checkIsRunningStatus(app.getPort(), executeShellUtil);
				if (result) {
					sb.append("<br>关闭失败!");
					sendMsg(sb.toString(), MsgType.ERROR);
				} else {
					sb.append("<br>关闭成功!");
					sendMsg(sb.toString(), MsgType.INFO);
				}
				log.info(sb.toString());
			} finally {
				executeShellUtil.close();
			}
		}
		return "执行完毕";
	}

	@Override
	public String serverReduction(String historyId) {
		DeployHistoryDto history = deployHistoryService.findById(historyId);
		if (history == null || history.getDeployId() == null || history.getDeployDate() == null
				|| history.getIp() == null || history.getIp().trim().isEmpty()) {
			throw new BadRequestException("备份记录不存在或不完整");
		}
		DeployDto deployment = findById(history.getDeployId());
		AppDto app = deployment.getApp();
		String ip = history.getIp();
		if (app == null || !Objects.equals(app.getName(), history.getAppName())
				|| deployment.getDeploys() == null
				|| deployment.getDeploys().stream().noneMatch(server -> ip.equals(server.getIp()))) {
			throw new BadRequestException("备份记录与当前部署的应用或服务器不匹配");
		}

		Integer port = app.getPort();
		String startScript = app.getStartScript();
		if (port == null || port < 1 || port > 65535 || startScript == null || startScript.trim().isEmpty()) {
			throw new BadRequestException("应用端口或启动脚本配置无效");
		}

		String appName = history.getAppName();
		String version = DateUtil.format(history.getDeployDate(), DatePattern.PURE_DATETIME_PATTERN);
		String source = DeployFilePaths.shellArgument(
				DeployFilePaths.application(app.getBackupPath(), appName) + "/" + version + "/" + appName);
		String target = DeployFilePaths.shellArgument(DeployFilePaths.application(app.getDeployPath(), appName));
		String workDirectory = DeployFilePaths.directory(app.getDeployPath()) + "/.eladmin-restore-" + UUID.randomUUID();
		String work = DeployFilePaths.shellArgument(workDirectory);
		String prepared = DeployFilePaths.shellArgument(workDirectory + "/new");
		String previous = DeployFilePaths.shellArgument(workDirectory + "/previous");

		ExecuteShellUtil shell = getExecuteShellUtil(ip);
		boolean workCreated = false;
		boolean cleanup = true;
		try {
			if (shell.executeWithExitStatus("test -e " + source + " && mkdir -m 700 -- " + work) != 0) {
				throw new BadRequestException("备份文件不存在或无法创建还原目录");
			}
			workCreated = true;
			if (shell.executeWithExitStatus("cp -R -- " + source + " " + prepared) != 0) {
				throw new BadRequestException("复制备份失败，应用文件未变更");
			}

			sendMsg("停止原来应用", MsgType.INFO);
			stopApp(port, shell);
			sendMsg("还原应用", MsgType.INFO);
			// 备份复制成功后才替换应用，替换失败时尝试恢复原文件。
			cleanup = false;
			String replace = "if test -e " + target + " || test -L " + target + "; then mv -T -- "
					+ target + " " + previous + " || exit 1; fi; "
					+ "mv -T -- " + prepared + " " + target + " && exit 0; "
					+ "if test -e " + previous + " || test -L " + previous + "; then mv -T -- "
					+ previous + " " + target + " || exit 2; fi; exit 1";
			if (shell.executeWithExitStatus(replace) != 0) {
				throw new BadRequestException("替换应用失败，已保留远程还原目录");
			}

			sendMsg("启动应用", MsgType.INFO);
			shell.execute(startScript);
			sendMsg("应用启动中，请耐心等待启动结果，或者稍后手动查看启动状态", MsgType.INFO);
			boolean result = false;
			for (int i = 0; i < count; i++) {
				result = checkIsRunningStatus(port, shell);
				if (result) {
					break;
				}
				sleep(6);
			}
			cleanup = result;
			sendResultMsg(result, new StringBuilder("服务器:").append(HtmlUtils.htmlEscape(ip))
					.append("<br>应用:").append(HtmlUtils.htmlEscape(appName)));
			return "";
		} finally {
			try {
				if (workCreated && cleanup && shell.executeWithExitStatus("rm -rf -- " + work) != 0) {
					log.warn("清理部署还原目录 {} 失败，备份记录 ID: {}", workDirectory, historyId);
				} else if (workCreated && !cleanup) {
					log.warn("保留部署还原目录 {}，备份记录 ID: {}", workDirectory, historyId);
				}
			} finally {
				shell.close();
			}
		}
	}

	private ExecuteShellUtil getExecuteShellUtil(String ip) {
		ServerDeployDto serverDeployDTO = serverDeployService.findByIp(ip);
		if (serverDeployDTO == null) {
			sendMsg("IP对应服务器信息不存在：" + ip, MsgType.ERROR);
			throw new BadRequestException("IP对应服务器信息不存在：" + ip);
		}
		return new ExecuteShellUtil(ip, serverDeployDTO.getAccount(), serverDeployDTO.getPassword(),serverDeployDTO.getPort());
	}

	private void sendResultMsg(boolean result, StringBuilder sb) {
		if (result) {
			sb.append("<br>启动成功!");
			sendMsg(sb.toString(), MsgType.INFO);
		} else {
			sb.append("<br>启动失败!");
			sendMsg(sb.toString(), MsgType.ERROR);
		}
	}

	@Override
	public void download(List<DeployDto> queryAll, HttpServletResponse response) throws IOException {
		List<DeployExportVo> list = new ArrayList<>();
		for (DeployDto deployDto : queryAll) {
			DeployExportVo vo = new DeployExportVo();
			vo.setAppName(deployDto.getApp() == null ? "" : deployDto.getApp().getName());
			vo.setServers(deployDto.getServers());
			vo.setCreateTime(deployDto.getCreateTime());
			list.add(vo);
		}
		ExcelUtil.exportExcel(list, DeployExportVo.class, response);
	}
}
