package com.cloudflow.hr.domain.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Data
public class HrTrainingCoursePayload {

    private Long id;

    private Long tenantId;
    private String courseCode;
    private String courseName;
    private Long categoryId;
    private Long instructorId;
    private String mode;
    private BigDecimal durationHours;
    private BigDecimal creditHours;
    private String coverUrl;

    private List<Long> materials;

    private String description;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;
    private Integer deleted;
    private Integer version;

    @JsonIgnore
    private boolean skillTargetSupplied;

    @JsonAnySetter
    public void captureAdditionalField(String name, Object value) {
        if (Set.of("skillId", "targetLevel", "skill_id", "target_level").contains(name)) {
            skillTargetSupplied = true;
        }
    }
}
