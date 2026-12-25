package com.cloudflow.crm.domain.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class CrmTargetListDetailVO {
    private CrmTargetListVO list;
    private List<CrmTargetListMemberVO> members = new ArrayList<>();
    private Integer visibleMemberCount;
}
