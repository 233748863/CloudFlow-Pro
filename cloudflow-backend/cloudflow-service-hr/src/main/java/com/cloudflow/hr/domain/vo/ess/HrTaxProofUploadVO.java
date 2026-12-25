package com.cloudflow.hr.domain.vo.ess;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 专项附加扣除证明上传结果 VO。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "HrTaxProofUploadVO", description = "专项附加扣除证明上传结果 VO")
public class HrTaxProofUploadVO {

    private Long fileId;
    private String fileName;
    private String reference;
}
