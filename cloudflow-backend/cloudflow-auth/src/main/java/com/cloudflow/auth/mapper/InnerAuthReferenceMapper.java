package com.cloudflow.auth.mapper;

import com.cloudflow.auth.domain.dto.InnerAuthReferenceRequests;
import com.cloudflow.auth.domain.vo.InnerAuthReferenceModels;
import com.cloudflow.auth.domain.vo.InnerDictDataVO;
import com.cloudflow.auth.domain.vo.InnerPostVO;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface InnerAuthReferenceMapper {

    List<InnerDictDataVO> selectActiveDictData(@Param("tenantId") Long tenantId,
                                               @Param("dictType") String dictType,
                                               @Param("includeSystemTenant") boolean includeSystemTenant);

    List<InnerPostVO> selectPosts(@Param("tenantId") Long tenantId,
                                  @Param("onlyActive") boolean onlyActive,
                                  @Param("postId") Long postId,
                                  @Param("postIds") List<Long> postIds);

    List<InnerAuthReferenceModels.UserOptionVO> selectUsersByIds(@Param("tenantId") Long tenantId,
                                                                 @Param("userIds") List<Long> userIds,
                                                                 @Param("deptIds") List<Long> deptIds,
                                                                 @Param("includeInactive") boolean includeInactive);

    List<InnerAuthReferenceModels.UserOptionVO> selectUsersByRole(@Param("tenantId") Long tenantId,
                                                                  @Param("roleKey") String roleKey);

    List<InnerAuthReferenceModels.UserOptionVO> selectUsersByRoles(@Param("req") InnerAuthReferenceRequests.RoleUsersReq req);

    List<InnerAuthReferenceModels.UserOptionVO> selectUsersByPermission(@Param("tenantId") Long tenantId,
                                                                        @Param("permission") String permission,
                                                                        @Param("deptId") Long deptId,
                                                                        @Param("userId") Long userId,
                                                                        @Param("includeAdmin") boolean includeAdmin,
                                                                        @Param("requireActiveDept") boolean requireActiveDept);

    List<InnerAuthReferenceModels.DeptDetailVO> selectDepts(@Param("tenantId") Long tenantId,
                                                            @Param("onlyActive") boolean onlyActive,
                                                            @Param("deptId") Long deptId,
                                                            @Param("deptIds") List<Long> deptIds);

    InnerAuthReferenceModels.HolidayCalendarFactVO selectHolidayCalendarFact(@Param("tenantId") Long tenantId,
                                                                             @Param("calendarId") Long calendarId,
                                                                             @Param("date") LocalDate date);

    Long selectDefaultHolidayCalendarId(@Param("tenantId") Long tenantId);

    List<InnerAuthReferenceModels.HolidayCalendarSummaryVO> selectHolidayCalendars(@Param("tenantId") Long tenantId,
                                                                                   @Param("calendarId") Long calendarId,
                                                                                   @Param("onlyEnabled") boolean onlyEnabled);

    List<InnerAuthReferenceModels.MessageRecordVO> selectInternalMessages(@Param("tenantId") Long tenantId,
                                                                          @Param("receiverId") Long receiverId,
                                                                          @Param("unreadOnly") boolean unreadOnly,
                                                                          @Param("limit") int limit);

    long countUnreadInternalMessages(@Param("tenantId") Long tenantId,
                                     @Param("receiverId") Long receiverId);

    List<InnerAuthReferenceModels.DailyCountVO> selectDailyMessageTrends(@Param("tenantId") Long tenantId,
                                                                         @Param("receiverId") Long receiverId,
                                                                         @Param("startDate") LocalDate startDate,
                                                                         @Param("endDate") LocalDate endDate);

    int markInternalMessageRead(@Param("tenantId") Long tenantId,
                                @Param("receiverId") Long receiverId,
                                @Param("recordId") Long recordId);

    InnerAuthReferenceModels.RuleVersionVO selectPublishedRuleVersion(@Param("tenantId") Long tenantId,
                                                                      @Param("ruleCode") String ruleCode);

    InnerAuthReferenceModels.PortalIdentityVO selectPortalIdentity(@Param("tenantId") Long tenantId,
                                                                   @Param("portalUserId") Long portalUserId);

    long countContacts(@Param("req") InnerAuthReferenceRequests.ContactSearchReq req);

    List<InnerAuthReferenceModels.ContactRowVO> selectContacts(@Param("req") InnerAuthReferenceRequests.ContactSearchReq req);

    InnerAuthReferenceModels.ContactRowVO selectContactDetail(@Param("tenantId") Long tenantId,
                                                              @Param("userId") Long userId);

    int insertSysFileRecord(com.cloudflow.auth.domain.SysFile file);

    InnerAuthReferenceModels.FileDetailVO selectFileDetail(@Param("tenantId") Long tenantId,
                                                           @Param("fileId") Long fileId);

    List<InnerAuthReferenceModels.FileDetailVO> selectFilesByBiz(@Param("req") InnerAuthReferenceRequests.FileBizQueryReq req);

    int countOwnedFiles(@Param("req") InnerAuthReferenceRequests.FileCountOwnedReq req);

    int bindInternalFile(@Param("req") InnerAuthReferenceRequests.FileBindReq req);

    int retireInternalFile(@Param("req") InnerAuthReferenceRequests.FileRetireReq req);

    List<Long> matchFileIdsByHash(@Param("req") InnerAuthReferenceRequests.FileHashMatchReq req);
}
