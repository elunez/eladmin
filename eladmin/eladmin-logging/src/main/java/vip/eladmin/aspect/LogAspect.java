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
package vip.eladmin.aspect;

import vip.eladmin.domain.SysLog;
import vip.eladmin.service.SysLogService;
import vip.eladmin.service.impl.SysLogServiceImpl;
import vip.eladmin.utils.RequestHolder;
import vip.eladmin.utils.SecurityUtils;
import vip.eladmin.utils.StringUtils;
import vip.eladmin.utils.ThrowableUtil;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.stereotype.Component;
import javax.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;

/**
 * 操作日志 AOP 切面，拦截标注 {@link vip.eladmin.annotation.Log} 的方法并记录耗时与异常堆栈
 *
 * @author Zheng Jie
 * @date 2018-11-24
 */
@Component
@Aspect
public class LogAspect {

    private final SysLogService sysLogService;

    public LogAspect(SysLogService sysLogService) {
        this.sysLogService = sysLogService;
    }

    /**
     * 配置日志切入点
     */
    @Pointcut("@annotation(vip.eladmin.annotation.Log)")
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
            SysLog sysLog = new SysLog("INFO", System.currentTimeMillis() - startTime);
            saveLog(joinPoint, sysLog);
            return result;
        } catch (Throwable e) {
            SysLog sysLog = new SysLog("ERROR", System.currentTimeMillis() - startTime);
            sysLog.setExceptionDetail(ThrowableUtil.getStackTrace(e).getBytes(StandardCharsets.UTF_8));
            saveLog(joinPoint, sysLog);
            throw e;
        }
    }

    /**
     * 在主线程提取请求上下文与参数元数据后再异步落库，避免异步线程访问脱离请求周期的入参
     */
    private void saveLog(ProceedingJoinPoint joinPoint, SysLog sysLog) {
        HttpServletRequest request = RequestHolder.getHttpServletRequest();
        SysLogServiceImpl.populateRequestMetadata(joinPoint, sysLog);
        sysLogService.save(getUsername(), StringUtils.getBrowser(request), StringUtils.getIp(request), null, sysLog);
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
