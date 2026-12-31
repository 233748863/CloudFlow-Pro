package com.cloudflow.workflow.service.callback;

import com.cloudflow.common.workflow.callback.domain.ApprovalResultDTO;
import com.cloudflow.workflow.domain.entity.WfDeadLetter;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfDeadLetterMapper;
import com.cloudflow.workflow.service.integration.WorkflowAuditService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 回调与外部 HTTP 触发器死信队列重放与忽略服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeadLetterReplayService {

    private final WfDeadLetterMapper deadLetterMapper;
    private final CallbackStreamRelay callbackStreamRelay;
    private final HttpTriggerAsyncExecutor httpTriggerAsyncExecutor;
    private final WorkflowAuditService auditService;
    private final ObjectMapper objectMapper;

    public void replay(Long id) {
        WfDeadLetter dlq = deadLetterMapper.selectById(id);
        if (dlq == null) {
            throw WorkflowException.notFound("死信记录不存在: " + id);
        }
        if ("REPLAYED".equals(dlq.getStatus())) {
            return;
        }
        try {
            if ("BIZ_CALLBACK".equals(dlq.getSourceType())) {
                ApprovalResultDTO dto = objectMapper.readValue(dlq.getPayloadJson(), ApprovalResultDTO.class);
                callbackStreamRelay.deliverToStream(dlq.getStreamKey(), dto);
            } else if ("HTTP_TRIGGER".equals(dlq.getSourceType())) {
                httpTriggerAsyncExecutor.replayFromDeadLetter(dlq);
            } else {
                throw WorkflowException.validationError("不支持重放的死信类型: " + dlq.getSourceType());
            }
            dlq.setStatus("REPLAYED");
            dlq.setRetryCount((dlq.getRetryCount() == null ? 0 : dlq.getRetryCount()) + 1);
            dlq.setUpdateTime(LocalDateTime.now());
            deadLetterMapper.updateById(dlq);
            auditService.record("DLQ_REPLAY", "DLQ", String.valueOf(id), dlq.getInstanceId(),
                    "运维重放死信成功", Map.of("sourceType", dlq.getSourceType(), "streamKey", dlq.getStreamKey()));
        } catch (WorkflowException ex) {
            throw ex;
        } catch (Exception ex) {
            dlq.setRetryCount((dlq.getRetryCount() == null ? 0 : dlq.getRetryCount()) + 1);
            dlq.setLastError(ex.getMessage());
            dlq.setUpdateTime(LocalDateTime.now());
            deadLetterMapper.updateById(dlq);
            throw WorkflowException.invalidState("死信重放失败: " + ex.getMessage());
        }
    }

    public void ignore(Long id, String note) {
        WfDeadLetter dlq = deadLetterMapper.selectById(id);
        if (dlq == null) {
            throw WorkflowException.notFound("死信记录不存在: " + id);
        }
        dlq.setStatus("IGNORED");
        if (note != null && !note.isBlank()) {
            dlq.setLastError("[IGNORED] " + note);
        }
        dlq.setUpdateTime(LocalDateTime.now());
        deadLetterMapper.updateById(dlq);
        auditService.record("DLQ_IGNORE", "DLQ", String.valueOf(id), dlq.getInstanceId(),
                note != null ? note : "运维标记忽略死信", Map.of("sourceType", dlq.getSourceType()));
    }
}
