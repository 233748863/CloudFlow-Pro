package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaContractMilestone;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface OaContractMilestoneMapper extends BaseMapper<OaContractMilestone> {

    List<OaContractMilestone> selectByContractId(@Param("contractId") Long contractId);

    List<OaContractMilestone> selectOverdueMilestones(@Param("today") LocalDate today,
                                                      @Param("limit") int limit);
}
