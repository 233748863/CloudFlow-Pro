package com.cloudflow.oa.kb.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.kb.entity.OaKbReadReceipt;
import com.cloudflow.oa.kb.vo.KbMandatoryTodoVO;
import com.cloudflow.oa.kb.vo.KbSpaceCountVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 强制必读制度签收台账表 Mapper。
 */
@Mapper
public interface OaKbReadReceiptMapper extends BaseMapper<OaKbReadReceipt> {

    List<OaKbReadReceipt> selectByPageAndVersion(@Param("tenantId") Long tenantId,
                                                 @Param("pageId") Long pageId,
                                                 @Param("pageVersionNo") Integer pageVersionNo);

    OaKbReadReceipt selectByPageVersionAndUser(@Param("tenantId") Long tenantId,
                                               @Param("pageId") Long pageId,
                                               @Param("pageVersionNo") Integer pageVersionNo,
                                               @Param("userId") Long userId);

    List<OaKbReadReceipt> selectMyReceiptsByPageIds(@Param("tenantId") Long tenantId,
                                                    @Param("userId") Long userId,
                                                    @Param("pageIds") List<Long> pageIds);

    List<KbMandatoryTodoVO> selectMyPendingReceipts(@Param("tenantId") Long tenantId,
                                                    @Param("userId") Long userId,
                                                    @Param("spaceId") Long spaceId);

    List<KbSpaceCountVO> countPendingBySpaceForUser(@Param("tenantId") Long tenantId,
                                                    @Param("userId") Long userId,
                                                    @Param("spaceIds") List<Long> spaceIds);

    int upsertReceipt(@Param("receipt") OaKbReadReceipt receipt);

    int acknowledgeReceipt(@Param("tenantId") Long tenantId,
                           @Param("pageId") Long pageId,
                           @Param("pageVersionNo") Integer pageVersionNo,
                           @Param("userId") Long userId,
                           @Param("ackTime") LocalDateTime ackTime,
                           @Param("updateBy") String updateBy,
                           @Param("updateTime") LocalDateTime updateTime);

    int updateLastRemindTime(@Param("tenantId") Long tenantId,
                             @Param("pageId") Long pageId,
                             @Param("pageVersionNo") Integer pageVersionNo,
                             @Param("userIds") List<Long> userIds,
                             @Param("remindTime") LocalDateTime remindTime,
                             @Param("updateBy") String updateBy,
                             @Param("updateTime") LocalDateTime updateTime);
}
