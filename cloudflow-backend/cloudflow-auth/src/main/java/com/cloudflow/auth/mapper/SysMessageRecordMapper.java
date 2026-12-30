package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysMessageRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface SysMessageRecordMapper extends BaseMapper<SysMessageRecord> {

    Page<SysMessageRecord> selectRecordPage(
            Page<SysMessageRecord> page,
            @Param("tenantId") Long tenantId,
            @Param("channelType") String channelType,
            @Param("sendStatus") String sendStatus,
            @Param("templateCode") String templateCode,
            @Param("bizType") String bizType,
            @Param("receiverId") Long receiverId,
            @Param("beginTime") LocalDateTime beginTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("endExclusive") boolean endExclusive);

    Page<SysMessageRecord> selectMinePage(
            Page<SysMessageRecord> page,
            @Param("tenantId") Long tenantId,
            @Param("receiverId") Long receiverId,
            @Param("category") String category,
            @Param("readFlag") Integer readFlag,
            @Param("beginTime") LocalDateTime beginTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("endExclusive") boolean endExclusive);

    SysMessageRecord selectMineDetail(
            @Param("tenantId") Long tenantId,
            @Param("receiverId") Long receiverId,
            @Param("recordId") Long recordId);

    int markReadByCondition(
            @Param("tenantId") Long tenantId,
            @Param("receiverId") Long receiverId,
            @Param("recordIds") List<Long> recordIds,
            @Param("category") String category,
            @Param("readTime") LocalDateTime readTime);

    List<Map<String, Object>> selectUnreadCountsByCategory(
            @Param("tenantId") Long tenantId,
            @Param("receiverId") Long receiverId);

    Map<String, Object> selectStatisticsOverview(
            @Param("tenantId") Long tenantId,
            @Param("beginTime") LocalDateTime beginTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("endExclusive") boolean endExclusive);

    List<Map<String, Object>> selectChannelSuccessStats(
            @Param("tenantId") Long tenantId,
            @Param("beginTime") LocalDateTime beginTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("endExclusive") boolean endExclusive);

    List<Map<String, Object>> selectTemplateSuccessStats(
            @Param("tenantId") Long tenantId,
            @Param("beginTime") LocalDateTime beginTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("endExclusive") boolean endExclusive);

    List<Map<String, Object>> selectTopFailureReasons(
            @Param("tenantId") Long tenantId,
            @Param("beginTime") LocalDateTime beginTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("endExclusive") boolean endExclusive);

    long countDuplicateByReceiverId(
            @Param("tenantId") Long tenantId,
            @Param("templateCode") String templateCode,
            @Param("channelType") String channelType,
            @Param("bizId") String bizId,
            @Param("receiverId") Long receiverId,
            @Param("threshold") LocalDateTime threshold);

    List<SysMessageRecord> selectDuplicateAddressCandidates(
            @Param("tenantId") Long tenantId,
            @Param("templateCode") String templateCode,
            @Param("channelType") String channelType,
            @Param("bizId") String bizId,
            @Param("threshold") LocalDateTime threshold);

    int deleteArchivedBefore(@Param("before") LocalDateTime before);

    int updateSendTime(
            @Param("tenantId") Long tenantId,
            @Param("recordId") Long recordId,
            @Param("sendTime") LocalDateTime sendTime);

    int updateChannelId(
            @Param("tenantId") Long tenantId,
            @Param("recordId") Long recordId,
            @Param("channelId") Long channelId);

    int updateDeliveryOutcome(
            @Param("tenantId") Long tenantId,
            @Param("recordId") Long recordId,
            @Param("sendStatus") String sendStatus,
            @Param("skipReason") String skipReason,
            @Param("errorMsg") String errorMsg,
            @Param("retryCount") Integer retryCount,
            @Param("updateTime") LocalDateTime updateTime);

    SysMessageRecord selectByTenantAndId(
            @Param("tenantId") Long tenantId,
            @Param("recordId") Long recordId);

    List<SysMessageRecord> selectByOutboxEventAndChannel(
            @Param("tenantId") Long tenantId,
            @Param("outboxEventId") String outboxEventId,
            @Param("channelType") String channelType);
}
