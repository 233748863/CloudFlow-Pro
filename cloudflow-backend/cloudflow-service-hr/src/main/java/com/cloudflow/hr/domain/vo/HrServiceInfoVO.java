package com.cloudflow.hr.domain.vo;

import lombok.Data;

import java.util.List;

@Data
public class HrServiceInfoVO {
    private String name;
    private String description;
    private String version;
    private List<String> modules;
}
