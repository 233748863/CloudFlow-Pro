package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.OaContractMilestone;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface OaContractMilestoneMapper extends BaseMapper<OaContractMilestone> {

    Page<OaContractMilestone> selectMilestonePage(Page<OaContractMilestone> page,
                                                  @Param("contractId") Long contractId,
                                                  @Param("status") String status);

    List<OaContractMilestone> selectByContractId(@Param("contractId") Long contractId);

    List<OaContractMilestone> selectOverdueMilestones(@Param("today") LocalDate today,
                                                      @Param("limit") int limit);
}
