package com.cloudflow.crm.domain.dto;

import lombok.Data;

import java.util.List;

@Data
public class CrmTargetListSaveDTO {
    private TargetListItemDTO list;
    private CrmAudienceCondition condition;
    private List<TargetListMemberDTO> members;

    @Data
    public static class TargetListItemDTO {
        private Long listId;
        private String listCode;
        private String listName;
        private String description;
        private String sourceType;
        private String queryCondition;
        private Long ownerId;
        private Long deptId;
        private String status;
        private Integer version;
    }

    @Data
    public static class TargetListMemberDTO {
        private Long memberId;
        private Long listId;
        private String memberType;
        private Long memberRefId;
        private String memberName;
        private String email;
        private String phone;
        private Integer optedOutFlag;
    }
}
