package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.OaBudgetSubject;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OaBudgetSubjectMapper extends BaseMapper<OaBudgetSubject> {

    Page<OaBudgetSubject> selectSubjectPage(Page<OaBudgetSubject> page,
                                            @Param("subjectName") String subjectName);

    OaBudgetSubject selectBySubjectCode(@Param("subjectCode") String subjectCode);
}
