package com.cloudflow.oa.domain.dto;

import com.cloudflow.oa.domain.OaProjectMember;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.time.LocalDate;

@Data
public class ProjectMemberRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long tenantId;
    private Long projectId;
    private Long userId;
    private String userName;
    private String roleCode;
    private String roleName;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate joinDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate leaveDate;
    private Integer billableFlag;

    public OaProjectMember toEntity() {
        OaProjectMember entity = new OaProjectMember();
        BeanUtils.copyProperties(this, entity);
        return entity;
    }
}
