package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrResumeParsedFields;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrResumeParsedFieldsMapper extends BaseMapper<HrResumeParsedFields> {

    HrResumeParsedFields selectLatestByCandidate(@Param("tenantId") Long tenantId,
                                                 @Param("candidateId") Long candidateId);

    List<HrResumeParsedFields> selectByCandidateOrderDesc(@Param("tenantId") Long tenantId,
                                                          @Param("candidateId") Long candidateId);
}
