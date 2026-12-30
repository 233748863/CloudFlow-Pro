package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.OaRiskAlert;
import com.cloudflow.oa.domain.VehicleMaintenance;
import com.cloudflow.oa.domain.VehicleViolation;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class VehicleProfileVO {

    private VehicleVO vehicle;

    private VehicleUsageVO currentUsage;

    private VehicleUsageVO nextUsage;

    private List<VehicleUsageVO> recentUsages;

    private List<VehicleExpenseVO> recentExpenses;

    private List<VehicleMaintenance> maintenances;

    private List<VehicleViolation> violations;

    private List<OaRiskAlert> risks;

    private BigDecimal expenseAmount30d;

    private BigDecimal expenseAmount90d;

    private BigDecimal tripDistance30d;

    private BigDecimal costPerKm30d;
}
