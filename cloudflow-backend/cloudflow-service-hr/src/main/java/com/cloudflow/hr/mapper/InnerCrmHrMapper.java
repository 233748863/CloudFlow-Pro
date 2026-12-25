package com.cloudflow.hr.mapper;

import com.cloudflow.hr.domain.vo.inner.InnerCrmActiveOwnerVO;
import com.cloudflow.hr.domain.vo.inner.InnerCrmCompChangeVO;
import com.cloudflow.hr.domain.vo.inner.InnerCrmCompComponentVO;
import com.cloudflow.hr.domain.vo.inner.InnerCrmPayrollPeriodVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * HR 供 CRM 内部接口只读查询 Mapper（100% SQL 位于 XML）。
 */
@Mapper
public interface InnerCrmHrMapper {

    List<InnerCrmPayrollPeriodVO> selectPayrollPeriods(@Param("tenantId") Long tenantId,
                                                       @Param("status") String status);

    List<InnerCrmCompComponentVO> selectCompComponents(@Param("tenantId") Long tenantId,
                                                       @Param("status") Integer status,
                                                       @Param("componentType") String componentType,
                                                       @Param("taxable") Integer taxable);

    List<InnerCrmCompChangeVO> selectCompChangesByIds(@Param("tenantId") Long tenantId,
                                                      @Param("compChangeIds") List<Long> compChangeIds);

    List<InnerCrmActiveOwnerVO> selectActiveOwners(@Param("tenantId") Long tenantId);
}
