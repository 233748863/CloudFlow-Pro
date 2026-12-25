package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrTrainingEnrollment;
import com.cloudflow.hr.domain.vo.training.HrTrainingEnrollmentVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrTrainingEnrollmentMapper extends BaseMapper<HrTrainingEnrollment> {

    IPage<HrTrainingEnrollmentVO> selectEnrollmentPage(Page<HrTrainingEnrollmentVO> page,
                                                       @Param("tenantId") Long tenantId,
                                                       @Param("sessionId") Long sessionId,
                                                       @Param("courseId") Long courseId,
                                                       @Param("employeeId") Long employeeId,
                                                       @Param("status") String status,
                                                       @Param("keyword") String keyword);

    long countActiveBySessionAndEmployee(@Param("tenantId") Long tenantId,
                                         @Param("sessionId") Long sessionId,
                                         @Param("employeeId") Long employeeId);

    List<HrTrainingEnrollment> selectByEmployee(@Param("tenantId") Long tenantId,
                                                @Param("employeeId") Long employeeId);
}
