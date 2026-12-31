export interface PageResult<T> {
  items: T[];
  total: number;
  pageNum: number;
  pageSize: number;
}

export interface PageQuery {
  pageNum?: number;
  pageSize?: number;
  keyword?: string;
  status?: string;
}

export interface DeptTreeNode {
  deptId: number;
  parentId?: number;
  deptName: string;
  orderNum?: number;
  leader?: string;
  status?: string;
  children?: DeptTreeNode[];
}

export interface PostOption {
  postId: number;
  postCode?: string;
  postName: string;
  status?: string;
}

export interface PositionOption {
  id: number;
  positionCode?: string;
  positionName: string;
  deptId?: number;
  deptName?: string;
  postId?: number;
  postName?: string;
  familyId?: number;
  levelId?: number;
  status?: number;
}

export interface EmployeeBrief {
  id: number;
  employeeNo?: string;
  name: string;
  deptId?: number;
  deptName?: string;
  postId?: number;
  postName?: string;
  positionId?: number;
  positionName?: string;
  employeeStatus?: string;
  userId?: number;
}

export interface HrEmployeeVO extends EmployeeBrief {
  gender?: string;
  birthDate?: string;
  phone?: string;
  email?: string;
  employeeType?: string;
  hireDate?: string;
  regularDate?: string;
  resignDate?: string;
  createBy?: string;
  createTime?: string;
  updateBy?: string;
  updateTime?: string;
  canViewPlaintext?: boolean;
}

export interface HrDashboardOverviewVO {
  activeHeadcount: number;
  probationCount: number;
  pendingOnboardingCount: number;
  pendingOffboardingCount: number;
  openRequisitionCount: number;
  openHeadcountGap: number;
  todayAttendanceAbnormalCount: number;
  pendingApprovalCount: number;
  expiringContractCount: number;
  expiringProbationCount: number;
  latestPayrollTotal: number;
  departmentBreakdown: Array<{ deptId: number; deptName: string; count: number }>;
  monthlyHeadcountFlow: Array<{ month: string; hired: number; resigned: number }>;
  expiryAlerts: Array<{
    alertType: string;
    employeeId: number;
    employeeName: string;
    employeeNo?: string;
    deptId?: number;
    deptName?: string;
    dueDate: string;
    daysRemaining: number;
  }>;
  pendingBuckets: Array<{
    category: string;
    label: string;
    count: number;
    routePath: string;
  }>;
}

export interface HrEmployeeContractVO {
  id: number;
  employeeId: number;
  contractNo?: string;
  contractType?: string;
  startDate?: string;
  endDate?: string;
  probationEndDate?: string;
  status?: string;
  remark?: string;
}

export interface HrEmployeeDocumentVO {
  id: number;
  employeeId: number;
  documentType?: string;
  documentNo?: string;
  issueDate?: string;
  expiryDate?: string;
  attachmentUrls?: string[];
}

export interface HrEmergencyContactVO {
  id: number;
  employeeId: number;
  contactName: string;
  relationship?: string;
  phone?: string;
  address?: string;
  priority?: number;
}

export interface HrBankCardVO {
  id: number;
  employeeId?: number;
  bankName: string;
  bankBranch?: string;
  branchName?: string;
  accountHolder?: string;
  accountName?: string;
  accountNo?: string;
  cardNo?: string;
  isPrimary?: boolean;
  isDefault?: number;
  status?: number | string;
}

export interface HrFamilyMemberVO {
  id: number;
  employeeId?: number;
  memberName: string;
  relationship: string;
  idCardNo?: string;
  phone?: string;
  birthDate?: string;
  occupation?: string;
  workplace?: string;
  isDependent?: boolean;
  isEmergencyContact?: number;
}

export interface HrEmployeeProfileSensitiveVO {
  employeeId: number;
  phone?: string;
  email?: string;
  documents?: Array<{ id: number; documentNo?: string }>;
  bankCards?: Array<{ id: number; accountNo?: string }>;
  emergencyContacts?: Array<{ id: number; phone?: string; address?: string }>;
  familyMembers?: Array<{ id: number; phone?: string; idCardNo?: string }>;
}

