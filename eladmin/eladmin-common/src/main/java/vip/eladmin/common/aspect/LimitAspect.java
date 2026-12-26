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
package vip.eladmin.common.aspect;

import cn.hutool.core.util.ObjUtil;
import vip.eladmin.common.annotation.Limit;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.utils.RequestHolder;
import vip.eladmin.common.utils.StringUtils;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import jakarta.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import vip.eladmin.common.enums.LimitType;

/**
 * 基于 Redis Lua 脚本的接口访问频率限流切面
 *
 * @author /
 */
@Aspect
@Component
public class LimitAspect {

    private static final Logger logger = LoggerFactory.getLogger(LimitAspect.class);
    private static final RedisScript<Long> LIMIT_SCRIPT = new DefaultRedisScript<>(buildLuaScript(), Long.class);

    private final RedisTemplate<Object, Object> redisTemplate;

    public LimitAspect(RedisTemplate<Object, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * 声明标注 {@link Limit} 注解的方法切入点
     */
    @Pointcut("@annotation(vip.eladmin.common.annotation.Limit)")
    public void pointcut() {
    }

    /**
     * 环绕拦截请求，通过 Redis 原子计数校验是否触发限流阈值
     */
    @Around("pointcut()")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        HttpServletRequest request = RequestHolder.getHttpServletRequest();
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method signatureMethod = signature.getMethod();
        Limit limit = signatureMethod.getAnnotation(Limit.class);
        LimitType limitType = limit.limitType();
        String key = resolveLimitKey(limit, limitType, signatureMethod, request);
        String uri = request == null || request.getRequestURI() == null
                ? "" : request.getRequestURI().replace("/", "_");

        List<Object> keys = Collections.singletonList(StringUtils.join(limit.prefix(), "_", key, "_", uri));

        Long count = redisTemplate.execute(LIMIT_SCRIPT, keys, limit.count(), limit.period());
        if (ObjUtil.isNotNull(count) && count <= limit.count()) {
            logger.info("第{}次访问key为 {}，描述为 [{}] 的接口", count, keys, limit.name());
            return joinPoint.proceed();
        } else {
            throw new BadRequestException(HttpStatus.TOO_MANY_REQUESTS, "请求过于频繁，请稍后再试");
        }
    }

    /**
     * 解析限流键：IP 模式下无论是否显式配置 {@code key} 均绑定直连来源 IP，避免退化为全局限流
     */
    private String resolveLimitKey(Limit limit, LimitType limitType, Method signatureMethod, HttpServletRequest request) {
        String customKey = limit.key();
        if (limitType == LimitType.IP) {
            String remoteIp = StringUtils.getRemoteIp(request);
            return StringUtils.isEmpty(customKey) ? remoteIp : customKey + "_" + remoteIp;
        }
        return StringUtils.isEmpty(customKey) ? signatureMethod.getName() : customKey;
    }

    /**
     * 构造固定窗口计数限流 Lua 脚本
     */
    private static String buildLuaScript() {
        return "local c" +
                "\nc = redis.call('get',KEYS[1])" +
                "\nif c and tonumber(c) > tonumber(ARGV[1]) then" +
                "\nreturn c;" +
                "\nend" +
                "\nc = redis.call('incr',KEYS[1])" +
                "\nif tonumber(c) == 1 then" +
                "\nredis.call('expire',KEYS[1],ARGV[2])" +
                "\nend" +
                "\nreturn c;";
    }
}
