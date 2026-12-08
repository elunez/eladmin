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
package vip.eladmin.common.utils;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.core.env.Environment;
import java.util.ArrayList;
import java.util.List;

/**
 * Spring ApplicationContext 静态持有工具类，用于在非 Spring 托管类中获取 Bean、读取配置与注册上下文就绪回调
 *
 * @author Jie
 * @date 2019-01-07
 */
@Slf4j
@SuppressWarnings({"unchecked", "all"})
public class SpringBeanHolder implements ApplicationContextAware, DisposableBean {

    private static volatile ApplicationContext applicationContext = null;
    private static final List<CallBack> CALL_BACKS = new ArrayList<>();
    private static boolean addCallback = true;

    /**
     * 按 Bean 名称从 ApplicationContext 中获取 Bean
     */
    public static <T> T getBean(String name) {
        assertContextInjected();
        return (T) applicationContext.getBean(name);
    }

    /**
     * 按类型从 ApplicationContext 中获取 Bean
     */
    public static <T> T getBean(Class<T> requiredType) {
        assertContextInjected();
        return applicationContext.getBean(requiredType);
    }

    /**
     * 获取 SpringBoot 配置信息，属性不存在时回退为默认值
     *
     * @param property     属性 key
     * @param defaultValue 默认值
     * @param requiredType 返回类型
     * @return 配置值或默认值
     */
    public static <T> T getProperties(String property, T defaultValue, Class<T> requiredType) {
        try {
            return getBean(Environment.class).getProperty(property, requiredType, defaultValue);
        } catch (Exception ignored) {
            return defaultValue;
        }
    }

    /**
     * 获取 SpringBoot 字符串配置信息
     *
     * @param property 属性 key
     * @return 配置值
     */
    public static String getProperties(String property) {
        return getProperties(property, null, String.class);
    }

    /**
     * 获取指定类型的 SpringBoot 配置信息
     *
     * @param property     属性 key
     * @param requiredType 返回类型
     * @return 配置值
     */
    public static <T> T getProperties(String property, Class<T> requiredType) {
        return getProperties(property, null, requiredType);
    }

    /**
     * 注册 Spring 容器就绪后的回调；若容器已完成初始化则立即执行
     *
     * @param callBack 回调实例
     */
    public static void addCallBacks(CallBack callBack) {
        if (callBack == null) {
            return;
        }
        boolean executeNow = false;
        synchronized (SpringBeanHolder.class) {
            if (addCallback) {
                log.debug("SpringBeanHolder 暂存回调: {}", callBack.getCallBackName());
                CALL_BACKS.add(callBack);
            } else {
                executeNow = true;
            }
        }
        if (executeNow) {
            log.debug("ApplicationContext 已就绪，立即执行回调: {}", callBack.getCallBackName());
            callBack.executor();
        }
    }

    /**
     * 检查 ApplicationContext 是否已注入
     */
    private static void assertContextInjected() {
        if (applicationContext == null) {
            throw new IllegalStateException("applicationContext 属性未注入，请在 Spring 容器中注册 SpringBeanHolder。");
        }
    }

    /**
     * 清除静态持有的 ApplicationContext 与回调状态
     */
    private static void clearHolder() {
        log.debug("清除 SpringBeanHolder 中的 ApplicationContext: {}", applicationContext);
        synchronized (SpringBeanHolder.class) {
            applicationContext = null;
            CALL_BACKS.clear();
            addCallback = true;
        }
    }

    @Override
    public void destroy() {
        SpringBeanHolder.clearHolder();
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        List<CallBack> pendingCallbacks;
        synchronized (SpringBeanHolder.class) {
            if (SpringBeanHolder.applicationContext != null) {
                log.warn("SpringBeanHolder 中的 ApplicationContext 被覆盖，原有上下文为: {}", SpringBeanHolder.applicationContext);
            }
            SpringBeanHolder.applicationContext = applicationContext;
            pendingCallbacks = new ArrayList<>(CALL_BACKS);
            CALL_BACKS.clear();
            addCallback = false;
        }
        for (CallBack callBack : pendingCallbacks) {
            try {
                callBack.executor();
            } catch (Exception e) {
                log.error("执行 SpringBeanHolder 回调失败: {}", callBack.getCallBackName(), e);
            }
        }
    }

    /**
     * Spring 上下文初始化完成后的回调接口
     */
    public interface CallBack {

        /**
         * 回调执行方法
         */
        void executor();

        /**
         * 获取本回调任务名称
         *
         * @return 回调标识
         */
        default String getCallBackName() {
            return Thread.currentThread().getId() + ":" + this.getClass().getName();
        }
    }
}
