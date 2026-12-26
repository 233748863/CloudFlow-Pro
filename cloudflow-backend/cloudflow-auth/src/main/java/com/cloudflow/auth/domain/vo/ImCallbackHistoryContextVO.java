package com.cloudflow.auth.domain.vo;

import lombok.Data;

@Data
public class ImCallbackHistoryContextVO {
    private String taskId;
    private Long receiverUserId;
    private String actionType;
}
