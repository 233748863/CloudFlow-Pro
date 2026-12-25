package com.cloudflow.auth.domain.vo;

import lombok.Data;

@Data
public class CacheKeyDetailVO {
    private String key;
    private String type;
    private Long ttl;
    private Long size;
    private String value;
    private Boolean masked;
}
