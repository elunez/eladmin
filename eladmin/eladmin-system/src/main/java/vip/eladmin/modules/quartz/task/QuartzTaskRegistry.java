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
package vip.eladmin.modules.quartz.task;

import vip.eladmin.exception.BadRequestException;
import vip.eladmin.modules.quartz.domain.QuartzJob;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

/**
 * Quartz 允许执行的任务方法白名单注册中心（替代任意反射调用）
 */
@Component
public class QuartzTaskRegistry {

    private final Map<List<String>, QuartzTaskRegistration> noArgsTasks = new HashMap<>();
    private final Map<List<String>, QuartzTaskRegistration> stringArgumentTasks = new HashMap<>();

    public QuartzTaskRegistry(List<QuartzTaskRegistration> registrations) {
        for (QuartzTaskRegistration registration : registrations) {
            Map<List<String>, QuartzTaskRegistration> tasks = registration.takesArgument ? stringArgumentTasks : noArgsTasks;
            List<String> key = Arrays.asList(registration.beanName, registration.methodName);
            if (tasks.putIfAbsent(key, registration) != null) {
                throw new IllegalStateException("任务方法重复注册：" + registration.beanName + "." + registration.methodName);
            }
        }
    }

    /**
     * 判断定时任务配置是否已在白名单注册中心登记
     */
    public boolean isRegistered(QuartzJob job) {
        return find(job.getBeanName(), job.getMethodName(), job.getParams()) != null;
    }

    /**
     * 校验定时任务是否已注册，未注册或参数不匹配时抛出业务异常
     */
    public void validate(QuartzJob job) {
        requireRegistration(job.getBeanName(), job.getMethodName(), job.getParams());
    }

    /**
     * 将定时任务解析为可执行的 Callable 回调
     */
    public Callable<Void> resolve(QuartzJob job) {
        String params = job.getParams();
        QuartzTaskRegistration registration = requireRegistration(job.getBeanName(), job.getMethodName(), params);
        return () -> {
            registration.invoke(params);
            return null;
        };
    }

    private QuartzTaskRegistration requireRegistration(String beanName, String methodName, String params) {
        QuartzTaskRegistration registration = find(beanName, methodName, params);
        if (registration == null) {
            throw new BadRequestException("任务方法未注册，或参数与注册方式不匹配");
        }
        return registration;
    }

    private QuartzTaskRegistration find(String beanName, String methodName, String params) {
        Map<List<String>, QuartzTaskRegistration> tasks = StringUtils.isNotBlank(params) ? stringArgumentTasks : noArgsTasks;
        return tasks.get(Arrays.asList(beanName, methodName));
    }
}
