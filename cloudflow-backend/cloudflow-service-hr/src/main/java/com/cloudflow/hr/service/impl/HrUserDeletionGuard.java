package com.cloudflow.hr.service.impl;

import com.cloudflow.common.core.security.UserDeletionGuard;
import com.cloudflow.hr.mapper.HrEmployeeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class HrUserDeletionGuard implements UserDeletionGuard {

    private final HrEmployeeMapper hrEmployeeMapper;

    @Override
    public List<String> findBlockingReferences(Long userId) {
        List<String> result = new ArrayList<>();
        long count = hrEmployeeMapper.countByUserId(userId);
        if (count > 0) {
            result.add("HR员工档案 " + count + " 条");
        }
        return result;
    }
}
