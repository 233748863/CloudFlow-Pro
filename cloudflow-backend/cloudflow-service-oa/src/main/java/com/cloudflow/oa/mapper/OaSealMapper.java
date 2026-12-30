package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.OaSeal;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 印章台账 Mapper。
 */
@Mapper
public interface OaSealMapper extends BaseMapper<OaSeal> {

    Integer getTodayApplicationMaxSeq();

    Page<OaSeal> selectSealPage(Page<OaSeal> page,
                                @Param("sealName") String sealName,
                                @Param("sealCode") String sealCode,
                                @Param("sealNo") String sealNo,
                                @Param("sealType") String sealType,
                                @Param("status") String status);

    List<OaSeal> selectAvailableList(@Param("status") String status);

    Page<OaSeal> selectExpiringPage(Page<OaSeal> page,
                                    @Param("excludedStatus") String excludedStatus,
                                    @Param("startDate") LocalDate startDate,
                                    @Param("endDate") LocalDate endDate);

    List<OaSeal> selectByExpireDateExcludingStatus(@Param("excludedStatus") String excludedStatus,
                                                   @Param("expireDate") LocalDate expireDate);

    int markReturnedAvailable(@Param("sealId") Long sealId,
                              @Param("status") String status,
                              @Param("updateBy") String updateBy,
                              @Param("updateTime") LocalDateTime updateTime);

    int clearBorrowDueTime(@Param("sealId") Long sealId);

    int softDeleteByVersion(@Param("sealId") Long sealId,
                            @Param("tenantId") Long tenantId,
                            @Param("version") Integer version,
                            @Param("nextVersion") Integer nextVersion,
                            @Param("updateBy") String updateBy,
                            @Param("updateTime") LocalDateTime updateTime);
}
