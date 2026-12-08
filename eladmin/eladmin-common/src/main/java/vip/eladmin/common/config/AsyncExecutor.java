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
package vip.eladmin.common.config;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * Spring 异步线程池统一配置，托管生命周期、优雅停机、MDC 日志上下文透传与异步异常兜底
 *
 * @author Zheng Jie
 * @date 2023-06-08
 */
@Slf4j
@EnableAsync
@Configuration
public class AsyncExecutor implements AsyncConfigurer {

    private static final int AWAIT_TERMINATION_SECONDS = 60;

    @Value("${task.pool.core-pool-size:10}")
    private int corePoolSize;

    @Value("${task.pool.max-pool-size:30}")
    private int maxPoolSize;

    @Value("${task.pool.keep-alive-seconds:60}")
    private int keepAliveSeconds;

    @Value("${task.pool.queue-capacity:50}")
    private int queueCapacity;

    @Value("${task.async-pool.core-pool-size:4}")
    private int taskCorePoolSize;

    @Value("${task.async-pool.max-pool-size:8}")
    private int taskMaxPoolSize;

    @Value("${task.async-pool.keep-alive-seconds:60}")
    private int taskKeepAliveSeconds;

    @Value("${task.async-pool.queue-capacity:50}")
    private int taskQueueCapacity;

    /**
     * 默认异步线程池（供 {@code @Async} 与主业务异步操作使用），由 Spring 托管并在停机时优雅排空任务
     *
     * @return ThreadPoolTaskExecutor
     */
    @Primary
    @Bean("elAsync")
    public ThreadPoolTaskExecutor elAsync() {
        return buildExecutor("el-async-", corePoolSize, maxPoolSize, keepAliveSeconds, queueCapacity);
    }

    /**
     * 提供 {@link AsyncConfigurer} 默认异步执行器，直接复用 Spring 托管的 {@link #elAsync()} Bean
     */
    @Override
    public Executor getAsyncExecutor() {
        return elAsync();
    }

    /**
     * 统一捕获 {@code void} 返回值异步方法中的未处理异常（不打印入参防止敏感凭据泄露）
     */
    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (ex, method, params) ->
                log.error("异步任务执行异常，方法: {}.{}()",
                        method.getDeclaringClass().getName(), method.getName(), ex);
    }

    /**
     * 独立耗时任务线程池，可通过 {@code @Async("taskAsync")} 或 {@code @Qualifier("taskAsync")} 注入使用
     *
     * @return ThreadPoolTaskExecutor
     */
    @Bean("taskAsync")
    public ThreadPoolTaskExecutor taskAsync() {
        return buildExecutor("el-task-", taskCorePoolSize, taskMaxPoolSize, taskKeepAliveSeconds, taskQueueCapacity);
    }

    /**
     * 构建统一规范的托管有界线程池（含下界保护、CallerRunsPolicy、MDC 透传与优雅停机）
     */
    private ThreadPoolTaskExecutor buildExecutor(String threadNamePrefix, int core, int max, int keepAlive, int queue) {
        int safeCore = Math.max(1, core);
        int safeMax = Math.max(safeCore, max);
        int safeKeepAlive = Math.max(0, keepAlive);
        int safeQueue = Math.max(1, queue);

        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(safeCore);
        executor.setMaxPoolSize(safeMax);
        executor.setKeepAliveSeconds(safeKeepAlive);
        executor.setQueueCapacity(safeQueue);
        executor.setThreadNamePrefix(threadNamePrefix);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setTaskDecorator(mdcTaskDecorator());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(AWAIT_TERMINATION_SECONDS);
        return executor;
    }

    /**
     * 透传提交线程的 SLF4J MDC 上下文到异步线程，执行结束后恢复现场防止线程复用污染
     */
    private TaskDecorator mdcTaskDecorator() {
        return runnable -> {
            Map<String, String> callerContext = MDC.getCopyOfContextMap();
            return () -> {
                Map<String, String> previous = MDC.getCopyOfContextMap();
                try {
                    if (callerContext != null) {
                        MDC.setContextMap(callerContext);
                    } else {
                        MDC.clear();
                    }
                    runnable.run();
                } finally {
                    if (previous != null) {
                        MDC.setContextMap(previous);
                    } else {
                        MDC.clear();
                    }
                }
            };
        };
    }
}
