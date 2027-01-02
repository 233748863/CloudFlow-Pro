package com.cloudflow.workflow.config;

import com.cloudflow.common.workflow.callback.registry.BusinessTypeContributor;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeDef;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeRegistry;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.springframework.context.annotation.Configuration;

/**
 * 全站 50 类标准跨模块审批业务类型权威注册器（含兼容别名、Stream 路由、前端穿透路由与摘要中文字段标签）。
 */
@Configuration
public class WorkflowBusinessTypeContributor implements BusinessTypeContributor {

    private static final String STREAM_OA = "workflow:stream:approval-callback:oa";
    private static final String STREAM_HR = "workflow:stream:approval-callback:hr";
    private static final String STREAM_CRM = "workflow:stream:approval-callback:crm";
    private static final String STREAM_AUTH = "workflow:stream:approval-callback:auth";

    @Override
    public void contribute(BusinessTypeRegistry registry) {
        registerOaTypes(registry);
        registerHrTypes(registry);
        registerCrmTypes(registry);
        registerAuthTypes(registry);
    }

    private void registerOaTypes(BusinessTypeRegistry registry) {
        reg(registry, "OA_EXPENSE_CLAIM", List.of("expense_claim", "EXPENSE_CLAIM"), "oa", "biz_expense_claim",
                "费用报销", STREAM_OA, "/expense/claim?bizId={id}",
                labels("claimNo", "报销单号", "totalAmount", "报销总额", "expenseType", "费用类型", "departmentName", "承担部门", "reason", "报销事由"));
        reg(registry, "OA_PAYMENT_REQUEST", List.of("payment_request", "PAYMENT_REQUEST"), "oa", "biz_payment_request",
                "付款申请", STREAM_OA, "/payment/request?bizId={id}",
                labels("paymentNo", "付款单号", "amount", "付款金额", "payeeName", "收款方", "paymentType", "付款类型", "reason", "付款事由"));
        reg(registry, "OA_PURCHASE_REQUEST", List.of("purchase_request", "PURCHASE_REQUEST", "PURCHASE_ORDER"), "oa", "biz_purchase_request",
                "采购申请", STREAM_OA, "/office/purchase-request?bizId={id}",
                labels("requestNo", "采购单号", "totalAmount", "采购预算", "purchaseType", "采购类别", "supplierName", "建议供应商", "reason", "采购说明"));
        reg(registry, "OA_BUDGET_PLAN", List.of("budget_plan", "BUDGET_PLAN"), "oa", "oa_budget_plan",
                "预算计划", STREAM_OA, "/office/budget?bizId={id}",
                labels("budgetYear", "预算年度", "deptName", "预算部门", "totalAmount", "预算总额", "remark", "编制说明"));
        reg(registry, "OA_BUDGET_ADJUSTMENT", List.of("budget_adjustment", "BUDGET_ADJUSTMENT"), "oa", "oa_budget_adjustment",
                "预算调整", STREAM_OA, "/office/budget?tab=adjustment&bizId={id}",
                labels("adjustmentType", "调整类型", "adjustAmount", "调整金额", "deptName", "所属部门", "reason", "调整原因"));
        reg(registry, "OA_BUSINESS_TRIP", List.of("business_trip", "BUSINESS_TRIP"), "oa", "biz_business_trip",
                "出差申请", STREAM_OA, "/office/business-trip?bizId={id}",
                labels("destination", "出差目的地", "startDate", "出发日期", "endDate", "返程日期", "budgetAmount", "预估费用", "reason", "出差事由"));
        reg(registry, "OA_CONTRACT", List.of("biz_contract", "contract", "CONTRACT"), "oa", "oa_contract",
                "合同审批", STREAM_OA, "/office/contracts?bizId={id}",
                labels("contractNo", "合同编号", "contractName", "合同名称", "counterparty", "签约对方", "amount", "合同金额", "contractType", "合同类型"));
        reg(registry, "OA_CONSUMABLE_REQUEST", List.of("consumable_request", "CONSUMABLE_REQUEST"), "oa", "oa_consumable_request",
                "耗材领用", STREAM_OA, "/admin/consumable-request?bizId={id}",
                labels("requestNo", "领用单号", "itemSummary", "领用耗材", "totalQuantity", "总数量", "reason", "领用用途"));
        reg(registry, "OA_MEETING_BOOKING", List.of("meeting_booking", "MEETING_BOOKING"), "oa", "oa_schedule_event",
                "会议室预约", STREAM_OA, "/office/my-meetings?bizId={id}",
                labels("roomName", "会议室", "meetingTitle", "会议主题", "startTime", "开始时间", "endTime", "结束时间", "attendeeCount", "参会人数"));
        reg(registry, "OA_ASSET_MOVEMENT", List.of("asset_movement", "ASSET_MOVEMENT"), "oa", "oa_asset_movement",
                "资产异动", STREAM_OA, "/admin/asset?bizId={id}",
                labels("assetCode", "资产编码", "assetName", "资产名称", "movementType", "异动类型", "targetUserName", "接收人", "reason", "异动说明"));
        reg(registry, "OA_ASSET_REPAIR", List.of("asset_repair", "ASSET_REPAIR"), "oa", "oa_asset_repair",
                "资产维修", STREAM_OA, "/admin/asset?tab=repair&bizId={id}",
                labels("assetCode", "资产编码", "assetName", "资产名称", "estimatedCost", "预计维修费", "faultDesc", "故障描述"));
        reg(registry, "OA_PROJECT", List.of("project", "PROJECT"), "oa", "oa_project",
                "项目立项", STREAM_OA, "/office/project?bizId={id}",
                labels("projectCode", "项目编号", "projectName", "项目名称", "budgetAmount", "项目预算", "managerName", "项目负责人"));
        reg(registry, "OA_KNOWLEDGE_DOCUMENT", List.of("OA_KNOWLEDGE", "knowledge_document", "knowledge"), "oa", "oa_knowledge_document",
                "知识发布", STREAM_OA, "/office/knowledge?bizId={id}",
                labels("docTitle", "文档标题", "categoryName", "知识分类", "version", "版本号", "summary", "内容摘要"));
        reg(registry, "OA_SEAL_APPLICATION", List.of("seal_application", "SEAL_APPLICATION"), "oa", "oa_seal_application",
                "用印申请", STREAM_OA, "/office/seal-application?bizId={id}",
                labels("sealName", "印章名称", "fileName", "用印文件", "useCount", "用印次数", "isTakeOut", "是否外带", "reason", "用印事由"));
        reg(registry, "OA_SEAL_RENEWAL", List.of("seal_renewal", "SEAL_RENEWAL"), "oa", "oa_seal_renewal",
                "印章续期", STREAM_OA, "/office/seal-application?tab=seal-renewal&bizId={id}",
                labels("sealName", "印章名称", "originalReturnTime", "原定归还时间", "newReturnTime", "申请延期至", "reason", "续期原因"));
        reg(registry, "OA_LICENSE_BORROW", List.of("license_borrow", "LICENSE_BORROW"), "oa", "oa_license_borrow",
                "证照借用", STREAM_OA, "/office/license-borrow?bizId={id}",
                labels("licenseName", "证照名称", "borrowDate", "借用日期", "expectedReturnDate", "预计归还日期", "reason", "借用事由"));
        reg(registry, "OA_LICENSE_RENEWAL", List.of("license_renewal", "LICENSE_RENEWAL"), "oa", "oa_license_renewal",
                "证照续期", STREAM_OA, "/office/license-borrow?tab=license-renewal&bizId={id}",
                labels("licenseName", "证照名称", "newReturnDate", "续期归还日", "reason", "续期事由"));
        reg(registry, "OA_VEHICLE_USAGE", List.of("vehicle_usage", "VEHICLE_USAGE"), "oa", "oa_vehicle_usage",
                "用车申请", STREAM_OA, "/admin/vehicle/usage?bizId={id}",
                labels("plateNumber", "车牌号", "destination", "目的地", "startTime", "出发时间", "endTime", "预计返程", "reason", "用车事由"));
        reg(registry, "OA_VISITOR_APPROVAL", List.of("visitor_approval", "VISITOR_APPROVAL"), "oa", "oa_visitor_record",
                "访客预约", STREAM_OA, "/admin/visitor?bizId={id}",
                labels("visitorName", "来访人姓名", "visitorCompany", "来访单位", "visitTime", "到访时间", "hostName", "接待人", "reason", "来访事由"));
        reg(registry, "OA_RFQ_AWARD", List.of("oa_rfq_award", "rfq_award", "RFQ_AWARD"), "oa", "oa_rfq",
                "采购询比价定标", STREAM_OA, "/office/procurement-rfq?bizId={id}",
                labels("rfqNo", "询价单号", "supplierName", "中标供应商", "awardAmount", "定标金额", "nonLowestReason", "非最低价理由"));
        reg(registry, "OA_SUPPLIER_GOVERNANCE", List.of("oa_supplier_governance", "supplier_governance", "SUPPLIER_GOVERNANCE"), "oa", "oa_supplier",
                "供应商准入与风控", STREAM_OA, "/office/procurement-rfq?tab=supplier&bizId={id}",
                labels("supplierCode", "供应商编码", "supplierName", "供应商名称", "actionType", "治理动作", "reason", "变更原因"));
        reg(registry, "OA_TIMESHEET_APPROVAL", List.of("oa_timesheet_approval", "timesheet_approval", "TIMESHEET_APPROVAL"), "oa", "oa_project_timesheet",
                "项目工时填报", STREAM_OA, "/office/project/timesheets?bizId={id}",
                labels("projectName", "所属项目", "workDate", "填报日期", "hours", "工时(小时)", "workContent", "工作内容"));
    }

