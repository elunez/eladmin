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
package vip.eladmin.modules.quartz.config;

import vip.eladmin.modules.quartz.task.QuartzTaskRegistration;
import vip.eladmin.modules.quartz.task.TestTask;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Quartz 定时任务显式白名单注册配置
 */
@Configuration(proxyBeanMethods = false)
public class QuartzTasksConfig {

    /**
     * 注册无参示例任务 testTask.run
     */
    @Bean
    public QuartzTaskRegistration testTaskRun(TestTask task) {
        return QuartzTaskRegistration.withoutArguments("testTask", "run", task::run);
    }

    /**
     * 注册单字符串参数示例任务 testTask.run1
     */
    @Bean
    public QuartzTaskRegistration testTaskRun1(TestTask task) {
        return QuartzTaskRegistration.withStringArgument("testTask", "run1", task::run1);
    }

    /**
     * 注册无参示例任务 testTask.run2
     */
    @Bean
    public QuartzTaskRegistration testTaskRun2(TestTask task) {
        return QuartzTaskRegistration.withoutArguments("testTask", "run2", task::run2);
    }
}
