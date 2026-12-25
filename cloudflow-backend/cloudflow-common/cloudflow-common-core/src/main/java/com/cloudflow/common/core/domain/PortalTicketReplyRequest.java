package com.cloudflow.common.core.domain;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PortalTicketReplyRequest {
    @NotBlank(message = "补充说明不能为空")
    @Size(max = 1000, message = "补充说明不能超过1000字")
    private String content;
}
