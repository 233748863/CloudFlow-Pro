package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrExamQuestionBank;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrExamQuestionBankMapper extends BaseMapper<HrExamQuestionBank> {

    IPage<HrExamQuestionBank> selectQuestionPage(Page<HrExamQuestionBank> page,
                                                 @Param("tenantId") Long tenantId,
                                                 @Param("questionType") String questionType,
                                                 @Param("difficulty") Integer difficulty,
                                                 @Param("status") String status,
                                                 @Param("keyword") String keyword);

    List<HrExamQuestionBank> selectActiveByCategory(@Param("tenantId") Long tenantId,
                                                    @Param("categoryId") Long categoryId);
}