    private void registerHrTypes(BusinessTypeRegistry registry) {
        reg(registry, "HR_TIME_REQUEST", List.of("time_request", "LEAVE_REQUEST"), "hr", "hr_time_request",
                "请假与假勤申请", STREAM_HR, "/hr/my/leave?bizId={id}",
                labels("leaveType", "假勤类型", "startTime", "开始时间", "endTime", "结束时间", "durationDays", "请假天数", "reason", "请假事由"));
        reg(registry, "HR_OVERTIME", List.of("overtime", "OVERTIME"), "hr", "hr_overtime_request",
                "加班申请", STREAM_HR, "/hr/overtime?bizId={id}",
                labels("overtimeDate", "加班日期", "hours", "加班时长(小时)", "compType", "补偿方式", "reason", "加班原因"));
        reg(registry, "HR_SHIFT_REQUEST", List.of("shift_request", "SHIFT_REQUEST"), "hr", "hr_shift_request",
                "调班申请", STREAM_HR, "/hr/shift-requests?bizId={id}",
                labels("originalShift", "原班次", "targetShift", "目标班次", "effectiveDate", "生效日期", "reason", "调班说明"));
        reg(registry, "HR_ATTENDANCE_APPEAL", List.of("attendance_appeal"), "hr", "hr_attendance_appeal",
                "考勤申诉", STREAM_HR, "/hr/attendance-appeals?bizId={id}",
                labels("appealDate", "异常日期", "appealType", "申诉类型", "reason", "申诉说明"));
        reg(registry, "HR_PAYROLL_CORRECTION", List.of("payroll_correction"), "hr", "hr_payroll_correction",
                "工资补正", STREAM_HR, "/hr/payroll?tab=correction&bizId={id}",
                labels("payrollPeriod", "薪资账期", "employeeName", "员工姓名", "adjustAmount", "补正金额", "reason", "补正原因"));
        reg(registry, "HR_LIFECYCLE", List.of("lifecycle", "HR_ONBOARD", "HR_TRANSFER", "HR_RESIGN"), "hr", "hr_lifecycle_application",
                "入转调离申请", STREAM_HR, "/hr/lifecycle?bizId={id}",
                labels("lifecycleType", "变动类型", "employeeName", "员工姓名", "targetDeptName", "目标部门", "effectiveDate", "生效日期", "reason", "变动说明"));
        reg(registry, "HR_SETTLEMENT", List.of("settlement", "FINAL_SETTLEMENT"), "hr", "hr_final_settlement",
                "离职结算复核", STREAM_HR, "/hr/final-settlements?bizId={id}",
                labels("employeeName", "离职员工", "settlementRevision", "结算轮次", "netPayAmount", "应发净额", "lastWorkDate", "最后工作日"));
        reg(registry, "HR_ADVANCE", List.of("advance", "EMPLOYEE_ADVANCE"), "hr", "hr_employee_advance",
                "员工借款", STREAM_HR, "/hr/advances?bizId={id}",
                labels("employeeName", "借款人", "amount", "借款金额", "repayPlan", "还款计划", "reason", "借款用途"));
        reg(registry, "HR_REFERRAL", List.of("referral"), "hr", "hr_employee_referral",
                "内推奖金审批", STREAM_HR, "/hr/referrals?bizId={id}",
                labels("referrerName", "推荐人", "candidateName", "被推荐人", "bonusAmount", "奖金金额"));
        reg(registry, "HR_RECRUITMENT", List.of("recruitment"), "hr", "hr_recruitment_requisition",
                "招聘需求审批", STREAM_HR, "/hr/recruitment?bizId={id}",
                labels("jobTitle", "招聘岗位", "deptName", "用人部门", "headcount", "招聘人数", "salaryRange", "薪资范围"));
        reg(registry, "HR_OFFER", List.of("OFFER", "offer"), "hr", "hr_offer",
                "录用 Offer 审批", STREAM_HR, "/hr/recruitment?tab=offer&bizId={id}",
                labels("candidateName", "候选人", "positionName", "拟任岗位", "baseSalary", "月薪", "onboardDate", "预计入职日"));
        reg(registry, "HR_COMP_CHANGE", List.of("comp_change"), "hr", "hr_comp_change",
                "薪酬调整审批", STREAM_HR, "/hr/compensation?tab=comp&bizId={id}",
                labels("employeeName", "员工姓名", "beforeSalary", "调前薪资", "afterSalary", "调后薪资", "effectiveDate", "生效日期"));
        reg(registry, "HR_PERFORMANCE_PLAN", List.of("performance_plan"), "hr", "hr_performance_objective",
                "绩效计划审批", STREAM_HR, "/hr/performance?bizId={id}",
                labels("employeeName", "被考核人", "cycleName", "考核周期", "goalCount", "目标项数"));
        reg(registry, "HR_PERFORMANCE_RESULT", List.of("performance_result"), "hr", "hr_performance_objective",
                "绩效结果审批", STREAM_HR, "/hr/performance?tab=result&bizId={id}",
                labels("employeeName", "被考核人", "cycleName", "考核周期", "finalScore", "最终得分", "grade", "绩效等级"));
        reg(registry, "HR_CERTIFICATE_REQUEST", List.of("CERTIFICATE", "certificate_request"), "hr", "hr_certificate_request",
                "证明开具申请", STREAM_HR, "/hr/ess?tab=certificate&bizId={id}",
                labels("certificateType", "证明类型", "employeeName", "申请人", "purpose", "开具用途"));
        reg(registry, "HR_CONTRACT_SIGN", List.of("contract_sign"), "hr", "hr_contract_signature",
                "电子合同签署", STREAM_HR, "/hr/relations?tab=contract&bizId={id}",
                labels("employeeName", "签署员工", "contractType", "合同类型", "startDate", "合同起始", "endDate", "合同截止"));
        reg(registry, "HR_TRAINING_ENROLLMENT", List.of("training_enrollment"), "hr", "hr_training_enrollment",
                "培训报名审批", STREAM_HR, "/hr/training?bizId={id}",
                labels("courseName", "课程名称", "employeeName", "报名员工", "feeAmount", "培训费用"));
        reg(registry, "HR_TALENT_REVIEW", List.of("talent_review"), "hr", "hr_talent_review",
                "人才盘点审批", STREAM_HR, "/hr/talent?bizId={id}",
                labels("reviewName", "盘点主题", "deptName", "盘点范围", "employeeCount", "盘点人数"));
        reg(registry, "HR_TALENT_SUCCESSION", List.of("talent_succession"), "hr", "hr_talent_succession_plan",
                "继任计划审批", STREAM_HR, "/hr/talent?tab=succession&bizId={id}",
                labels("positionName", "关键岗位", "successorCount", "候选继任人数", "planCycle", "规划周期"));
        reg(registry, "HR_BENEFIT_REQUEST", List.of("benefit_request"), "hr", "hr_benefit_request",
                "福利申领审批", STREAM_HR, "/hr/benefits?bizId={id}",
                labels("benefitName", "福利项目", "employeeName", "申请人", "amount", "申领金额"));
        reg(registry, "HR_MALL_ORDER", List.of("mall_order"), "hr", "hr_mall_order",
                "积分商城订单", STREAM_HR, "/hr/mall?bizId={id}",
                labels("orderNo", "订单号", "itemName", "兑换商品", "pointsCost", "消耗积分"));
        reg(registry, "HR_WORK_INJURY", List.of("work_injury"), "hr", "hr_work_injury",
                "工伤认定审批", STREAM_HR, "/hr/work-injuries?bizId={id}",
                labels("employeeName", "涉事员工", "incidentDate", "事发日期", "summary", "事故概述"));
        reg(registry, "HR_LABOR_DISPUTE", List.of("labor_dispute"), "hr", "hr_labor_dispute",
                "劳动争议审批", STREAM_HR, "/hr/labor-disputes?bizId={id}",
                labels("employeeName", "涉及员工", "disputeType", "争议类型", "claimAmount", "诉求金额"));
    }

