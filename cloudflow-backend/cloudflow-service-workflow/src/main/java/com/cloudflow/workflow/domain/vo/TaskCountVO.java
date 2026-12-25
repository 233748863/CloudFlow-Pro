package com.cloudflow.workflow.domain.vo;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 用户任务计数视图（强类型 VO，替代 Map&lt;String, Integer&gt;）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaskCountVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private int pending;
    private int todoCount;
    private int completed;
    private int doneCount;
    private int myApplications;
    private int myInstanceCount;
}
