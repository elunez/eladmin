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
package me.zhengjie.modules.quartz.task;

import me.zhengjie.exception.BadRequestException;
import me.zhengjie.modules.quartz.domain.QuartzJob;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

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

    public boolean isRegistered(QuartzJob job) {
        return find(job.getBeanName(), job.getMethodName(), job.getParams()) != null;
    }

    public void validate(QuartzJob job) {
        requireRegistration(job.getBeanName(), job.getMethodName(), job.getParams());
    }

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
