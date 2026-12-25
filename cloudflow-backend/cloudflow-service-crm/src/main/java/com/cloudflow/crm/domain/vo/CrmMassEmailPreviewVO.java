package com.cloudflow.crm.domain.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class CrmMassEmailPreviewVO {
    private Integer includedCount;
    private Integer excludedCount;
    private Integer optedOutCount;
    private Integer invalidEmailCount;
    private Integer duplicateCount;
    private Integer recipientCount;
    private Integer sampleLimit;
    private List<CrmTargetListMemberVO> members = new ArrayList<>();
    private Long massEmailId;
    private Integer version;
    private String previewDigest;
    private Integer confirmationThreshold;
    private Boolean requiresConfirmation;
    private Boolean ready;
    private String reason;
    private String previewHtml;
    private CrmMassEmailPolicyVO policy;
}
