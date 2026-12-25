package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaContractPaymentSchedule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface OaContractPaymentScheduleMapper extends BaseMapper<OaContractPaymentSchedule> {

    List<OaContractPaymentSchedule> selectByContractId(@Param("contractId") Long contractId);

    List<OaContractPaymentSchedule> selectOverduePayments(@Param("today") LocalDate today,
                                                          @Param("limit") int limit);
}
