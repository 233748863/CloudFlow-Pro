package com.cloudflow.hr.service;

import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.printing.PrintData;
import com.cloudflow.hr.domain.dto.HrBankCardPayload;
import com.cloudflow.hr.domain.dto.HrFamilyMemberPayload;
import com.cloudflow.hr.domain.dto.ess.HrEssCommonQueryDTO;
import com.cloudflow.hr.domain.entity.HrPayrollPeriod;
import com.cloudflow.hr.domain.entity.HrSalarySlip;
import com.cloudflow.hr.domain.vo.ess.HrBankCardVO;
import com.cloudflow.hr.domain.vo.ess.HrBenefitPaymentVO;
import com.cloudflow.hr.domain.vo.ess.HrCertificateRequestVO;
import com.cloudflow.hr.domain.vo.ess.HrContractSignatureVO;
import com.cloudflow.hr.domain.vo.ess.HrEmployeeContractVO;
import com.cloudflow.hr.domain.vo.ess.HrEssOverviewVO;
import com.cloudflow.hr.domain.vo.ess.HrEssPortalSummaryVO;
import com.cloudflow.hr.domain.vo.ess.HrFamilyMemberVO;
import com.cloudflow.hr.domain.vo.ess.HrSalarySlipVO;

import java.util.List;

/**
 * ESS（员工自助）领域服务接口：工资条、福利明细、银行卡、家庭成员、证明、合同与自助门户聚合。
 */
public interface IHrEssService {

    int generateSalarySlips(String periodMonth, Long employeeId);

    Long generateSalarySlipForBatch(Long employeeId, HrPayrollPeriod period, Long batchId, boolean deductUnverified);

    HrSalarySlip previewSalarySlip(Long employeeId, HrPayrollPeriod period, boolean deductUnverified);

    void sealSalarySlip(HrSalarySlip slip);

    void verifySalarySlip(HrSalarySlip slip);

    void confirmSalarySlip(Long slipId);

    PageResult<HrSalarySlip> pageMySalarySlips(PageQuery pageQuery, String periodMonth, String status);

    PageResult<HrSalarySlipVO> pageMySalarySlipVOs(HrEssCommonQueryDTO query);

    HrSalarySlip getMySalarySlip(Long slipId);

    HrSalarySlipVO getMySalarySlipVO(Long slipId);

    PrintData getMySalarySlipPrintData(Long slipId);

    List<HrSalarySlip> listMySlips(int limit);

    int generateBenefitPayments(String periodMonth, Long employeeId);

    List<HrBenefitPaymentVO> listBenefitPayments(HrEssCommonQueryDTO query);

    List<HrBankCardVO> listMyBankCards();

    Long createBankCard(HrBankCardPayload payload);

    void updateBankCard(Long id, HrBankCardPayload payload);

    void deleteBankCard(Long id);

    List<HrFamilyMemberVO> listMyFamilyMembers();

    Long createFamilyMember(HrFamilyMemberPayload payload);

    void updateFamilyMember(Long id, HrFamilyMemberPayload payload);

    void deleteFamilyMember(Long id);

    PageResult<HrCertificateRequestVO> pageMyCertificates(HrEssCommonQueryDTO query);

    HrCertificateRequestVO getMyCertificate(Long id);

    List<HrEmployeeContractVO> listMyContracts();

    List<HrContractSignatureVO> listMyContractSignatures();

    HrEssPortalSummaryVO portalSummary();

    HrEssOverviewVO overview();
}
