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
package me.zhengjie.utils.datascope;

import java.util.function.Supplier;

/**
 * 数据权限过滤防重入与显式跳过上下文（支持嵌套调用）。
 * 定时任务或系统内部查询如需跳过 @DataScope 过滤，可使用 DataScopeContextHolder.runIgnore(...)。
 */
public final class DataScopeContextHolder {

    private static final ThreadLocal<Integer> IGNORE_DEPTH = new ThreadLocal<>();

    private DataScopeContextHolder() {
    }

    /**
     * 判断当前线程是否处于忽略数据权限过滤状态
     *
     * @return true 表示跳过数据权限过滤
     */
    public static boolean isIgnored() {
        Integer depth = IGNORE_DEPTH.get();
        return depth != null && depth > 0;
    }

    /**
     * 在忽略数据权限过滤的上下文中执行带返回值的回调（支持嵌套）
     *
     * @param supplier 待执行逻辑
     * @param <T>      返回值类型
     * @return 回调执行结果
     */
    public static <T> T runIgnore(Supplier<T> supplier) {
        enterIgnore();
        try {
            return supplier.get();
        } finally {
            exitIgnore();
        }
    }

    /**
     * 在忽略数据权限过滤的上下文中执行无返回值回调（支持嵌套）
     *
     * @param runnable 待执行逻辑
     */
    public static void runIgnore(Runnable runnable) {
        enterIgnore();
        try {
            runnable.run();
        } finally {
            exitIgnore();
        }
    }

    /**
     * 递增当前线程忽略嵌套深度
     */
    private static void enterIgnore() {
        Integer depth = IGNORE_DEPTH.get();
        IGNORE_DEPTH.set(depth == null ? 1 : depth + 1);
    }

    /**
     * 递减当前线程忽略嵌套深度，归零时清理 ThreadLocal 防止内存泄漏
     */
    private static void exitIgnore() {
        Integer depth = IGNORE_DEPTH.get();
        if (depth == null || depth <= 1) {
            IGNORE_DEPTH.remove();
        } else {
            IGNORE_DEPTH.set(depth - 1);
        }
    }
}
