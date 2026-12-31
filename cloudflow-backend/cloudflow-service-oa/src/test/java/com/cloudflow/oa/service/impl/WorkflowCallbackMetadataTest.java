package com.cloudflow.oa.service.impl;

import com.cloudflow.common.workflow.callback.util.WorkflowCallbackMetadata;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkflowCallbackMetadataTest {

    @Test
    void acceptsWfAndLegacyFReservationTokens() {
        String wfToken = "WF:" + UUID.randomUUID();
        String legacyToken = "F:" + UUID.randomUUID();

        Map<String, Object> expenseVars = WorkflowCallbackMetadata.variables("OA_EXPENSE_CLAIM", Map.of("oaRequestToken", wfToken));
        assertEquals(wfToken, expenseVars.get("oaRequestToken"));

        Map<String, Object> meetingVars = WorkflowCallbackMetadata.variables(WorkflowCallbackMetadata.MEETING_BOOKING, Map.of("oaRequestToken", wfToken));
        assertEquals(wfToken, meetingVars.get("oaRequestToken"));

        Map<String, Object> consumableVars = WorkflowCallbackMetadata.variables(WorkflowCallbackMetadata.CONSUMABLE_REQUEST, Map.of("oaRequestToken", legacyToken));
        assertEquals(legacyToken, consumableVars.get("oaRequestToken"));

        assertTrue(OaWorkflowBridgeServiceImpl.isReservationToken(wfToken));
        assertTrue(OaWorkflowBridgeServiceImpl.isReservationToken(legacyToken));
        assertFalse(OaWorkflowBridgeServiceImpl.isReservationToken("wfi_123456"));
    }

    @Test
    void allowsMissingTokenForNonStrictTypesAndRejectsInvalidOrMissingStrictTokens() {
        assertTrue(WorkflowCallbackMetadata.variables("OA_EXPENSE_CLAIM", Map.of()).isEmpty());
        assertTrue(WorkflowCallbackMetadata.variables("HR_TIME_REQUEST", null).isEmpty());

        assertThrows(IllegalArgumentException.class,
                () -> WorkflowCallbackMetadata.variables(WorkflowCallbackMetadata.CONSUMABLE_REQUEST, Map.of()));
        assertThrows(IllegalArgumentException.class,
                () -> WorkflowCallbackMetadata.variables(WorkflowCallbackMetadata.MEETING_BOOKING, Map.of()));
        assertThrows(IllegalArgumentException.class,
                () -> WorkflowCallbackMetadata.variables("OA_EXPENSE_CLAIM", Map.of("oaRequestToken", "INVALID-TOKEN")));
        assertThrows(IllegalArgumentException.class,
                () -> WorkflowCallbackMetadata.variables("OA_EXPENSE_CLAIM", Map.of("oaRequestToken", "WF:not-a-uuid")));
    }
}
