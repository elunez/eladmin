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
package vip.eladmin.system.auth.service;

import cn.hutool.crypto.digest.DigestUtil;
import lombok.AllArgsConstructor;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.websocket.WebSocketServer;
import vip.eladmin.system.auth.config.SecurityProperties;
import vip.eladmin.system.model.resp.OnlineUserExportVo;
import vip.eladmin.system.auth.token.TokenProvider;
import vip.eladmin.system.model.resp.JwtUserDto;
import vip.eladmin.system.model.resp.OnlineSession;
import vip.eladmin.system.model.resp.OnlineUserDto;
import vip.eladmin.common.utils.ExcelUtil;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.common.utils.PageUtil;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.common.utils.StringUtils;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * @author Zheng Jie
 * @date 2019年10月26日21:56:27
 */
@Service
@AllArgsConstructor
public class OnlineUserService {

    private final SecurityProperties properties;
    private final TokenProvider tokenProvider;
    private final RedisUtils redisUtils;
    private final UserCacheManager userCacheManager;

    /**
     * 保存在线用户信息
     * @param jwtUserDto /
     * @param token /
     * @param request /
     */
    public void save(JwtUserDto jwtUserDto, String token, HttpServletRequest request){
        String dept = jwtUserDto.getUser().getDept() == null ? "" : jwtUserDto.getUser().getDept().getName();
        String ip = StringUtils.getIp(request);
        String sessionId = tokenProvider.getSessionId(token);
        String browser = StringUtils.getBrowser(request);
        String address = StringUtils.getCityInfo(ip);
        OnlineUserDto user = new OnlineUserDto(sessionId, jwtUserDto.getUsername(), jwtUserDto.getUser().getNickName(),
                dept, browser, ip, address, new Date());
        OnlineSession session = new OnlineSession(user, DigestUtil.sha256Hex(token));
        String key = tokenProvider.sessionKey(sessionId);
        if (!redisUtils.set(key, session, properties.getTokenValidityInSeconds(), TimeUnit.MILLISECONDS)) {
            throw new BadRequestException(HttpStatus.SERVICE_UNAVAILABLE, "无法保存在线会话，请稍后重试");
        }
        // 仅在登录时复核。若改密下线早于这次会话写入，立即撤销刚保存的会话。
        if (!userCacheManager.isCurrent(jwtUserDto)) {
            redisUtils.del(key);
            throw new BadRequestException("账号信息已变更，请重新登录");
        }
    }

    /**
     * 查询全部数据
     * @param username /
     * @param pageable /
     * @return /
     */
    public PageResult<OnlineUserDto> getAll(String username, Pageable pageable){
        List<OnlineUserDto> onlineUserDtos = getAll(username);
        return PageUtil.toPage(
                PageUtil.paging(pageable.getPageNumber(),pageable.getPageSize(), onlineUserDtos),
                onlineUserDtos.size()
        );
    }

    /**
     * 查询全部数据，不分页
     * @param username /
     * @return /
     */
    public List<OnlineUserDto> getAll(String username){
        String prefix = tokenProvider.sessionKeyPrefix();
        List<OnlineUserDto> users = new ArrayList<>();
        for (String key : redisUtils.scan(prefix + "*")) {
            if (!key.startsWith(prefix)) {
                continue;
            }
            OnlineSession session = redisUtils.get(key, OnlineSession.class);
            if (session == null || session.getUser() == null) {
                continue;
            }
            OnlineUserDto user = session.getUser();
            if (StringUtils.isBlank(username) || user.getUserName().contains(username)) {
                users.add(user);
            }
        }
        users.sort(Comparator.comparing(OnlineUserDto::getLoginTime).reversed());
        return users;
    }

    /**
     * 注销当前 Token 对应的在线会话
     */
    public void logout(String token) {
        String loginKey = tokenProvider.loginKey(token);
        if (loginKey != null && matchesToken(loginKey, token)) {
            redisUtils.del(loginKey);
            WebSocketServer.closeSession(tokenProvider.getSessionId(token));
        }
    }

    /**
     * 校验给定 Token 与 Redis 中在线会话摘要是否一致
     */
    public boolean matchesToken(String loginKey, String token) {
        OnlineSession session = redisUtils.get(loginKey, OnlineSession.class);
        String savedHash = session == null ? null : session.getTokenHash();
        return savedHash != null && MessageDigest.isEqual(savedHash.getBytes(StandardCharsets.US_ASCII),
                DigestUtil.sha256Hex(token).getBytes(StandardCharsets.US_ASCII));
    }

    /**
     * 按会话标识集合批量踢出在线用户
     */
    public void kickOutSessions(Set<String> sessionIds) {
        sessionIds.forEach(sessionId -> {
            redisUtils.del(tokenProvider.sessionKey(sessionId));
            WebSocketServer.closeSession(sessionId);
        });
    }

    /**
     * 导出
     * @param all /
     * @param response /
     * @throws IOException /
     */
    public void download(List<OnlineUserDto> all, HttpServletResponse response) throws IOException {
        List<OnlineUserExportVo> list = new ArrayList<>();
        for (OnlineUserDto user : all) {
            OnlineUserExportVo vo = new OnlineUserExportVo();
            vo.setUserName(user.getUserName());
            vo.setDept(user.getDept());
            vo.setIp(user.getIp());
            vo.setAddress(user.getAddress());
            vo.setBrowser(user.getBrowser());
            vo.setLoginTime(user.getLoginTime());
            list.add(vo);
        }
        ExcelUtil.exportExcel(list, OnlineUserExportVo.class, response);
    }

    /**
     * 强制下线指定用户名的全部在线会话
     */
    public void kickOutForUsername(String username) {
        if (StringUtils.isBlank(username)) {
            return;
        }
        String prefix = tokenProvider.sessionKeyPrefix(username);
        for (String key : redisUtils.scan(prefix + "*", true)) {
            if (key.startsWith(prefix)) {
                redisUtils.del(key);
                WebSocketServer.closeSession(key.substring(tokenProvider.sessionKeyPrefix().length()));
            }
        }
    }
}
