package com.cloudflow.crm.domain.dto;

import lombok.Data;

@Data
public class CrmPriceBookQueryDTO {
    private String priceBookName;
    private String bookName;
    private String priceBookNo;
    private String bookCode;
    private String status;
}
