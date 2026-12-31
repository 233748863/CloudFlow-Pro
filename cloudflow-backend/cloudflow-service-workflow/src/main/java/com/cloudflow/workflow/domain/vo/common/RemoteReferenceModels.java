package com.cloudflow.workflow.domain.vo.common;

import java.io.Serializable;
import lombok.Data;

@Data
public class RemoteReferenceModels implements Serializable {
    private static final long serialVersionUID = 1L;

    @Data
    public static class DictDataVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String dictType;
        private String dictValue;
        private String dictLabel;
        private Integer dictSort;
    }

    @Data
    public static class PostVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long postId;
        private String postCode;
        private String postName;
        private String status;
    }

    @Data
    public static class HrEmployeeRefVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long id;
        private String name;
        private String employeeNo;
        private Long deptId;
        private Long postId;
        private Long positionId;
        private String positionName;
    }

    @Data
    public static class HrPositionRefVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long id;
        private String positionName;
        private Long postId;
        private Integer status;
    }

    @Data
    public static class ImCallbackHistoryContextVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String taskId;
        private Long receiverUserId;
        private String actionType;
    }
}
