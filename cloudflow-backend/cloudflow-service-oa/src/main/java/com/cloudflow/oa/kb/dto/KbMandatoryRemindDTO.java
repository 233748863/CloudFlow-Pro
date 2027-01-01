package com.cloudflow.oa.kb.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 必读制度未读人员催办 DTO。
 */
@Data
public class KbMandatoryRemindDTO {

    private List<Long> userIds;

    @Size(max = 200, message = "催办附言不能超过200个字符")
    private String remark;
}
