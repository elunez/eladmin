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

import org.apache.commons.lang3.StringUtils;

import java.util.Objects;

/**
 * 将任务配置中的名称和参数形式绑定到一个显式指定的回调。
 */
public final class QuartzTaskRegistration {

    final String beanName;
    final String methodName;
    final boolean takesArgument;
    private final StringAction action;

    private QuartzTaskRegistration(String beanName, String methodName, boolean takesArgument, StringAction action) {
        if (StringUtils.isBlank(beanName) || StringUtils.isBlank(methodName)) {
            throw new IllegalArgumentException("注册任务必须提供 Bean 名称和方法名称");
        }
        this.beanName = beanName;
        this.methodName = methodName;
        this.takesArgument = takesArgument;
        this.action = Objects.requireNonNull(action);
    }

    public static QuartzTaskRegistration withoutArguments(String beanName, String methodName, NoArgsAction action) {
        Objects.requireNonNull(action);
        return new QuartzTaskRegistration(beanName, methodName, false, ignored -> action.run());
    }

    public static QuartzTaskRegistration withStringArgument(String beanName, String methodName, StringAction action) {
        return new QuartzTaskRegistration(beanName, methodName, true, action);
    }

    void invoke(String params) throws Exception {
        action.run(params);
    }

    @FunctionalInterface
    public interface NoArgsAction {
        void run() throws Exception;
    }

    @FunctionalInterface
    public interface StringAction {
        void run(String params) throws Exception;
    }
}
