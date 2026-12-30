package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.hr.domain.entity.HrResumeParsedFields;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface HrResumeParsedFieldsMapper extends BaseMapper<HrResumeParsedFields> {

    HrResumeParsedFields selectScopedById(@Param("tenantId") Long tenantId,
                                          @Param("id") Long id);

    HrResumeParsedFields selectLatestByCandidate(@Param("tenantId") Long tenantId,
                                                 @Param("candidateId") Long candidateId);

    List<HrResumeParsedFields> selectByCandidateOrderDesc(@Param("tenantId") Long tenantId,
                                                          @Param("candidateId") Long candidateId);

    int updateParsedContacts(@Param("row") HrResumeParsedFields row);
}