export interface HrEmployeeProfileDrawerVO {
  employee: HrEmployeeVO;
  canViewPlaintext?: boolean;
  familyName?: string;
  levelName?: string;
  compGradeName?: string;
  currentTotalSalary?: number;
  compEffectiveDate?: string;
  contracts: HrEmployeeContractVO[];
  documents: HrEmployeeDocumentVO[];
  emergencyContacts: HrEmergencyContactVO[];
  bankCards: HrBankCardVO[];
  familyMembers: HrFamilyMemberVO[];
  skills: Array<{
    employeeSkillId?: number;
    skillId: number;
    skillName: string;
    currentLevel?: number;
    assessmentStatus?: string;
    expireDate?: string;
  }>;
}

export interface HrPositionFamilyVO {
  id: number;
  familyCode: string;
  familyName: string;
  description?: string;
  status?: number;
}

export interface HrJobLevelVO {
  id: number;
  levelCode: string;
  levelName: string;
  familyId?: number;
  rankOrder?: number;
  status?: number;
}

export interface HrHeadcountVO {
  id: number;
  deptId?: number;
  deptName?: string;
  positionId?: number;
  positionName?: string;
  year?: number;
  budgetCount: number;
  actualCount: number;
  status?: string;
}

export interface HrSkillDefinitionVO {
  skillId: number;
  skillCode: string;
  skillName: string;
  category?: string;
  description?: string;
  maxLevel?: number;
  status?: string;
  version?: number;
}

export interface HrLifecycleApplicationVO {
  id: number;
  applicationNo?: string;
  type: string;
  employeeId?: number;
  candidateId?: number;
  name?: string;
  deptId?: number;
  deptName?: string;
  postId?: number;
  positionId?: number;
  effectiveDate?: string;
  status: string;
  processInstanceId?: string;
  remark?: string;
  createTime?: string;
}

export interface HrLifecycleTaskVO {
  id: number;
  applicationId: number;
  taskType?: string;
  taskName: string;
  assigneeName?: string;
  status: string;
  dueDate?: string;
  completedTime?: string;
  remark?: string;
}

export interface HrSettlementVO {
  settlementId: number;
  settlementNo?: string;
  applicationId?: number;
  employeeId?: number;
  employeeName?: string;
  deptName?: string;
  resignDate?: string;
  severanceType?: string;
  severanceAmount?: number;
  payableAmount?: number;
  deductionAmount?: number;
  netPayableAmount?: number;
  status: string;
  processInstanceId?: string;
  version?: number;
  createTime?: string;
  items?: Array<{
    itemId?: number;
    itemType?: string;
    itemName?: string;
    amount?: number;
    status?: string;
    remark?: string;
  }>;
}

export interface HrExitInterviewVO {
  interviewId: number;
  applicationId?: number;
  employeeId?: number;
  employeeName?: string;
  interviewerName?: string;
  interviewDate?: string;
  primaryReason?: string;
  satisfactionScore?: number;
  wouldRecommend?: boolean;
  summary?: string;
  status?: string;
  version?: number;
}

export interface HrSettlementWorkspaceVO {
  settlement: HrSettlementVO;
  lifecycleApplication?: HrLifecycleApplicationVO | null;
  handoverTasks: HrLifecycleTaskVO[];
  exitInterview?: HrExitInterviewVO | null;
}

export interface HrSeveranceRuleVO {
  ruleId: number;
  ruleCode?: string;
  ruleName: string;
  severanceType?: string;
  formulaType?: string;
  multiplier?: number;
  capMultiplier?: number;
  status?: string;
  version?: number;
}

export interface HrRecruitmentRequisitionVO {
  id: number;
  requisitionNo?: string;
  title: string;
  deptId?: number;
  deptName?: string;
  positionId?: number;
  positionName?: string;
  headcount: number;
  hiredCount?: number;
  priority?: string;
  expectedOnboardDate?: string;
  status: string;
  processInstanceId?: string;
  createTime?: string;
}

export interface HrCandidateVO {
  id: number;
  requisitionId?: number;
  name: string;
  phone?: string;
  email?: string;
  source?: string;
  currentStage?: string;
  status: string;
  resumeSummary?: string;
  createTime?: string;
}

export interface HrInterviewVO {
  id: number;
  candidateId: number;
  candidateName?: string;
  round?: number;
  interviewType?: string;
  scheduledTime?: string;
  interviewerName?: string;
  score?: number;
  result?: string;
  status: string;
  feedback?: string;
}

