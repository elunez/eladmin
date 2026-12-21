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

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjectUtil;
import lombok.extern.slf4j.Slf4j;
import vip.eladmin.common.annotation.DataScope;
import vip.eladmin.common.annotation.Query;
import vip.eladmin.common.model.ActionDataScope;
import vip.eladmin.common.model.DataScopeContextHolder;
import vip.eladmin.common.api.DataScopeProvider;
import jakarta.persistence.criteria.*;
import java.lang.reflect.Field;
import java.util.*;

/**
 * JPA Criteria 动态查询条件与声明式 {@link DataScope} 过滤拼接工具
 *
 * @author Zheng Jie
 * @date 2019-6-4 14:59:48
 */
@Slf4j
@SuppressWarnings({"unchecked","all"})
public class QueryHelp {

    /**
     * 基于查询条件对象上的 {@link DataScope} 与 {@link Query} 注解构建 JPA {@link Predicate}
     *
     * @param root  JPA 查询根实体
     * @param query 查询条件对象
     * @param cb    JPA CriteriaBuilder
     * @param <R>   实体类型
     * @param <Q>   查询条件类型
     * @return 组合后的断言条件
     */
    public static <R, Q> Predicate getPredicate(Root<R> root, Q query, CriteriaBuilder cb) {
        return getPredicate(root, query, cb, null);
    }

