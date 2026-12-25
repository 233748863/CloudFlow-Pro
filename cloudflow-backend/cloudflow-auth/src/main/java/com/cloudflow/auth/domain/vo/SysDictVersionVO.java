package com.cloudflow.auth.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 字典历史版本视图。
 */
@Data
public class SysDictVersionVO {
    private Long id;
    private String dictType;
    private Integer versionNo;
    private String snapshotJson;
    private String publishedBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime publishedAt;
}