export interface HrOfferVO {
  id: number;
  offerNo?: string;
  candidateId: number;
  candidateName?: string;
  requisitionId?: number;
  deptId?: number;
  positionId?: number;
  baseSalary?: number;
  expectedJoinDate?: string;
  status: string;
  processInstanceId?: string;
}

export interface HrRecruitmentChannelVO {
  id: number;
  channelCode: string;
  channelName: string;
  channelType?: string;
  costBudget?: number;
  status?: number;
}

export interface HrReferralVO {
  referralId: number;
  referralNo?: string;
  candidateName: string;
  candidatePhone?: string;
  referrerName?: string;
  positionName?: string;
  status: string;
  bonusAmount?: number;
  bonusStatus?: string;
  createTime?: string;
}

export interface HrAttendanceRecordVO {
  id: number;
  employeeId: number;
  employeeName?: string;
  attendanceDate: string;
  checkInTime?: string;
  checkOutTime?: string;
  workMinutes?: number;
  lateMinutes?: number;
  earlyExitMinutes?: number;
  status: string;
  remark?: string;
}

export interface HrAttendanceMonthlyVO {
  id: number;
  employeeId: number;
  employeeName?: string;
  year: number;
  month: number;
  workDays?: number;
  actualDays?: number;
  lateTimes?: number;
  earlyTimes?: number;
  absentDays?: number;
  leaveDays?: number;
  overtimeHours?: number;
  attendanceRate?: number;
  status: string;
}

export interface HrShiftVO {
  id: number;
  shiftCode: string;
  shiftName: string;
  startTime: string;
  endTime: string;
  breakMinutes?: number;
  workMinutes?: number;
  lateGraceMinutes?: number;
  earlyExitGraceMinutes?: number;
  status?: number;
  version?: number;
}

export interface HrAttendanceRuleVO {
  id: number;
  ruleCode?: string;
  ruleName: string;
  ruleType?: string;
  shiftId?: number;
  status?: number;
  checkMethods?: string[];
}

export interface HrScheduleAssignmentVO {
  id: number;
  targetType: string;
  targetId: number;
  targetName?: string;
  ruleId?: number;
  shiftId?: number;
  scheduleDate?: string;
  effectiveStart?: string;
  effectiveEnd?: string;
  status?: string;
}

export interface HrLeaveTypeVO {
  id: number;
  typeCode: string;
  typeName: string;
  isPaid?: number;
  maxDaysPerYear?: number;
  requireAttachment?: number;
  status?: number;
}

export interface HrLeaveQuotaVO {
  id: number;
  employeeId: number;
  employeeName?: string;
  leaveTypeId: number;
  leaveTypeName?: string;
  year: number;
  totalDays: number;
  usedDays: number;
  remainingDays: number;
}

export interface HrTimeRequestVO {
  id: number;
  requestNo?: string;
  employeeId: number;
  employeeName?: string;
  requestType: string;
  leaveTypeId?: number;
  startTime: string;
  endTime: string;
  durationDays?: number;
  reason?: string;
  status: string;
  processInstanceId?: string;
}

export interface HrOvertimeVO {
  requestId: number;
  requestNo?: string;
  employeeId: number;
  employeeName?: string;
  overtimeDate: string;
  startTime?: string;
  endTime?: string;
  appliedHours?: number;
  approvedHours?: number;
  settlementMode?: string;
  status: string;
  processInstanceId?: string;
  version?: number;
}

export interface HrShiftRequestVO {
  requestId: number;
  requestNo?: string;
  employeeId?: number;
  employeeName?: string;
  requestType?: string;
  fromDate?: string;
  toDate?: string;
  status: string;
  processInstanceId?: string;
  version?: number;
}

export interface HrAttendanceAppealVO {
  id: number;
  appealNo?: string;
  employeeId: number;
  employeeName?: string;
  attendanceDate: string;
  exceptionType: string;
  reason: string;
  status: string;
  processInstanceId?: string;
  createTime?: string;
}

export interface HrPayrollBatchVO {
  id: number;
  batchNo: string;
  batchName?: string;
  periodMonth: string;
  employeeCount?: number;
  totalGross?: number;
  totalTax?: number;
  totalNet?: number;
  status: string;
  sealHash?: string;
  createTime?: string;
}

export interface HrPayrollBatchDetailVO extends HrPayrollBatchVO {
  slips?: HrSalarySlipVO[];
  employees?: Array<{
    employeeId: number;
    employeeName?: string;
    deptName?: string;
    grossSalary?: number;
    socialPersonal?: number;
    personalTax?: number;
    netSalary?: number;
    status?: string;
  }>;
}

