package com.cloudflow.hr.domain.vo.compensation;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Schema(name = "HrTaxSlabDetailVO", description = "个税税率档位 VO")
public class HrTaxSlabDetailVO {

    private Long slabDetailId;
    private Long slabId;
    private Integer levelNo;
    private BigDecimal fromAmount;
    private BigDecimal toAmount;
    private BigDecimal taxRate;
    private BigDecimal quickDeduction;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
