package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrExitInterview;
import com.cloudflow.hr.domain.vo.settlement.HrExitInterviewView;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface HrExitInterviewMapper extends BaseMapper<HrExitInterview> {
    Page<HrExitInterview> selectScopedPage(Page<HrExitInterview> page,
                                           @Param("tenantId") Long tenantId,
                                           @Param("employeeIds") List<Long> employeeIds,
                                           @Param("lifecycleApplicationId") Long lifecycleApplicationId,
                                           @Param("status") String status);
    Long lock(@Param("tenantId") Long tenantId, @Param("identifier") Long identifier);
    Long lockApplication(@Param("tenantId") Long tenantId, @Param("identifier") Long identifier);
    int updateDraft(@Param("record") HrExitInterview record, @Param("expectedVersion") Integer expectedVersion);
    Long selectLatestIdByApplicationId(@Param("tenantId") Long tenantId, @Param("lifecycleApplicationId") Long lifecycleApplicationId);

    record AttachmentFile(Long fileId, String fileName, Long fileSize, String fileHash) { }
}