    /**
     * 基于查询条件对象构建 JPA {@link Predicate}，允许显式传入 {@link DataScopeProvider}（便于单元测试或自定义范围解析）
     *
     * @param root     JPA 查询根实体
     * @param query    查询条件对象
     * @param cb       JPA CriteriaBuilder
     * @param provider 可选的数据权限提供者，为空时默认从 Spring 容器获取
     * @param <R>      实体类型
     * @param <Q>      查询条件类型
     * @return 组合后的断言条件
     */
    public static <R, Q> Predicate getPredicate(Root<R> root, Q query, CriteriaBuilder cb, DataScopeProvider provider) {
        List<Predicate> list = new ArrayList<>();
        if (query == null) {
            return cb.and(list.toArray(new Predicate[0]));
        }
        Map<String, Join> joinKey = new HashMap<>();
        // 声明式数据权限自动过滤（支持 ALL / DEPT_AND_CHILD / DEPT / CUSTOM / SELF / DENIED 及防重入）
        DataScope dataScope = query.getClass().getAnnotation(DataScope.class);
        if (dataScope != null && !DataScopeContextHolder.isIgnored()) {
            ActionDataScope scope = resolveDataScopeSafely(dataScope, provider);
            Predicate scopePredicate = buildDataScopePredicate(root, cb, dataScope, scope, joinKey);
            if (scopePredicate != null) {
                list.add(scopePredicate);
            }
        }
        try {
            List<Field> fields = getAllFields(query.getClass(), new ArrayList<>());
            for (Field field : fields) {
                boolean accessible = field.isAccessible();
                // 设置对象的访问权限，保证对 private 属性的访问
                field.setAccessible(true);
                Query q = field.getAnnotation(Query.class);
                if (q != null) {
                    String propName = q.propName();
                    String joinName = q.joinName();
                    String blurry = q.blurry();
                    String attributeName = isBlank(propName) ? field.getName() : propName;
                    Class<?> fieldType = field.getType();
                    Object val = field.get(query);
                    if (ObjectUtil.isNull(val) || "".equals(val)) {
                        field.setAccessible(accessible);
                        continue;
                    }
                    if ((q.type() == Query.Type.IN || q.type() == Query.Type.NOT_IN)
                            && CollUtil.isEmpty((Collection<?>) val)) {
                        field.setAccessible(accessible);
                        continue;
                    }
                    if (q.type() == Query.Type.BETWEEN) {
                        List<Object> betweenCheck = new ArrayList<>((List<Object>) val);
                        if (betweenCheck.size() < 2 || betweenCheck.get(0) == null || betweenCheck.get(1) == null) {
                            field.setAccessible(accessible);
                            continue;
                        }
                    }
                    Join join = null;
                    // 模糊多字段
                    if (ObjectUtil.isNotEmpty(blurry)) {
                        String[] blurrys = blurry.split(",");
                        List<Predicate> orPredicate = new ArrayList<>();
                        for (String s : blurrys) {
                            orPredicate.add(cb.like(root.get(s).as(String.class), "%" + val.toString() + "%"));
                        }
                        Predicate[] p = new Predicate[orPredicate.size()];
                        list.add(cb.or(orPredicate.toArray(p)));
                        field.setAccessible(accessible);
                        continue;
                    }
                    if (ObjectUtil.isNotEmpty(joinName)) {
                        join = resolveJoin(root, joinName, q.join(), joinKey);
                    }
                    switch (q.type()) {
                        case EQUAL:
                            list.add(cb.equal(getExpression(attributeName, join, root)
                                    .as((Class<? extends Comparable>) fieldType), val));
                            break;
                        case GREATER_THAN:
                            list.add(cb.greaterThanOrEqualTo(getExpression(attributeName, join, root)
                                    .as((Class<? extends Comparable>) fieldType), (Comparable) val));
                            break;
                        case LESS_THAN:
                            list.add(cb.lessThanOrEqualTo(getExpression(attributeName, join, root)
                                    .as((Class<? extends Comparable>) fieldType), (Comparable) val));
                            break;
                        case LESS_THAN_NQ:
                            list.add(cb.lessThan(getExpression(attributeName, join, root)
                                    .as((Class<? extends Comparable>) fieldType), (Comparable) val));
                            break;
                        case INNER_LIKE:
                            list.add(cb.like(getExpression(attributeName, join, root)
                                    .as(String.class), "%" + val.toString() + "%"));
                            break;
                        case LEFT_LIKE:
                            list.add(cb.like(getExpression(attributeName, join, root)
                                    .as(String.class), "%" + val.toString()));
                            break;
                        case RIGHT_LIKE:
                            list.add(cb.like(getExpression(attributeName, join, root)
                                    .as(String.class), val.toString() + "%"));
                            break;
                        case IN:
                            if (CollUtil.isNotEmpty((Collection<Object>) val)) {
                                list.add(getExpression(attributeName, join, root).in((Collection<Object>) val));
                            }
                            break;
                        case NOT_IN:
                            if (CollUtil.isNotEmpty((Collection<Object>) val)) {
                                list.add(getExpression(attributeName, join, root).in((Collection<Object>) val).not());
                            }
                            break;
                        case NOT_EQUAL:
                            list.add(cb.notEqual(getExpression(attributeName, join, root), val));
                            break;
                        case NOT_NULL:
                            list.add(cb.isNotNull(getExpression(attributeName, join, root)));
                            break;
                        case IS_NULL:
                            list.add(cb.isNull(getExpression(attributeName, join, root)));
                            break;
                        case BETWEEN:
                            List<Object> between = new ArrayList<>((List<Object>) val);
                            if (between.size() >= 2 && between.get(0) != null && between.get(1) != null) {
                                list.add(cb.between(getExpression(attributeName, join, root)
                                                .as((Class<? extends Comparable>) between.get(0).getClass()),
                                        (Comparable) between.get(0), (Comparable) between.get(1)));
                            }
                            break;
                        case FIND_IN_SET:
                            list.add(cb.greaterThan(cb.function("FIND_IN_SET", Integer.class,
                                    cb.literal(val.toString()), root.get(attributeName)), 0));
                            break;
                        default:
                            break;
                    }
                }
                field.setAccessible(accessible);
            }
        } catch (Exception e) {
            log.error("动态查询条件构建失败", e);
            throw new vip.eladmin.common.exception.BadRequestException("查询条件解析失败");
        }
        int size = list.size();
        return cb.and(list.toArray(new Predicate[size]));
    }

    /**
     * 安全解析当前线程的数据权限范围（在忽略上下文中执行以防重入，任意异常均保守降级为拒绝访问）
     *
     * @param dataScope 查询类上的数据权限注解
     * @param provider  显式传入的数据权限提供者，为空时从 Spring 容器查找
     * @return 解析后的数据范围快照
     */
    private static ActionDataScope resolveDataScopeSafely(DataScope dataScope, DataScopeProvider provider) {
        if (isBlank(dataScope.permission())) {
            return ActionDataScope.denied(dataScope.permission(), null);
        }
        return DataScopeContextHolder.runIgnore(() -> {
            try {
                DataScopeProvider effectiveProvider = provider != null
                        ? provider
                        : SpringBeanHolder.getBean(DataScopeProvider.class);
                if (effectiveProvider == null) {
                    return ActionDataScope.denied(dataScope.permission(), null);
                }
                ActionDataScope resolved = effectiveProvider.resolveCurrentScope(dataScope.permission());
                return resolved == null ? ActionDataScope.denied(dataScope.permission(), null) : resolved;
            } catch (Exception e) {
                log.debug("解析数据权限失败，保守拒绝访问，permission={}", dataScope.permission(), e);
                return ActionDataScope.denied(dataScope.permission(), null);
            }
        });
    }

