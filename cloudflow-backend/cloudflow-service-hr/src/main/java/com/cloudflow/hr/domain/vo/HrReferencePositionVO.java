package com.cloudflow.hr.domain.vo;

import lombok.Data;

@Data
public class HrReferencePositionVO {
    private Long id;
    private String positionName;
    private Long postId;
    private Integer status;
}
