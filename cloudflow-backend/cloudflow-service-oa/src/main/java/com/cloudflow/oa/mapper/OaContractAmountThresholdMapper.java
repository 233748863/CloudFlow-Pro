package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.oa.domain.OaContractAmountThreshold;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.util.List;

@Mapper
public interface OaContractAmountThresholdMapper extends BaseMapper<OaContractAmountThreshold> {

    Page<OaContractAmountThreshold> selectThresholdPage(Page<OaContractAmountThreshold> page,
                                                        @Param("keyword") String keyword,
                                                        @Param("businessUnit") String businessUnit,
                                                        @Param("amountTier") String amountTier,
                                                        @Param("status") String status);

    List<OaContractAmountThreshold> selectActiveList();

    List<OaContractAmountThreshold> selectMatchCandidates(@Param("tenantId") Long tenantId,
                                                          @Param("businessUnit") String businessUnit,
                                                          @Param("amount") BigDecimal amount);
}
