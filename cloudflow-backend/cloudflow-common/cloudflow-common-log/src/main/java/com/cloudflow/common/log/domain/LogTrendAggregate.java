package com.cloudflow.common.log.domain;

import lombok.Data;

@Data
public class LogTrendAggregate {
    private String date;
    private Long success;
    private Long fail;
}
