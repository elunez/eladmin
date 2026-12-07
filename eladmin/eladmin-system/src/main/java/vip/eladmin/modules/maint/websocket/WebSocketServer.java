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
package vip.eladmin.modules.maint.websocket;

import com.alibaba.fastjson2.JSON;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import vip.eladmin.modules.security.config.SecurityProperties;
import vip.eladmin.modules.security.security.TokenProvider;
import vip.eladmin.modules.security.service.OnlineUserService;
import vip.eladmin.utils.SpringBeanHolder;
import vip.eladmin.utils.StringUtils;

import javax.websocket.*;
import javax.websocket.server.PathParam;
import javax.websocket.server.ServerEndpoint;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * 运维部署实时消息推送 WebSocket 服务端点
 *
 * @author ZhangHouYing
 * @date 2019-08-10 15:46
 */
@ServerEndpoint("/webSocket/{sid}")
@Slf4j
@Component
public class WebSocketServer {

	/**
	 * 线程安全 Set，存放已通过鉴权的客户端 WebSocket 会话
	 */
	private static final CopyOnWriteArraySet<WebSocketServer> webSocketSet = new CopyOnWriteArraySet<>();

	/**
	 * 与当前客户端的连接会话
	 */
	private Session session;

	/**
	 * 业务通道标识 sid
	 */
	private String sid = "";

	/**
	 * 连接建立时校验在线会话 Token，未认证连接直接拒绝
	 */
	@OnOpen
	public void onOpen(Session session, @PathParam("sid") String sid) {
		if (!authenticate(session)) {
			try {
				session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "未授权访问"));
			} catch (IOException e) {
				log.debug("关闭未授权 WebSocket 会话异常: {}", e.getMessage());
			}
			return;
		}
		this.session = session;
		this.sid = sid == null ? "" : sid;
		// 先赋值 sid 再加入集合，确保 hashCode/equals 一致性
		webSocketSet.add(this);
	}

	/**
	 * 连接关闭时从在线集合中移除当前会话
	 */
	@OnClose
	public void onClose() {
		webSocketSet.remove(this);
	}

	/**
	 * 收到客户端消息后仅记录日志，禁止客户端触发全员广播
	 *
	 * @param message 客户端发送过来的消息
	 */
	@OnMessage
	public void onMessage(String message, Session session) {
		log.debug("收到来自 {} 的 WebSocket 消息（已忽略广播）", sid);
	}

	/**
	 * 连接异常回调，清理当前会话
	 */
	@OnError
	public void onError(Session session, Throwable error) {
		webSocketSet.remove(this);
		log.error("WebSocket 发生错误", error);
	}

	/**
	 * 校验握手请求中的 token 查询参数是否对应有效在线会话
	 */
	private boolean authenticate(Session session) {
		try {
			Map<String, List<String>> params = session.getRequestParameterMap();
			List<String> tokens = params == null ? null : params.get("token");
			if (tokens == null || tokens.isEmpty() || StringUtils.isBlank(tokens.get(0))) {
				return false;
			}
			String rawToken = tokens.get(0).trim();
			SecurityProperties securityProperties = SpringBeanHolder.getBean(SecurityProperties.class);
			String prefix = securityProperties.getTokenStartWith();
			if (StringUtils.isNotBlank(prefix) && rawToken.startsWith(prefix)) {
				rawToken = rawToken.substring(prefix.length()).trim();
			}
			TokenProvider tokenProvider = SpringBeanHolder.getBean(TokenProvider.class);
			OnlineUserService onlineUserService = SpringBeanHolder.getBean(OnlineUserService.class);
			String loginKey = tokenProvider.loginKey(rawToken);
			return loginKey != null && onlineUserService.matchesToken(loginKey, rawToken);
		} catch (Exception e) {
			log.warn("WebSocket 鉴权失败: {}", e.getMessage());
			return false;
		}
	}

	/**
	 * 线程安全地向当前会话推送文本消息
	 */
	private void sendMessage(String message) throws IOException {
		Session currentSession = this.session;
		if (currentSession == null || !currentSession.isOpen()) {
			return;
		}
		synchronized (currentSession) {
			if (currentSession.isOpen()) {
				currentSession.getBasicRemote().sendText(message);
			}
		}
	}

	/**
	 * 按 sid 推送服务端自定义消息
	 *
	 * @param socketMsg 消息载荷
	 * @param sid       目标通道标识，为 null 时推送给所有已鉴权会话
	 */
	public static void sendInfo(SocketMsg socketMsg, String sid) throws IOException {
		String message = JSON.toJSONString(socketMsg);
		log.info("推送消息到 {}，推送内容: {}", sid, message);
		for (WebSocketServer item : webSocketSet) {
			try {
				if (sid == null || sid.equals(item.sid)) {
					item.sendMessage(message);
				}
			} catch (IOException ignored) {
			}
		}
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (o == null || getClass() != o.getClass()) {
			return false;
		}
		WebSocketServer that = (WebSocketServer) o;
		return Objects.equals(session, that.session) &&
				Objects.equals(sid, that.sid);
	}

	@Override
	public int hashCode() {
		return Objects.hash(session, sid);
	}
}
