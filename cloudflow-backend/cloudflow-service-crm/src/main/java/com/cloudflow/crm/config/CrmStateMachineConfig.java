package com.cloudflow.crm.config;

import com.cloudflow.common.statemachine.core.StateMachine;
import com.cloudflow.common.statemachine.core.StateMachineRegistry;
import com.cloudflow.crm.enums.CrmLeadEvent;
import com.cloudflow.crm.enums.CrmLeadStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * CRM 模块统一状态机注册配置（单一线索生命周期：NEW -> CONTACTED -> QUALIFYING -> QUALIFIED -> DISQUALIFIED / CONVERTED）
 */
@Component
@RequiredArgsConstructor
public class CrmStateMachineConfig implements CommandLineRunner {

    private final StateMachineRegistry registry;

    @Override
    public void run(String... args) {
        StateMachine<CrmLeadStatus, CrmLeadEvent> crmLeadSM =
                StateMachine.builder("CrmLead", CrmLeadStatus.class, CrmLeadEvent.class)
                        .transition(CrmLeadStatus.NEW, CrmLeadEvent.CONTACT, CrmLeadStatus.CONTACTED)
                        .transition(CrmLeadStatus.NEW, CrmLeadEvent.START_QUALIFY, CrmLeadStatus.QUALIFYING)
                        .transition(CrmLeadStatus.CONTACTED, CrmLeadEvent.START_QUALIFY, CrmLeadStatus.QUALIFYING)
                        .transition(CrmLeadStatus.NEW, CrmLeadEvent.QUALIFY, CrmLeadStatus.QUALIFIED)
                        .transition(CrmLeadStatus.CONTACTED, CrmLeadEvent.QUALIFY, CrmLeadStatus.QUALIFIED)
                        .transition(CrmLeadStatus.QUALIFYING, CrmLeadEvent.QUALIFY, CrmLeadStatus.QUALIFIED)
                        .transition(CrmLeadStatus.NEW, CrmLeadEvent.DISQUALIFY, CrmLeadStatus.DISQUALIFIED)
                        .transition(CrmLeadStatus.CONTACTED, CrmLeadEvent.DISQUALIFY, CrmLeadStatus.DISQUALIFIED)
                        .transition(CrmLeadStatus.QUALIFYING, CrmLeadEvent.DISQUALIFY, CrmLeadStatus.DISQUALIFIED)
                        .transition(CrmLeadStatus.QUALIFIED, CrmLeadEvent.DISQUALIFY, CrmLeadStatus.DISQUALIFIED)
                        .transition(CrmLeadStatus.NEW, CrmLeadEvent.CONVERT, CrmLeadStatus.CONVERTED)
                        .transition(CrmLeadStatus.CONTACTED, CrmLeadEvent.CONVERT, CrmLeadStatus.CONVERTED)
                        .transition(CrmLeadStatus.QUALIFYING, CrmLeadEvent.CONVERT, CrmLeadStatus.CONVERTED)
                        .transition(CrmLeadStatus.QUALIFIED, CrmLeadEvent.CONVERT, CrmLeadStatus.CONVERTED)
                        .build();
        registry.register(crmLeadSM);
    }
}