    private void registerCrmTypes(BusinessTypeRegistry registry) {
        reg(registry, "CRM_QUOTE", List.of("quote", "crm_quote"), "crm", "crm_quote",
                "报价折扣审批", STREAM_CRM, "/office/crm/quotes?bizId={id}",
                labels("quoteNo", "报价单号", "customerName", "客户名称", "totalAmount", "报价金额", "discountRate", "折扣率"));
        reg(registry, "CRM_RENEWAL", List.of("renewal", "crm_renewal"), "crm", "crm_renewal",
                "续约审批", STREAM_CRM, "/office/crm/renewals?bizId={id}",
                labels("customerName", "客户名称", "contractNo", "原合同号", "renewalAmount", "续约金额", "renewalPeriod", "续约周期"));
        reg(registry, "CRM_CUSTOMER_CREDIT", List.of("customer_credit", "CRM_CREDIT"), "crm", "crm_approval",
                "客户授信额度审批", STREAM_CRM, "/crm/customers?tab=credit&bizId={id}",
                labels("customerName", "客户名称", "currentCredit", "原授信额度", "targetCredit", "申请额度", "reason", "授信依据"));
        reg(registry, "CRM_CUSTOMER_CLAIM", List.of("customer_claim", "CRM_APPROVAL"), "crm", "crm_approval",
                "公海客户领取/退回", STREAM_CRM, "/office/crm/pool?bizId={id}",
                labels("customerName", "客户名称", "claimType", "操作类型", "ownerName", "申请跟进人", "reason", "申请说明"));
        reg(registry, "CRM_CUSTOMER_LEVEL", List.of("customer_level"), "crm", "crm_approval",
                "客户分级变更", STREAM_CRM, "/crm/customers?bizId={id}",
                labels("customerName", "客户名称", "oldLevel", "原客户级别", "newLevel", "新客户级别", "reason", "变更理由"));
        reg(registry, "CRM_OPPORTUNITY_DOWNGRADE", List.of("opportunity_downgrade"), "crm", "crm_approval",
                "商机降级与输单", STREAM_CRM, "/crm/opportunities?bizId={id}",
                labels("opportunityName", "商机名称", "customerName", "客户名称", "amount", "预计金额", "reason", "降级/输单原因"));
        reg(registry, "CRM_REFUND", List.of("refund", "crm_refund"), "crm", "crm_approval",
                "回款退款审批", STREAM_CRM, "/crm/receivables?tab=refund&bizId={id}",
                labels("receiptNo", "原收款单号", "customerName", "客户名称", "refundAmount", "退款金额", "reason", "退款原因"));
    }

