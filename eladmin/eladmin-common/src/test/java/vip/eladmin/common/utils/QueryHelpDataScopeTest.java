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

import vip.eladmin.common.annotation.DataScope;
import vip.eladmin.common.annotation.Query;
import vip.eladmin.common.model.ActionDataScope;
import vip.eladmin.common.model.DataScopeContextHolder;
import vip.eladmin.common.api.DataScopeProvider;
import org.junit.jupiter.api.Test;
import jakarta.persistence.criteria.*;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * {@link QueryHelp} 声明式 {@link DataScope} JPA 过滤单元测试
 */
class QueryHelpDataScopeTest {

    @DataScope(
            permission = "user:list",
            deptJoin = "dept",
            deptField = "id",
            userField = "id",
            selfMatch = DataScope.SelfMatchType.USER_ID
    )
    static class ScopedUserCriteria {
        @Query(propName = "id", type = Query.Type.IN, joinName = "dept")
        private Set<Long> deptIds;

        ScopedUserCriteria(Set<Long> deptIds) {
            this.deptIds = deptIds;
        }
    }

    @DataScope(
            permission = "order:list",
            deptField = "deptId",
            userField = "createBy",
            selfMatch = DataScope.SelfMatchType.USERNAME
    )
    static class ScopedOrderCriteria {
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void allScopeAddsNoDataScopePredicate() {
        Root<Object> root = mock(Root.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        when(cb.and(any(Predicate[].class))).thenReturn(mock(Predicate.class));

        DataScopeProvider provider = perm -> ActionDataScope.all(perm, 1L, "admin");
        QueryHelp.getPredicate(root, new ScopedUserCriteria(Collections.emptySet()), cb, provider);

        verify(cb, never()).disjunction();
        verify(root, never()).join(anyString(), any(JoinType.class));
        verify(cb).and(new Predicate[0]);
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void deniedScopeAddsDisjunctionPredicate() {
        Root<Object> root = mock(Root.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        Predicate deniedPred = mock(Predicate.class);
        when(cb.disjunction()).thenReturn(deniedPred);
        when(cb.and(any(Predicate[].class))).thenReturn(mock(Predicate.class));

        DataScopeProvider provider = perm -> ActionDataScope.denied(perm, 2L, "bob");
        QueryHelp.getPredicate(root, new ScopedUserCriteria(Collections.emptySet()), cb, provider);

        verify(cb).disjunction();
        verify(cb).and(new Predicate[]{deniedPred});
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void deptScopeReusesJoinWithQueryAnnotation() {
        Root<Object> root = mock(Root.class);
        Join<Object, Object> deptJoin = mock(Join.class);
        Path<Object> deptIdPath = mock(Path.class);
        Predicate scopeDeptPred = mock(Predicate.class);
        Predicate filterDeptPred = mock(Predicate.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);

        when(root.join("dept", JoinType.LEFT)).thenReturn(deptJoin);
        when(deptJoin.get("id")).thenReturn(deptIdPath);
        Set<Long> allowedDepts = new LinkedHashSet<>(Arrays.asList(7L, 8L));
        Set<Long> filterDepts = new LinkedHashSet<>(Collections.singletonList(7L));
        when(deptIdPath.in(allowedDepts)).thenReturn(scopeDeptPred);
        when(deptIdPath.in(filterDepts)).thenReturn(filterDeptPred);
        when(cb.and(any(Predicate[].class))).thenReturn(mock(Predicate.class));

        DataScopeProvider provider = perm -> ActionDataScope.of(perm, 2L, "subadmin", allowedDepts, false);
        QueryHelp.getPredicate(root, new ScopedUserCriteria(filterDepts), cb, provider);

        // DataScope 与 @Query 共享 dept 关联，仅产生一次 LEFT JOIN
        verify(root, times(1)).join("dept", JoinType.LEFT);
        verify(cb).and(new Predicate[]{scopeDeptPred, filterDeptPred});
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void deptAndSelfScopeCombinesWithOrPredicate() {
        Root<Object> root = mock(Root.class);
        Join<Object, Object> deptJoin = mock(Join.class);
        Path<Object> deptIdPath = mock(Path.class);
        Path<Object> userIdPath = mock(Path.class);
        Predicate deptPred = mock(Predicate.class);
        Predicate selfPred = mock(Predicate.class);
        Predicate orPred = mock(Predicate.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);

        Set<Long> allowedDepts = Collections.singleton(7L);
        when(root.join("dept", JoinType.LEFT)).thenReturn(deptJoin);
        when(deptJoin.get("id")).thenReturn(deptIdPath);
        when(root.get("id")).thenReturn(userIdPath);
        when(deptIdPath.in(allowedDepts)).thenReturn(deptPred);
        when(cb.equal(userIdPath, 9L)).thenReturn(selfPred);
        when(cb.or(deptPred, selfPred)).thenReturn(orPred);
        when(cb.and(any(Predicate[].class))).thenReturn(mock(Predicate.class));

        DataScopeProvider provider = perm -> ActionDataScope.of(perm, 9L, "alice", allowedDepts, true);
        QueryHelp.getPredicate(root, new ScopedUserCriteria(Collections.emptySet()), cb, provider);

        verify(cb).or(deptPred, selfPred);
        verify(cb).and(new Predicate[]{orPred});
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void selfUsernameMatchBuildsCreateByPredicate() {
        Root<Object> root = mock(Root.class);
        Path<Object> createByPath = mock(Path.class);
        Predicate selfPred = mock(Predicate.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);

        when(root.get("createBy")).thenReturn(createByPath);
        when(cb.equal(createByPath, "alice")).thenReturn(selfPred);
        when(cb.and(any(Predicate[].class))).thenReturn(mock(Predicate.class));

        DataScopeProvider provider = perm -> ActionDataScope.of(perm, 9L, "alice", Collections.emptySet(), true);
        QueryHelp.getPredicate(root, new ScopedOrderCriteria(), cb, provider);

        verify(cb).equal(createByPath, "alice");
        verify(cb).and(new Predicate[]{selfPred});
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void runIgnoreSkipsDataScopeProvider() {
        Root<Object> root = mock(Root.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        when(cb.and(any(Predicate[].class))).thenReturn(mock(Predicate.class));

        DataScopeProvider provider = mock(DataScopeProvider.class);
        DataScopeContextHolder.runIgnore(() ->
                QueryHelp.getPredicate(root, new ScopedUserCriteria(Collections.emptySet()), cb, provider));

        verifyNoInteractions(provider);
        verify(cb, never()).disjunction();
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void providerExceptionFailsClosedWithDisjunction() {
        Root<Object> root = mock(Root.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        Predicate deniedPred = mock(Predicate.class);
        when(cb.disjunction()).thenReturn(deniedPred);
        when(cb.and(any(Predicate[].class))).thenReturn(mock(Predicate.class));

        DataScopeProvider provider = perm -> {
            throw new IllegalStateException("unauthenticated");
        };
        QueryHelp.getPredicate(root, new ScopedUserCriteria(Collections.emptySet()), cb, provider);

        verify(cb).disjunction();
        verify(cb).and(new Predicate[]{deniedPred});
    }
}
