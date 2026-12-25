package com.cloudflow.crm.domain.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;

import java.io.Serializable;

@Data
public class CrmServiceTicketResolveDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String solution;
    @JsonAlias("publishToPortal")
    private Boolean syncToPortal;
    private Integer version;
}
