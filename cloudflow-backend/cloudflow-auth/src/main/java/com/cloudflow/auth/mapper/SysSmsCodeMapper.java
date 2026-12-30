package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.auth.domain.SysSmsCode;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface SysSmsCodeMapper extends BaseMapper<SysSmsCode> {

    long countSentSince(@Param("tenantId") Long tenantId,
                        @Param("phone") String phone,
                        @Param("bizScene") String bizScene,
                        @Param("since") LocalDateTime since);

    List<SysSmsCode> selectActiveCodes(@Param("tenantId") Long tenantId,
                                       @Param("phone") String phone,
                                       @Param("bizScene") String bizScene,
                                       @Param("now") LocalDateTime now);

    int incrementVerifyFailCount(@Param("codeId") Long codeId,
                                 @Param("tenantId") Long tenantId,
                                 @Param("phone") String phone,
                                 @Param("bizScene") String bizScene,
                                 @Param("now") LocalDateTime now);

    int markCodeUsed(@Param("codeId") Long codeId,
                     @Param("tenantId") Long tenantId,
                     @Param("phone") String phone,
                     @Param("bizScene") String bizScene,
                     @Param("now") LocalDateTime now);
}
