package com.cloudflow.common.core.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

@Data
public class PortalTicketVO {
    private Long ticketId;
    private String ticketNo;
    private String title;
    private String description;
    private String severity;
    private String issueType;
    private String status;
    private String slaStatus;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime openedTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime firstResponseDue;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime firstResponseTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime resolutionDue;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime resolvedTime;
    private boolean responseBreached;
    private boolean resolutionBreached;
    private String solution;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime solutionPublishedTime;
    private Integer csatScore;
    private String csatComment;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime csatTime;
    private List<PortalFileVO> attachments = List.of();
    private List<PortalTicketMessageVO> messages = List.of();
}
