package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysUser;
import com.cloudflow.auth.domain.vo.SysUserOptionVO;
import com.cloudflow.auth.domain.vo.SysUserVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {
    int recordLogin(@Param("userId") long userId, @Param("tenantId") long tenantId, @Param("version") int version,
            @Param("ip") String ip, @Param("time") LocalDateTime time);

    Page<SysUserOptionVO> selectUserOptions(Page<SysUserOptionVO> page, @Param("tenantId") Long tenantId);

    Page<SysUserVO> selectUserPage(Page<SysUserVO> page,
                                   @Param("tenantId") Long tenantId,
                                   @Param("deptIds") List<Long> deptIds,
                                   @Param("keyword") String keyword,
                                   @Param("userName") String userName,
                                   @Param("phonenumber") String phonenumber,
                                   @Param("status") String status);

    List<Long> selectHolidayReminderUserIds(@Param("tenantId") Long tenantId,
            @Param("afterUserId") long afterUserId, @Param("limit") int limit);

    int updateUserProfileDirect(@Param("userId") Long userId,
                                @Param("nickName") String nickName,
                                @Param("email") String email,
                                @Param("phonenumber") String phonenumber);

    int updatePasswordDirect(@Param("userId") Long userId,
                             @Param("password") String password,
                             @Param("pwdResetRequired") String pwdResetRequired);

    SysUser selectActiveByTenantAndId(@Param("tenantId") Long tenantId, @Param("userId") Long userId);

    List<SysUser> selectActiveByUsersOrDepts(@Param("tenantId") Long tenantId,
                                             @Param("userIds") java.util.Collection<Long> userIds,
                                             @Param("deptIds") java.util.Collection<Long> deptIds);

    String selectLatestAdminPasswordResetEventId(@Param("tenantId") Long tenantId, @Param("userId") Long userId);

    List<com.cloudflow.auth.domain.vo.InnerDirectoryUserVO> selectDirectoryUsers(
            @Param("tenantId") Long tenantId,
            @Param("userIds") java.util.Collection<Long> userIds,
            @Param("userNames") java.util.Collection<String> userNames,
            @Param("deptIds") java.util.Collection<Long> deptIds,
            @Param("roleIds") java.util.Collection<Long> roleIds,
            @Param("roleKeys") java.util.Collection<String> roleKeys,
            @Param("roleNames") java.util.Collection<String> roleNames,
            @Param("includeInactive") boolean includeInactive,
            @Param("includeAllTenantUsers") boolean includeAllTenantUsers);

    List<com.cloudflow.auth.domain.vo.InnerDirectoryDeptVO> selectDirectoryDepts(
            @Param("tenantId") Long tenantId,
            @Param("deptIds") java.util.Collection<Long> deptIds,
            @Param("deptNames") java.util.Collection<String> deptNames,
            @Param("includeAll") boolean includeAll);

    List<com.cloudflow.auth.domain.vo.InnerDirectoryRoleVO> selectDirectoryRoles(
            @Param("tenantId") Long tenantId,
            @Param("roleIds") java.util.Collection<Long> roleIds,
            @Param("roleKeys") java.util.Collection<String> roleKeys,
            @Param("roleNames") java.util.Collection<String> roleNames,
            @Param("includeAll") boolean includeAll);

    List<String> selectActiveRoleKeysByUserId(
            @Param("tenantId") Long tenantId,
            @Param("userId") Long userId);

    List<SysUser> selectByDeptAndTenant(@Param("deptId") Long deptId, @Param("tenantId") Long tenantId);

    long countByDeptAndTenant(@Param("deptId") Long deptId, @Param("tenantId") Long tenantId);

    List<SysUser> selectByDeptIds(@Param("deptIds") java.util.Collection<Long> deptIds);

    SysUser selectByUserNameAndTenant(@Param("userName") String userName, @Param("tenantId") Long tenantId);

    SysUser selectByUserIdAndTenant(@Param("userId") Long userId, @Param("tenantId") Long tenantId);

    List<SysUser> selectUserListByFilter(@Param("tenantId") Long tenantId,
                                         @Param("deptId") Long deptId,
                                         @Param("userName") String userName,
                                         @Param("phonenumber") String phonenumber,
                                         @Param("status") String status);

    long countByUserIdAndTenant(@Param("userId") Long userId, @Param("tenantId") Long tenantId);

    int softDeleteByUserIdAndTenant(@Param("userId") Long userId, @Param("tenantId") Long tenantId);

    SysUser selectCredentialMeta(@Param("userId") Long userId, @Param("tenantId") Long tenantId);

    SysUser selectByPhoneAndTenant(@Param("phonenumber") String phonenumber, @Param("tenantId") Long tenantId);

    SysUser selectByEmailAndTenant(@Param("email") String email, @Param("tenantId") Long tenantId);
}
