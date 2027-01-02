package com.cloudflow.common.security.oauth2;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import java.time.LocalDateTime;
import java.util.Map;

public final class OAuthResources {
    private OAuthResources() { }

    @JsonSerialize(using = OAuthTransportSerializers.Verification.class)
    public record Verification(String tokenHash) {
        @Override public String toString() { return "OAuthVerification[REDACTED]"; }
    }
    @JsonSerialize(using = OAuthTransportSerializers.CustomerQuery.class)
    public record CustomerQuery(String tokenHash, int pageNum, int pageSize, String name) {
        @Override public String toString() { return "OAuthCustomerQuery[REDACTED]"; }
    }
    @JsonSerialize(using = OAuthTransportSerializers.CustomerRequest.class)
    public record CustomerRequest(String tokenHash, Long customerId) {
        @Override public String toString() { return "OAuthCustomerRequest[REDACTED]"; }
    }
    @JsonSerialize(using = OAuthTransportSerializers.InstanceRequest.class)
    public record InstanceRequest(String tokenHash, String instanceId) {
        @Override public String toString() { return "OAuthInstanceRequest[REDACTED]"; }
    }
    public record Customer(Long customerId, String customerCode, String customerName, String customerType, String industry, String status) { }
    public record Instance(String instanceId, String processNo, String title, String status, LocalDateTime startTime,
            LocalDateTime endTime, String formState, Map<String, Object> formFields) {
        public Instance { formFields = java.util.Collections.unmodifiableMap(new java.util.LinkedHashMap<>(formFields)); }
    }

    public record CustomerCreateRequest(
            String tokenHash, String customerName, String customerType, String industry, String phone, String remark) {
        @Override public String toString() { return "OAuthCustomerCreateRequest[REDACTED]"; }
    }

    public record LeadCreateRequest(
            String tokenHash, String leadName, String companyName, String phone, String email, String source, String remark) {
        @Override public String toString() { return "OAuthLeadCreateRequest[REDACTED]"; }
    }

    public record ContractQuery(String tokenHash, int pageNum, int pageSize, String keyword, String status) {
        @Override public String toString() { return "OAuthContractQuery[REDACTED]"; }
    }

    public record ContractSummary(
            Long contractId, String contractNo, String contractName, String counterpartyName,
            java.math.BigDecimal amount, String currency, String status, Integer signedFlag) { }

    public record ExpenseCreateRequest(
            String tokenHash, String title, java.math.BigDecimal amount, String expenseType, String remark) {
        @Override public String toString() { return "OAuthExpenseCreateRequest[REDACTED]"; }
    }

    public record EmployeeQuery(String tokenHash, int pageNum, int pageSize, String keyword) {
        @Override public String toString() { return "OAuthEmployeeQuery[REDACTED]"; }
    }

    public record EmployeeDirectoryItem(
            Long employeeId, String employeeNo, String name, String deptName,
            String positionName, String employeeStatus, java.time.LocalDate hireDate) { }

    public record CreatedResource(Long id, String bizNo, String status) { }
}
