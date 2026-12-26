package com.cloudflow.auth.domain.vo;

import lombok.Data;

@Data
public class InnerPostVO {
    private Long postId;
    private String postCode;
    private String postName;
    private String status;
}
