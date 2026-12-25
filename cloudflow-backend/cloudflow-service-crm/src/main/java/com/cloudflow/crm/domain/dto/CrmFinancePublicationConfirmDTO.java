package com.cloudflow.crm.domain.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

@Data
public class CrmFinancePublicationConfirmDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer version;
    private Boolean publish;
    private List<Long> fileIds;
}
