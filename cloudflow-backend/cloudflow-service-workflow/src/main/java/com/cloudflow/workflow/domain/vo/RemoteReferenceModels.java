package com.cloudflow.workflow.domain.vo;

import lombok.Data;

@Data
public class RemoteReferenceModels {

    @Data
    public static class DictDataVO {
        private String dictType;
        private String dictValue;
        private String dictLabel;
        private Integer dictSort;
    }

    @Data
    public static class PostVO {
        private Long postId;
        private String postCode;
        private String postName;
        private String status;
    }

    @Data
    public static class HrEmployeeRefVO {
        private Long id;
        private String name;
        private String employeeNo;
        private Long deptId;
        private Long postId;
        private Long positionId;
        private String positionName;
    }

    @Data
    public static class HrPositionRefVO {
        private Long id;
        private String positionName;
        private Long postId;
        private Integer status;
    }

    @Data
    public static class ImCallbackHistoryContextVO {
        private String taskId;
        private Long receiverUserId;
        private String actionType;
    }
}
