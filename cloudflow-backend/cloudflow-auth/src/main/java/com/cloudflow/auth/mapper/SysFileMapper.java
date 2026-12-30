package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysFile;
import com.cloudflow.auth.domain.vo.InnerWorkflowFormFileVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.Collection;
import java.util.List;
import java.util.Map;

@Mapper
public interface SysFileMapper extends BaseMapper<SysFile> {
    Long lockReusableId(@Param("tenantId") Long tenantId, @Param("hash") String hash, @Param("size") long size,
                        @Param("storageType") String storageType, @Param("configId") Long configId);
    SysFile portalUpload(@Param("tenantId") Long tenantId, @Param("portalUserId") Long portalUserId, @Param("requestKey") String requestKey);
    SysFile lockPortalFile(@Param("tenantId") Long tenantId, @Param("fileId") Long fileId);
    SysFile portalTicketFile(@Param("tenantId") Long tenantId, @Param("ticketId") Long ticketId, @Param("fileId") Long fileId);
    List<Map<String, Object>> countPhysicalStorage(@Param("tenantIds") Collection<Long> tenantIds);
    int updateReferenceCount(@Param("file") SysFile file, @Param("count") int count);
    long countReferences(@Param("file") SysFile file);
    SysFile selectOwnedUnboundReference(@Param("tenantId") Long tenantId, @Param("username") String username,
                                      @Param("reference") String reference, @Param("privateTypes") List<String> privateTypes);
    SysFile selectPreviewReference(@Param("tenantId") Long tenantId, @Param("reference") String reference,
                                   @Param("fileId") Long fileId);

    SysFile selectOwnedBizFile(@Param("tenantId") Long tenantId, @Param("fileId") Long fileId,
                               @Param("bizType") String bizType, @Param("bizId") String bizId,
                               @Param("accessType") String accessType, @Param("requireNoPortalOwner") boolean requireNoPortalOwner);

    List<SysFile> selectOwnedBizFiles(@Param("tenantId") Long tenantId,
                                      @Param("bizType") String bizType,
                                      @Param("bizId") String bizId);

    SysFile selectPortalUploadedFile(@Param("tenantId") Long tenantId,
                                     @Param("portalOwnerId") Long portalOwnerId,
                                     @Param("fileId") Long fileId,
                                     @Param("bizType") String bizType);

    InnerWorkflowFormFileVO selectWorkflowFormFile(@Param("tenantId") Long tenantId,
                                                   @Param("fileId") Long fileId);

    int bindWorkflowFormFiles(@Param("tenantId") Long tenantId,
                              @Param("definitionId") String definitionId,
                              @Param("instanceId") String instanceId,
                              @Param("userName") String userName,
                              @Param("fieldPath") String fieldPath,
                              @Param("fileIds") List<Long> fileIds);

    InnerWorkflowFormFileVO selectWorkflowOwnedFormFile(@Param("tenantId") Long tenantId,
                                                        @Param("userName") String userName,
                                                        @Param("fileId") Long fileId,
                                                        @Param("definitionId") String definitionId,
                                                        @Param("instanceId") String instanceId,
                                                        @Param("fieldPath") String fieldPath);

    @InterceptorIgnore(tenantLine = "true")
    long countActiveByConfigId(@Param("configId") Long configId);

    Page<SysFile> selectUserPublicFilePage(
            Page<SysFile> page,
            @Param("tenantId") Long tenantId,
            @Param("createBy") String createBy,
            @Param("fileName") String fileName,
            @Param("exactFileType") String exactFileType,
            @Param("fileTypeAliases") List<String> fileTypeAliases,
            @Param("fileTypePrefixes") List<String> fileTypePrefixes,
            @Param("privateTypes") List<String> privateTypes);

    SysFile selectByIdAndTenant(@Param("tenantId") Long tenantId, @Param("fileId") Long fileId);

    int bindUnboundBizFile(
            @Param("tenantId") Long tenantId,
            @Param("fileId") Long fileId,
            @Param("bizType") String bizType,
            @Param("bizId") String bizId,
            @Param("accessType") String accessType);
}
