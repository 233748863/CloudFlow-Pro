package com.cloudflow.crm.domain.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class CrmCampaignDetailVO {
    private CrmCampaignVO campaign;
    private List<CrmCampaignTargetListVO> targetLists = new ArrayList<>();
}
