package com.cloudflow.workflow.service;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.security.im.ImTaskCallbacks;
import com.cloudflow.workflow.domain.vo.RemoteReferenceModels;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryUserVO;
import com.cloudflow.workflow.service.remote.ImCallbackVerificationClient;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
@RequiredArgsConstructor
public class WorkflowImCallbackGuard {
    private final ImCallbackVerificationClient verifier;
    private final WorkflowDirectoryService directoryService;

    public ImTaskCallbacks.Actor verify(ImTaskCallbacks.Request request) {
        R<ImTaskCallbacks.Actor> result = verifier.verify(request);
        if (result == null || !result.isSuccess() || result.getData() == null) {
            int code = result != null && (result.getCode() == 403 || result.getCode() == 409) ? result.getCode() : 503;
            throw new ServiceException("企业通信审批身份核验失败", code);
        }
        ImTaskCallbacks.Actor actor = result.getData();
        if (!actor.request().equals(request)) {
            throw stale();
        }
        return actor;
    }

    public void require(ImTaskCallbacks.Actor actor) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw stale();
        }
        DirectoryUserVO activeUser = directoryService.getActiveUser(actor.tenantId(), actor.userId());
        if (activeUser == null) {
            throw stale();
        }
        R<Boolean> unchanged = verifier.assertUnchanged(actor);
        if (unchanged == null || !unchanged.isSuccess() || !Boolean.TRUE.equals(unchanged.getData())) {
            throw stale();
        }
    }

    public RemoteReferenceModels.ImCallbackHistoryContextVO historyContext(ImTaskCallbacks.Request request) {
        R<RemoteReferenceModels.ImCallbackHistoryContextVO> result = verifier.historyContext(request);
        return result != null && result.isSuccess() ? result.getData() : null;
    }

    private static ServiceException stale() {
        return new ServiceException("企业通信审批依据已变化", 409);
    }
}
