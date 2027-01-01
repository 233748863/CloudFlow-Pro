package com.cloudflow.crm.metadata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.crm.metadata.dto.CustomFieldIndexFilterParam;
import com.cloudflow.crm.metadata.entity.CrmCustomFieldValue;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * CRM 自定义字段强类型索引值投影 Mapper（100% SQL 位于 MyBatis XML）。
 */
@Mapper
public interface CrmCustomFieldValueMapper extends BaseMapper<CrmCustomFieldValue> {

    int upsertValue(@Param("entity") CrmCustomFieldValue entity);

    List<CrmCustomFieldValue> selectByRecord(@Param("tenantId") Long tenantId,
                                             @Param("objectType") String objectType,
                                             @Param("recordId") Long recordId);

    List<CrmCustomFieldValue> selectByRecordIds(@Param("tenantId") Long tenantId,
                                                @Param("objectType") String objectType,
                                                @Param("recordIds") List<Long> recordIds);

    int softDeleteByRecordAndField(@Param("tenantId") Long tenantId,
                                   @Param("objectType") String objectType,
                                   @Param("recordId") Long recordId,
                                   @Param("fieldId") Long fieldId,
                                   @Param("updateBy") String updateBy,
                                   @Param("updateTime") LocalDateTime updateTime);

    int softDeleteByFieldId(@Param("tenantId") Long tenantId,
                            @Param("fieldId") Long fieldId,
                            @Param("updateBy") String updateBy,
                            @Param("updateTime") LocalDateTime updateTime);

    List<Long> selectRecordIdsByPositiveCondition(@Param("tenantId") Long tenantId,
                                                  @Param("objectType") String objectType,
                                                  @Param("cond") CustomFieldIndexFilterParam cond,
                                                  @Param("candidateRecordIds") List<Long> candidateRecordIds);

    List<Long> selectRecordIdsByNegativeCondition(@Param("tenantId") Long tenantId,
                                                  @Param("objectType") String objectType,
                                                  @Param("cond") CustomFieldIndexFilterParam cond,
                                                  @Param("candidateRecordIds") List<Long> candidateRecordIds);
}
