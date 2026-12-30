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

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import vip.eladmin.common.annotation.Log;
import vip.eladmin.common.model.LogRecordEvent;
import vip.eladmin.common.utils.JsonUtils;
import vip.eladmin.common.utils.RequestHolder;
import vip.eladmin.common.utils.SecurityUtils;
import vip.eladmin.common.utils.StringUtils;
import vip.eladmin.common.utils.ThrowableUtil;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 操作日志 AOP 切面，拦截标注 {@link vip.eladmin.common.annotation.Log} 的方法并发布日志事件
 *
 * @author Zheng Jie
 * @date 2018-11-24
 */
@Component
@Aspect
public class LogAspect {

    /**
     * 定义敏感字段集合（按小写匹配并递归脱敏）
     */
    private static final Set<String> SENSITIVE_KEYS = new HashSet<>(Arrays.asList(
            "password", "pwd", "pass", "oldpass", "newpass",
            "privatekey", "secretkey", "accesskey", "token", "jdbcurl",
            "configvalue"
    ));

    private final ApplicationEventPublisher eventPublisher;

    public LogAspect(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    /**
     * 配置日志切入点
     */
    @Pointcut("@annotation(vip.eladmin.common.annotation.Log)")
    public void logPointcut() {
        // 切入点声明方法，无方法体
    }

    /**
     * 环绕通知：使用局部计时变量统一记录正常与异常日志，避免 ThreadLocal 泄漏与嵌套调用冲突
     *
     * @param joinPoint 切点连接对象
     * @return 目标方法返回值
     */
    @Around("logPointcut()")
    public Object logAround(ProceedingJoinPoint joinPoint) throws Throwable {
        long startTime = System.currentTimeMillis();
        try {
            Object result = joinPoint.proceed();
            publishLog(joinPoint, "INFO", System.currentTimeMillis() - startTime, null);
            return result;
        } catch (Throwable e) {
            publishLog(joinPoint, "ERROR", System.currentTimeMillis() - startTime, ThrowableUtil.getStackTrace(e));
            throw e;
        }
    }

    /**
     * 在主线程提取请求上下文与脱敏参数元数据后发布领域事件，避免异步线程访问脱离请求周期的入参或懒加载实体
     */
    private void publishLog(ProceedingJoinPoint joinPoint, String logType, long costTime, String exceptionDetail) {
        HttpServletRequest request = RequestHolder.getHttpServletRequest();
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        Log aopLog = method.getAnnotation(Log.class);

        String methodName = joinPoint.getTarget().getClass().getName() + "." + signature.getName() + "()";
        ObjectNode params = getParameter(method, joinPoint.getArgs());

        String username = getUsername();
        if (StringUtils.isBlank(username)) {
            JsonNode usernameNode = params.get("username");
            if (usernameNode != null && usernameNode.isString()) {
                username = usernameNode.asString();
            }
        }

        LogRecordEvent event = LogRecordEvent.builder()
                .logType(logType)
                .time(costTime)
                .method(methodName)
                .params(JsonUtils.toJson(params))
                .description(aopLog != null ? aopLog.value() : "")
                .username(username)
                .requestIp(StringUtils.getIp(request))
                .browser(StringUtils.getBrowser(request))
                .exceptionDetail(exceptionDetail)
                .build();
        eventPublisher.publishEvent(event);
    }

    /**
     * 根据方法和传入的参数获取请求参数
     */
    private static ObjectNode getParameter(Method method, Object[] args) {
        ObjectNode params = JsonUtils.createObjectNode();
        Parameter[] parameters = method.getParameters();
        for (int i = 0; i < parameters.length; i++) {
            if (args[i] instanceof MultipartFile) {
                continue;
            }
            if (args[i] instanceof HttpServletResponse) {
                continue;
            }
            if (args[i] instanceof HttpServletRequest) {
                continue;
            }
            RequestBody requestBody = parameters[i].getAnnotation(RequestBody.class);
            if (requestBody != null) {
                JsonNode json = JsonUtils.valueToTree(args[i]);
                if (json instanceof ArrayNode) {
                    params.set("reqBodyList", json);
                } else if (json instanceof ObjectNode) {
                    params.setAll((ObjectNode) json);
                } else if (json != null && !json.isNull()) {
                    params.set(parameters[i].getName(), json);
                }
            } else {
                String key = parameters[i].getName();
                params.set(key, JsonUtils.valueToTree(args[i]));
            }
        }
        // 递归脱敏所有敏感字段
        maskSensitiveFields(params);
        return params;
    }

    /**
     * 递归脱敏 JSON 对象和数组中的敏感凭据字段
     */
    private static void maskSensitiveFields(JsonNode node) {
        if (node instanceof ObjectNode obj) {
            for (String key : new ArrayList<>(obj.propertyNames())) {
                if (key != null && SENSITIVE_KEYS.contains(key.toLowerCase(Locale.ROOT))) {
                    obj.put(key, "******");
                } else {
                    maskSensitiveFields(obj.get(key));
                }
            }
        } else if (node instanceof ArrayNode array) {
            for (JsonNode item : array) {
                maskSensitiveFields(item);
            }
        }
    }

    /**
     * 获取当前认证用户名，未登录时返回空字符串
     *
     * @return 当前用户名
     */
    public String getUsername() {
        try {
            return SecurityUtils.getCurrentUsername();
        } catch (Exception e) {
            return "";
        }
    }
}
