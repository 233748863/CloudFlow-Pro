package com.cloudflow.auth.domain.vo;

import lombok.Data;

import java.util.List;

@Data
public class CacheMonitorInfoVO {
    private String redisVersion;
    private String redisMode;
    private String usedMemoryHuman;
    private String usedMemoryPeakHuman;
    private String connectedClients;
    private String uptimeInSeconds;
    private String keyspaceHits;
    private String keyspaceMisses;
    private Long dbSize;
    private String tenantScopePrefix;
    private List<CacheCommandStatVO> commandStats;
    private List<CacheKeyGroupVO> keyGroups;
}
