package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.cloudflow.auth.domain.dto.crm.InnerCrmPrivateFileInsertParam;
import com.cloudflow.auth.domain.vo.crm.InnerCrmDeptVO;
import com.cloudflow.auth.domain.vo.crm.InnerCrmDictItemVO;
import com.cloudflow.auth.domain.vo.crm.InnerCrmFileVO;
import com.cloudflow.auth.domain.vo.crm.InnerCrmPortalIdentityVO;
import com.cloudflow.auth.domain.vo.crm.InnerCrmRoleVO;
import com.cloudflow.auth.domain.vo.crm.InnerCrmUserVO;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 供 CRM 内部支撑接口使用的专用只读/受控写入 Mapper（100% SQL 定义于 XML）。
 */
@Mapper
@InterceptorIgnore(tenantLine = "true")
public interface InnerCrmSupportMapper {

    List<String> selectUserPermissions(
            @Param("tenantId") Long tenantId,
            @Param("userId") Long userId);

    InnerCrmUserVO selectUserInfo(
            @Param("tenantId") Long tenantId,
            @Param("userId") Long userId);

    List<Long> selectActiveUserIds(
            @Param("tenantId") Long tenantId,
            @Param("userIds") List<Long> userIds);

    List<Long> selectActiveUserIdsByPermission(
            @Param("tenantId") Long tenantId,
            @Param("permCode") String permCode);

    List<InnerCrmRoleVO> selectUserRoles(
            @Param("tenantId") Long tenantId,
            @Param("userId") Long userId);

    InnerCrmDeptVO selectDeptById(
            @Param("tenantId") Long tenantId,
            @Param("deptId") Long deptId);

    List<InnerCrmDeptVO> selectDeptTree(@Param("tenantId") Long tenantId);

    String selectConfigValue(
            @Param("tenantId") Long tenantId,
            @Param("configKey") String configKey);

    List<InnerCrmDictItemVO> selectDictItems(
            @Param("tenantId") Long tenantId,
            @Param("dictType") String dictType);

    InnerCrmPortalIdentityVO selectPortalIdentity(
            @Param("tenantId") Long tenantId,
            @Param("portalUserId") Long portalUserId);

    Integer countActiveTenant(@Param("tenantId") Long tenantId);

    List<InnerCrmFileVO> selectFiles(
            @Param("tenantId") Long tenantId,
            @Param("bizType") String bizType,
            @Param("bizId") String bizId,
            @Param("fileIds") List<Long> fileIds,
            @Param("accessType") String accessType,
            @Param("createBy") String createBy,
            @Param("portalOwnerId") Long portalOwnerId,
            @Param("requireNoPortalOwner") Boolean requireNoPortalOwner,
            @Param("requirePortalOwner") Boolean requirePortalOwner);

    InnerCrmFileVO selectFileById(
            @Param("tenantId") Long tenantId,
            @Param("fileId") Long fileId);

    int bindFiles(
            @Param("tenantId") Long tenantId,
            @Param("bizType") String bizType,
            @Param("bizId") String bizId,
            @Param("fileIds") List<Long> fileIds,
            @Param("expectedBizType") String expectedBizType,
            @Param("portalOwnerId") Long portalOwnerId,
            @Param("accessType") String accessType);

    int insertPrivateFile(InnerCrmPrivateFileInsertParam param);
}