export interface HrSalarySlipVO {
  id: number;
  slipNo?: string;
  batchId?: number;
  employeeId?: number;
  employeeName?: string;
  periodMonth: string;
  grossSalary?: number | string;
  grossTotal?: number | string;
  deductionTotal?: number | string;
  socialPersonal?: number | string;
  housingPersonal?: number | string;
  taxAmount?: number | string;
  personalTax?: number | string;
  netSalary?: number | string;
  netTotal?: number | string;
  status?: string;
  confirmedFlag?: number;
  employeeConfirmed?: boolean;
  confirmedTime?: string;
}

export interface HrCompensationSimulateVO {
  employeeId?: number;
  structureId?: number;
  gradeId?: number;
  city?: string;
  gross: number;
  taxableGross: number;
  socialBase: number;
  socialPersonalRate: number;
  socialPersonal: number;
  specialDeductions: number;
  threshold: number;
  taxableIncome: number;
  personalTax: number;
  netSalary: number;
  breakdown: Array<{
    componentCode?: string;
    componentName?: string;
    category?: string;
    amount: number;
    taxable?: boolean;
  }>;
}

export interface HrAdvanceVO {
  advanceId: number;
  advanceNo?: string;
  employeeId?: number;
  employeeName?: string;
  advanceType?: string;
  amount: number;
  repaidAmount?: number;
  remainingAmount?: number;
  reason?: string;
  status: string;
  version?: number;
  createTime?: string;
}

export interface HrBenefitRequestVO {
  id: number;
  requestNo?: string;
  employeeId?: number;
  employeeName?: string;
  benefitType?: string;
  amount?: number;
  reason?: string;
  status: string;
  createTime?: string;
}

export interface HrMallItemVO {
  id: number;
  itemCode?: string;
  itemName: string;
  category?: string;
  pointsRequired: number;
  stock: number;
  status: string;
  description?: string;
}

export interface HrMallOrderVO {
  id: number;
  orderNo?: string;
  employeeId?: number;
  employeeName?: string;
  itemName?: string;
  quantity: number;
  totalPoints: number;
  status: string;
  createTime?: string;
}

export interface HrAppraisalCycleVO {
  cycleId: number;
  cycleCode?: string;
  cycleName: string;
  cycleType?: string;
  startDate?: string;
  endDate?: string;
  participantCount?: number;
  status: string;
  version?: number;
}

export interface HrTrainingPlanVO {
  id: number;
  planNo?: string;
  planCode?: string;
  planName: string;
  planType?: string;
  year?: number;
  quarter?: number;
  budget?: number;
  budgetAmount?: number;
  status: string;
  createTime?: string;
}

export interface HrTrainingCourseVO {
  id: number;
  courseCode?: string;
  courseName: string;
  mode?: string;
  deliveryMode?: string;
  durationHours?: number;
  creditHours?: number;
  status?: string;
}

export interface HrTrainingSessionVO {
  id: number;
  sessionNo?: string;
  sessionCode?: string;
  sessionName?: string;
  courseId?: number;
  courseName?: string;
  location?: string;
  startTime?: string;
  endTime?: string;
  capacity?: number;
  enrolledCount?: number;
  status: string;
}

export interface HrTrainingRecoveryVO {
  recoveryId: number;
  recoveryNo?: string;
  sessionNo?: string;
  employeeName?: string;
  courseName?: string;
  assessedAmount?: number | string;
  collectedAmount?: number | string;
  trainingCost?: number;
  serviceMonths?: number;
  recoverableAmount?: number;
  assessmentReason?: string;
  status: string;
  version?: number;
}

export interface HrTalentReviewVO {
  id: number;
  reviewNo?: string;
  reviewCode?: string;
  reviewName: string;
  reviewYear?: number;
  cycleType?: string;
  scopeType?: string;
  deadline?: string;
  cycleId?: number;
  status: string;
  participantCount?: number;
  createTime?: string;
}

export interface HrTalentNineGridParticipantVO {
  id?: number;
  employeeId: number;
  employeeName?: string;
  employeeNo?: string;
  deptName?: string;
  positionName?: string;
  performanceScore?: number;
  performanceBand?: string;
  potentialScore?: number;
  potentialBand?: string;
  gridCell?: number;
  calibrationNotes?: string;
}

