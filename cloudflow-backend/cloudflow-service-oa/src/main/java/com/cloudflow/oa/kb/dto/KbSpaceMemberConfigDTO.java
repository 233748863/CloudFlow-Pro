package com.cloudflow.oa.kb.dto;

import jakarta.validation.Valid;
import lombok.Data;

import java.util.List;

/**
 * 知识空间成员权限批量配置 DTO。
 */
@Data
public class KbSpaceMemberConfigDTO {

    @Valid
    private List<KbPermissionEntryDTO> members;
}