    private void registerAuthTypes(BusinessTypeRegistry registry) {
        reg(registry, "AUTH_DICT_CHANGE", List.of("dict_change", "SYS_DICT_CHANGE"), "auth", "sys_dict_change_approval",
                "高风险字典变更", STREAM_AUTH, "/system/dict?bizId={id}",
                labels("dictType", "字典类型", "dictName", "字典名称", "changeType", "变更类型", "reason", "变更说明"));
    }

    private void reg(BusinessTypeRegistry registry, String code, List<String> aliases, String module,
                     String table, String displayName, String streamKey, String routeTemplate,
                     Map<String, String> fieldLabels) {
        registry.register(BusinessTypeDef.builder()
                .code(code)
                .aliases(aliases)
                .module(module)
                .businessTable(table)
                .displayName(displayName)
                .callbackStreamKey(streamKey)
                .detailRouteTemplate(routeTemplate)
                .summaryFieldLabels(fieldLabels)
                .finishedStatuses(finished())
                .build());
    }

    private static List<String> finished(String... extra) {
        return Stream.concat(
                Stream.of("APPROVED", "REJECTED", "COMPLETED", "CANCELLED", "WITHDRAWN", "TERMINATED"),
                Arrays.stream(extra)
        ).distinct().toList();
    }

    private static Map<String, String> labels(String... kv) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            map.put(kv[i], kv[i + 1]);
        }
        return map;
    }
}
