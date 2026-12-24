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

import cn.hutool.core.util.RandomUtil;
import vip.eladmin.system.auth.config.LoginProperties;
import vip.eladmin.common.constant.CacheKey;
import vip.eladmin.system.model.resp.JwtUserDto;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.common.utils.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import jakarta.annotation.Resource;
import java.util.Locale;

/**
 * @author Zheng Jie
 * @description 用户缓存管理
 * @date 2022-05-26
 **/
@Component
public class UserCacheManager {

    @Resource
    private RedisUtils redisUtils;
    @Value("${login.user-cache.idle-time}")
    private long idleTime;

    /**
     * 归一化用户名缓存键（去除首尾空白并按 {@link Locale#ROOT} 转小写，与登录风控键规则保持一致）
     *
     * @param userName 用户名
     * @return 归一化后的用户名，空白输入返回 {@code null}
     */
    public static String normalizeUsernameKey(String userName) {
        if (StringUtils.isBlank(userName)) {
            return null;
        }
        return userName.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * 返回用户缓存
     * @param userName 用户名
     * @return JwtUserDto
     */
    public JwtUserDto getUserCache(String userName) {
        String cacheUserName = normalizeUsernameKey(userName);
        if (cacheUserName != null) {
            // 获取数据，同时校验缓存内规范用户名与授权版本，直接拦截任何历史遗留的别名缓存条目
            JwtUserDto cached = redisUtils.get(LoginProperties.cacheKey + cacheUserName, JwtUserDto.class);
            if (cached != null && cached.getUser() != null
                    && cacheUserName.equals(normalizeUsernameKey(cached.getUsername()))
                    && cached.getAuthorizationRevision() == authorizationRevision(cached.getUser().getId())) {
                return cached;
            }
        }
        return null;
    }

    /**
     * 同步写入用户缓存到 Redis（避免异步写与 cleanUserCache 发生乱序竞态）
     * @param userName 用户名
     */
    public void addUserCache(String userName, JwtUserDto user) {
        // 始终以数据库规范用户名建键，防止因排序规则别名（如 ádmín -> admin）产生无法随规范名清理的别名缓存
        String canonicalUsername = (user != null && user.getUser() != null) ? user.getUsername() : null;
        String cacheUserName = normalizeUsernameKey(
                StringUtils.isNotBlank(canonicalUsername) ? canonicalUsername : userName);
        if (cacheUserName != null) {
            // 添加数据, 避免数据同时过期
            long time = idleTime + RandomUtil.randomInt(900, 1800);
            redisUtils.set(LoginProperties.cacheKey + cacheUserName, user, time);
        }
    }

    /**
     * 同步清理用户缓存信息（用户信息或权限变更时立即生效，避免与异步写入竞态）
     * @param userName 用户名
     */
    public void cleanUserCache(String userName) {
        String cacheUserName = normalizeUsernameKey(userName);
        if (cacheUserName != null) {
            // 清除数据
            redisUtils.del(LoginProperties.cacheKey + cacheUserName);
        }
    }

    public long authorizationRevision(Long userId) {
        Long revision = redisUtils.get(CacheKey.ROLE_AUTH_REVISION + userId, Long.class);
        return revision == null ? 0 : revision;
    }

    /** 使用同一版本隔离用户的权限、角色和菜单缓存，版本为 0 时沿用原键。 */
    public String authorizationCacheKey(String prefix, Long userId) {
        return authorizationCacheKey(prefix, userId, authorizationRevision(userId));
    }

    private String authorizationCacheKey(String prefix, Long userId, long revision) {
        return revision == 0 ? prefix + userId : prefix + userId + ":" + revision;
    }

    public void advanceAuthorizationRevision(Long userId) {
        // 提交后切换缓存版本，并发请求回填的旧角色只能写到旧版本。
        redisUtils.increment(CacheKey.ROLE_AUTH_REVISION + userId);
    }

    public void evictAuthorizationCaches(Long userId, String... prefixes) {
        long revision = authorizationRevision(userId);
        for (String prefix : prefixes) {
            redisUtils.del(authorizationCacheKey(prefix, userId, revision));
        }
    }

    /**
     * 在当前事务提交后执行回调；无活跃事务同步时立即执行。
     */
    public static void runAfterCommit(Runnable action) {
        if (action == null) {
            return;
        }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }
}
