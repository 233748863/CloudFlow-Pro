package com.cloudflow.auth.domain.vo;

import com.cloudflow.auth.domain.dto.TenantStorageSummaryDTO;
import com.cloudflow.common.core.domain.PageResult;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 文件管理工作台单接口聚合视图（文件分页 + 租户存储配额汇总）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SysFileWorkspaceVO {
    private PageResult<SysFileVO> page;
    private TenantStorageSummaryDTO storageSummary;
}
