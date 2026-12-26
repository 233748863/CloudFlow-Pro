package com.cloudflow.oa.mapper;

import com.cloudflow.oa.domain.vo.InnerOaPaymentSourceVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface InnerOaPaymentQueryMapper {

    InnerOaPaymentSourceVO selectPaymentSource(@Param("tenantId") Long tenantId,
                                               @Param("paymentId") Long paymentId);

    String selectPaymentOutboxPayload(@Param("tenantId") Long tenantId,
                                      @Param("eventId") String eventId,
                                      @Param("paymentId") Long paymentId,
                                      @Param("eventType") String eventType);
}
