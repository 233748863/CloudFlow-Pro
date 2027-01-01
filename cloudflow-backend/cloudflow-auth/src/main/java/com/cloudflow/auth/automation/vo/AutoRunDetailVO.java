package com.cloudflow.auth.automation.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 自动化运行轨迹与全步骤详情聚合视图。
 */
@Data
public class AutoRunDetailVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private AutoRunVO run;
    private List<AutoRunStepVO> steps;
}
