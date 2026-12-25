package com.cloudflow.auth.domain.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class SysUserBlacklistSaveDTO {
    private Long id;
    private Long userId;
    private String userName;
    private String status;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expireAt;
    private String reason;
    private Integer version;
}
