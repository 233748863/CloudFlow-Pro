package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaProjectMember;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class ProjectMemberVO implements Serializable {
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
    private Integer deleted;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static ProjectMemberVO from(OaProjectMember entity) {
        if (entity == null) {
            return null;
        }
        ProjectMemberVO vo = new ProjectMemberVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
