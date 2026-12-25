package com.cloudflow.oa.mapper;

import com.cloudflow.oa.domain.BizExpenseClaim;
import com.cloudflow.oa.domain.BizPaymentRequest;
import com.cloudflow.oa.domain.BizPurchaseRequest;
import com.cloudflow.oa.domain.BusinessTrip;
import com.cloudflow.oa.domain.OaLicenseBorrow;
import com.cloudflow.oa.domain.OaSealApplication;
import com.cloudflow.oa.domain.VehicleUsage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OaEmployeeOffboardMapper {

    List<BusinessTrip> selectCancellableTrips(@Param("tenantId") Long tenantId,
                                              @Param("userId") Long userId,
                                              @Param("statuses") List<String> statuses);

    List<OaSealApplication> selectCancellableSealApplications(@Param("tenantId") Long tenantId,
                                                              @Param("userId") Long userId,
                                                              @Param("statuses") List<String> statuses);

    List<OaLicenseBorrow> selectCancellableLicenseBorrows(@Param("tenantId") Long tenantId,
                                                          @Param("userId") Long userId,
                                                          @Param("statuses") List<String> statuses);

    List<VehicleUsage> selectCancellableVehicleUsages(@Param("tenantId") Long tenantId,
                                                      @Param("applicantId") Long applicantId,
                                                      @Param("statuses") List<String> statuses);

    List<BizExpenseClaim> selectCancellableExpenseClaims(@Param("tenantId") Long tenantId,
                                                         @Param("userId") Long userId,
                                                         @Param("statuses") List<String> statuses);

    List<BizPaymentRequest> selectCancellablePaymentRequests(@Param("tenantId") Long tenantId,
                                                             @Param("userId") Long userId,
                                                             @Param("statuses") List<String> statuses);

    List<BizPurchaseRequest> selectCancellablePurchaseRequests(@Param("tenantId") Long tenantId,
                                                               @Param("userId") Long userId,
                                                               @Param("statuses") List<String> statuses);
}
