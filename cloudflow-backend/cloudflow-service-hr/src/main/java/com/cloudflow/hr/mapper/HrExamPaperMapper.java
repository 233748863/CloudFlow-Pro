package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrExamPaper;
import org.apache.ibatis.annotations.Param;

public interface HrExamPaperMapper extends BaseMapper<HrExamPaper> {

    IPage<HrExamPaper> selectPaperPage(Page<HrExamPaper> page,
                                       @Param("tenantId") Long tenantId,
                                       @Param("courseId") Long courseId,
                                       @Param("status") String status,
                                       @Param("keyword") String keyword);
}
