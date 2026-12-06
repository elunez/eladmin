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

import lombok.Getter;
import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * 针对单个操作权限码解析后的数据范围上下文。
 * 明确区分全部（all）、受限（deptIds / self）与无权限（denied），不再使用空集合表示全部权限。
 */
@Getter
public final class ActionDataScope implements Serializable {

    private final String permission;
    private final Long operatorId;
    private final String operatorUsername;
    private final boolean all;
    private final boolean self;
    private final Set<Long> deptIds;

    private ActionDataScope(String permission, Long operatorId, String operatorUsername,
                            boolean all, boolean self, Set<Long> deptIds) {
        this.permission = permission;
        this.operatorId = operatorId;
        this.operatorUsername = operatorUsername;
        this.all = all;
        this.self = self;
        if (deptIds == null || deptIds.isEmpty()) {
            this.deptIds = Collections.emptySet();
        } else {
            this.deptIds = Collections.unmodifiableSet(new LinkedHashSet<>(deptIds));
        }
    }

    /**
     * 构造全部数据范围上下文（不含操作人用户名）
     *
     * @param permission 操作权限码
     * @param operatorId 当前操作人 ID
     * @return 全部范围的数据权限上下文
     */
    public static ActionDataScope all(String permission, Long operatorId) {
        return all(permission, operatorId, null);
    }

    /**
     * 构造全部数据范围上下文
     *
     * @param permission       操作权限码
     * @param operatorId       当前操作人 ID
     * @param operatorUsername 当前操作人用户名
     * @return 全部范围的数据权限上下文
     */
    public static ActionDataScope all(String permission, Long operatorId, String operatorUsername) {
        return new ActionDataScope(permission, operatorId, operatorUsername, true, false, Collections.emptySet());
    }

    /**
     * 构造拒绝访问（无数据权限）上下文（不含操作人用户名）
     *
     * @param permission 操作权限码
     * @param operatorId 当前操作人 ID
     * @return 拒绝访问的数据权限上下文
     */
    public static ActionDataScope denied(String permission, Long operatorId) {
        return denied(permission, operatorId, null);
    }

    /**
     * 构造拒绝访问（无数据权限）上下文
     *
     * @param permission       操作权限码
     * @param operatorId       当前操作人 ID
     * @param operatorUsername 当前操作人用户名
     * @return 拒绝访问的数据权限上下文
     */
    public static ActionDataScope denied(String permission, Long operatorId, String operatorUsername) {
        return new ActionDataScope(permission, operatorId, operatorUsername, false, false, Collections.emptySet());
    }

    /**
     * 构造受限数据范围上下文（不含操作人用户名）
     *
     * @param permission 操作权限码
     * @param operatorId 当前操作人 ID
     * @param deptIds    允许访问的部门 ID 集合
     * @param self       是否包含仅本人范围
     * @return 数据权限上下文；若部门集合为空且未命中本人范围则返回 denied
     */
    public static ActionDataScope of(String permission, Long operatorId, Set<Long> deptIds, boolean self) {
        return of(permission, operatorId, null, deptIds, self);
    }

    /**
     * 构造受限数据范围上下文
     *
     * @param permission       操作权限码
     * @param operatorId       当前操作人 ID
     * @param operatorUsername 当前操作人用户名
     * @param deptIds          允许访问的部门 ID 集合
     * @param self             是否包含仅本人范围
     * @return 数据权限上下文；若部门集合为空且未命中本人范围则返回 denied
     */
    public static ActionDataScope of(String permission, Long operatorId, String operatorUsername,
                                     Set<Long> deptIds, boolean self) {
        boolean hasDept = deptIds != null && !deptIds.isEmpty();
        boolean hasSelf = self && (operatorId != null || (operatorUsername != null && !operatorUsername.isEmpty()));
        if (!hasDept && !hasSelf) {
            return denied(permission, operatorId, operatorUsername);
        }
        return new ActionDataScope(permission, operatorId, operatorUsername, false, hasSelf, deptIds);
    }

    /**
     * 判断当前上下文是否无任何数据访问权限
     *
     * @return true 表示拒绝访问
     */
    public boolean isDenied() {
        return !all && !self && deptIds.isEmpty();
    }

    /**
     * 判断当前上下文是否包含部门维度的过滤集合
     *
     * @return true 表示存在允许访问的部门 ID 集合
     */
    public boolean hasDeptScope() {
        return !deptIds.isEmpty();
    }

    /**
     * 判断指定部门是否在允许范围内
     *
     * @param deptId 目标部门 ID
     * @return true 表示允许访问该部门
     */
    public boolean allowsDept(Long deptId) {
        return all || (deptId != null && deptIds.contains(deptId));
    }

    /**
     * 判断是否因仅本人（SELF）规则允许访问目标用户记录
     *
     * @param targetUserId 目标用户 ID
     * @return true 表示目标用户即当前操作人本人
     */
    public boolean allowsSelf(Long targetUserId) {
        return self && operatorId != null && Objects.equals(operatorId, targetUserId);
    }

    /**
     * 判断用户记录是否在当前数据范围内（命中部门集合，或命中 SELF 本人 user_id）
     *
     * @param targetUserId 目标用户 ID
     * @param targetDeptId 目标用户所属部门 ID
     * @return true 表示允许访问该用户记录
     */
    public boolean allowsUserRecord(Long targetUserId, Long targetDeptId) {
        if (all) {
            return true;
        }
        if (targetDeptId != null && deptIds.contains(targetDeptId)) {
            return true;
        }
        return allowsSelf(targetUserId);
    }
}
