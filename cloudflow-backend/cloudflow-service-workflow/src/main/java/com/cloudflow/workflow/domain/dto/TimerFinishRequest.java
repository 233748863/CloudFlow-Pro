package com.cloudflow.workflow.domain.dto;

import java.io.Serializable;
import lombok.Data;

/**
 * 人工提前结束定时节点请求 DTO。
 */
@Data
public class TimerFinishRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private String reason;
}
