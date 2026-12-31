package com.cloudflow.workflow.domain.dto.inner;

import com.cloudflow.workflow.domain.dsl.GovernanceContract;
import java.io.Serializable;
import java.util.List;
import java.util.Map;
import lombok.Data;

@Data
public class InternalProcessStartReq implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long tenantId;
    private String processDefKey;
    private String businessKey;
    private Long startUserId;
    private String startUserName;
    private Map<String, Object> variables;
    private Map<String, List<Long>> nodeAssignees;
    private GovernanceContract governance;
}