export interface HrTalentNineGridCellVO {
  cellCode: string;
  performanceLevel?: string;
  potentialLevel?: string;
  label: string;
  employees: HrTalentNineGridParticipantVO[];
}

export interface HrTalentNineGridVO {
  reviewId?: number;
  cells: HrTalentNineGridCellVO[] | Record<string, HrTalentNineGridParticipantVO[]>;
}

export interface HrTalentSuccessionPlanVO {
  id: number;
  planNo?: string;
  planName?: string;
  positionId?: number;
  positionName?: string;
  incumbentEmployeeId?: number;
  incumbentName?: string;
  keyRoleFlag?: number;
  riskLevel?: string;
  status: string;
  successorCount?: number;
}

export interface HrTalentPoolVO {
  id: number;
  poolNo?: string;
  poolCode?: string;
  poolName: string;
  poolType?: string;
  memberCount?: number;
  status?: string;
}

export interface HrGrievanceVO {
  grievanceId: number;
  grievanceNo?: string;
  grievanceType?: string;
  subject: string;
  priority?: string;
  anonymousFlag?: number;
  status: string;
  handlerName?: string;
  createTime?: string;
}

export interface HrLaborDisputeVO {
  id: number;
  disputeNo?: string;
  applicantEmployeeId?: number;
  applicantExternalName?: string;
  disputeType?: string;
  claimAmount?: number;
  claimDescription?: string;
  status: string;
  openedAt?: string;
  closedAt?: string;
  remark?: string;
}

export interface HrLaborDisputeDetailVO {
  dispute: HrLaborDisputeVO;
  mediations: Array<{
    id: number;
    mediationDate?: string;
    mediatorName?: string;
    result?: string;
    settlementAmount?: number;
    summary?: string;
  }>;
  arbitrations: Array<{
    id: number;
    caseNo?: string;
    hearingDate?: string;
    tribunal?: string;
    awardAmount?: number;
    result?: string;
    summary?: string;
  }>;
  evidences: Array<{
    id: number;
    fileId?: number;
    fileName?: string;
    evidenceType?: string;
    description?: string;
    createTime?: string;
  }>;
}

export interface HrWorkInjuryVO {
  id: number;
  injuryNo?: string;
  employeeId?: number;
  employeeName?: string;
  injuryDate?: string;
  injuryLocation?: string;
  injuryType?: string;
  severity?: string;
  determinationStatus?: string;
  status: string;
  description?: string;
}

export interface HrWorkInjuryDetailVO {
  injury: HrWorkInjuryVO;
  investigations: Array<{
    id: number;
    investigatorName?: string;
    investigationDate?: string;
    causeAnalysis?: string;
    conclusion?: string;
  }>;
  treatments: Array<{
    id: number;
    hospitalName?: string;
    treatmentDate?: string;
    diagnosis?: string;
    medicalCost?: number;
  }>;
  compensations: Array<{
    id: number;
    compensationType?: string;
    amount?: number;
    paidFlag?: number;
    paidDate?: string;
    remark?: string;
  }>;
  rehabilitations: Array<{
    id: number;
    planName?: string;
    startDate?: string;
    endDate?: string;
    status?: string;
    progressNote?: string;
  }>;
}

export interface HrCertificateRequestVO {
  id: number;
  requestNo?: string;
  certificateType: string;
  purpose?: string;
  status: string;
  createTime?: string;
}

export interface HrEssOverviewVO {
  employee: {
    employeeId: number;
    employeeNo?: string;
    name: string;
    deptName?: string;
    postName?: string;
    positionName?: string;
    hireDate?: string;
    employeeStatus?: string;
  };
  leaveBalances: Array<{
    leaveTypeId: number;
    leaveTypeName: string;
    totalDays: number;
    usedDays: number;
    remainingDays: number;
  }>;
  latestSlip?: HrSalarySlipVO | null;
  recentSlips: HrSalarySlipVO[];
  pendingContracts: Array<{
    signatureId?: number;
    contractId: number;
    contractNo?: string;
    signStatus?: string;
    expireDate?: string;
  }>;
  recentCertificates: HrCertificateRequestVO[];
  unreadMessages: Array<{
    id: number;
    title: string;
    createTime?: string;
  }>;
  unreadCount: number;
  pointBalance: number;
  activeGrievanceCount: number;
  bankCardCount: number;
  familyMemberCount: number;
}
