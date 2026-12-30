package com.cloudflow.auth.util;

import com.cloudflow.auth.domain.vo.SysDeptTreeVO;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 部门管理和内部读取共用的索引构树。 */
public final class DeptTreeBuilder {

    private DeptTreeBuilder() {
    }

    public static List<SysDeptTreeVO> build(List<SysDeptTreeVO> departments) {
        List<SysDeptTreeVO> roots = new ArrayList<>();
        Set<Long> ids = new HashSet<>();
        Map<Long, List<SysDeptTreeVO>> children = new HashMap<>();
        for (SysDeptTreeVO dept : departments) {
            ids.add(dept.getDeptId());
            children.computeIfAbsent(dept.getParentId(), ignored -> new ArrayList<>()).add(dept);
        }
        for (SysDeptTreeVO dept : departments) {
            if (!ids.contains(dept.getParentId())) {
                attachChildren(dept, children, new HashSet<>());
                roots.add(dept);
            }
        }
        return roots.isEmpty() ? departments : roots;
    }

    private static void attachChildren(SysDeptTreeVO dept, Map<Long, List<SysDeptTreeVO>> children, Set<Long> visited) {
        if (!visited.add(dept.getDeptId())) {
            throw new IllegalStateException("部门关系存在循环或重复编号");
        }
        List<SysDeptTreeVO> nested = children.getOrDefault(dept.getDeptId(), List.of());
        dept.setChildren(nested);
        for (SysDeptTreeVO child : nested) {
            attachChildren(child, children, visited);
        }
    }
}
