package com.cloudflow.crm.domain.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class CrmCampaignAudienceVO {
    private Integer includedCount;
    private Integer excludedCount;
    private Integer optedOutCount;
    private Integer invalidEmailCount;
    private Integer duplicateCount;
    private Integer recipientCount;
    private Integer sampleLimit;
    private List<CrmTargetListMemberVO> members = new ArrayList<>();
}
