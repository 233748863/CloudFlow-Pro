package com.cloudflow.workflow.domain.dto.inner;

import java.io.Serializable;
import java.util.List;
import lombok.Data;

public final class RemoteFormFileModels {

    private RemoteFormFileModels() {
    }

    @Data
    public static class BindReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long tenantId;
        private String definitionId;
        private String instanceId;
        private String userName;
        private String fieldPath;
        private List<Long> fileIds;
    }

    @Data
    public static class OwnedQueryReq implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long tenantId;
        private String userName;
        private Long fileId;
        private String definitionId;
        private String instanceId;
        private String fieldPath;
    }

    @Data
    public static class FileMetaVO implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long fileId;
        private String fileName;
        private Long size;
        private String extension;
        private String owner;
        private String businessId;
        private String definitionId;
        private String fieldPath;
        private String instanceId;
    }
}
