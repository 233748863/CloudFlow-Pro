package com.cloudflow.hr.domain.vo.settlement;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 离职结算 OA 资产核查证据 VO（替代 Controller 直接暴露 ObjectNode）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "HrSettlementAssetObservationVO", description = "离职结算资产核查观测 VO")
public class HrSettlementAssetObservationVO {

    @Schema(description = "资产核查 JSON 证据")
    private JsonNode evidence;
}
