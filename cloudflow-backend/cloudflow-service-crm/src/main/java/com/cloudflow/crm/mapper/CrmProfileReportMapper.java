package com.cloudflow.crm.mapper;

import lombok.Data;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CrmProfileReportMapper {

    List<BucketCount> selectLeadFunnel(
            @Param("allScope") boolean allScope,
            @Param("scopeUserId") Long scopeUserId,
            @Param("scopeDeptIds") List<Long> scopeDeptIds);

    List<BucketCount> selectLeadDistribution(
            @Param("dimension") String dimension,
            @Param("allScope") boolean allScope,
            @Param("scopeUserId") Long scopeUserId,
            @Param("scopeDeptIds") List<Long> scopeDeptIds);

    List<BucketCount> selectCustomerDistribution(
            @Param("dimension") String dimension,
            @Param("allScope") boolean allScope,
            @Param("scopeUserId") Long scopeUserId,
            @Param("scopeDeptIds") List<Long> scopeDeptIds);

    @Data
    class BucketCount {
        private String bucket;
        private Long cnt;
    }
}
