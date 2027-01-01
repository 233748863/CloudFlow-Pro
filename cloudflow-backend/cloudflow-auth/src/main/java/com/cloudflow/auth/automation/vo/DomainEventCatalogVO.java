package com.cloudflow.auth.automation.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 平台标准领域事件目录展示视图。
 */
@Data
public class DomainEventCatalogVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String eventType;
    private String module;
    private String eventName;
    private String description;
    private List<String> fields;
    private Boolean allowAutomation;
    private Boolean allowWebhook;
    private String status;
}