    /**
     * 根据解析后的数据范围构造 JPA 过滤条件（ALL 返回 null，DENIED 或无法构造有效过滤条件时返回永假条件）
     *
     * @param root      JPA 查询根实体
     * @param cb        CriteriaBuilder
     * @param dataScope 数据权限注解元数据
     * @param scope     解析后的操作数据范围
     * @param joinKey   已复用的关联缓存表
     * @param <R>       实体类型
     * @return 数据权限过滤断言，全量范围时返回 null
     */
    private static <R> Predicate buildDataScopePredicate(Root<R> root, CriteriaBuilder cb,
                                                         DataScope dataScope, ActionDataScope scope,
                                                         Map<String, Join> joinKey) {
        if (scope == null || scope.isDenied()) {
            return cb.disjunction();
        }
        if (scope.isAll()) {
            return null;
        }
        Predicate deptPredicate = null;
        if (scope.hasDeptScope() && !isBlank(dataScope.deptField())) {
            Join deptJoin = isBlank(dataScope.deptJoin())
                    ? null
                    : resolveJoin(root, dataScope.deptJoin(), Query.Join.LEFT, joinKey);
            deptPredicate = getExpression(dataScope.deptField(), deptJoin, root).in(scope.getDeptIds());
        }

        Predicate selfPredicate = null;
        if (scope.isSelf() && !isBlank(dataScope.userField())) {
            Object selfValue = dataScope.selfMatch() == DataScope.SelfMatchType.USERNAME
                    ? scope.getOperatorUsername()
                    : scope.getOperatorId();
            if (selfValue != null && !(selfValue instanceof String && isBlank((String) selfValue))) {
                Join userJoin = isBlank(dataScope.userJoin())
                        ? null
                        : resolveJoin(root, dataScope.userJoin(), Query.Join.LEFT, joinKey);
                selfPredicate = cb.equal(getExpression(dataScope.userField(), userJoin, root), selfValue);
            }
        }

        if (deptPredicate != null && selfPredicate != null) {
            return cb.or(deptPredicate, selfPredicate);
        }
        if (deptPredicate != null) {
            return deptPredicate;
        }
        if (selfPredicate != null) {
            return selfPredicate;
        }
        return cb.disjunction();
    }

    /**
     * 按路径解析并缓存 JPA Join，支持使用 {@code >} 表示多层关联且在 {@link DataScope} 与 {@link Query} 间复用
     *
     * @param root     查询根实体
     * @param joinName 关联属性路径
     * @param joinType 连接类型
     * @param joinKey  当前查询的 Join 复用表
     * @param <R>      实体类型
     * @return 解析得到的 Join 对象
     */
    private static <R> Join resolveJoin(Root<R> root, String joinName, Query.Join joinType, Map<String, Join> joinKey) {
        Join join = joinKey.get(joinName);
        if (join != null) {
            return join;
        }
        JoinType jpaJoinType;
        switch (joinType) {
            case RIGHT:
                jpaJoinType = JoinType.RIGHT;
                break;
            case INNER:
                jpaJoinType = JoinType.INNER;
                break;
            default:
                jpaJoinType = JoinType.LEFT;
                break;
        }
        String[] joinNames = joinName.split(">");
        for (String name : joinNames) {
            if (ObjectUtil.isNotNull(join)) {
                join = join.join(name, jpaJoinType);
            } else {
                join = root.join(name, jpaJoinType);
            }
        }
        joinKey.put(joinName, join);
        return join;
    }

    @SuppressWarnings("unchecked")
    private static <T, R> Expression<T> getExpression(String attributeName, Join join, Root<R> root) {
        if (ObjectUtil.isNotEmpty(join)) {
            return join.get(attributeName);
        } else {
            return root.get(attributeName);
        }
    }

    private static boolean isBlank(final CharSequence cs) {
        int strLen;
        if (cs == null || (strLen = cs.length()) == 0) {
            return true;
        }
        for (int i = 0; i < strLen; i++) {
            if (!Character.isWhitespace(cs.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    public static List<Field> getAllFields(Class clazz, List<Field> fields) {
        if (clazz != null) {
            fields.addAll(Arrays.asList(clazz.getDeclaredFields()));
            getAllFields(clazz.getSuperclass(), fields);
        }
        return fields;
    }
}
