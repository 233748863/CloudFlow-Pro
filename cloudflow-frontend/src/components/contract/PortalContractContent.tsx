import type { ReactNode } from 'react';
import type { PortalContract, PortalContractTerm, PortalContractMilestone, PortalContractPayment } from '@/services/portalContractTypes';
import { portalContractMoney, portalTermStatus, portalMilestoneStatus, portalPaymentStatus } from '@/utils/portalContractDisplay';

const termCategories: Record<string, string> = { DELIVERY: '交付', PAYMENT: '付款', SERVICE: '服务', QUALITY: '质量', CONFIDENTIALITY: '保密', IP: '知识产权', OTHER: '其他' };
const parties: Record<string, string> = { OUR: '门户所属企业', COUNTERPARTY: '合同相对方', BOTH: '双方' };
const milestoneTypes: Record<string, string> = { DELIVERY: '交付', PAYMENT: '付款', ACCEPTANCE: '验收', OTHER: '其他' };

function Field({ label, children }: { label: string; children: ReactNode }) {
  return <div className="min-w-0"><dt className="text-xs text-muted-foreground">{label}</dt><dd className="mt-1 text-sm text-foreground">{children || '未填写'}</dd></div>;
}

export function ContractTermContent({ term }: { term: PortalContractTerm }) {
  return (
    <div className="space-y-3 text-sm leading-relaxed">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="font-medium text-foreground">条款 {term.termNo} · {termCategories[term.termCategory] || '其他'}</p>
        <span className="text-xs text-muted-foreground">{portalTermStatus(term.status)}</span>
      </div>
      <p className="whitespace-pre-wrap text-foreground">{term.termContent}</p>
      <div>
        <p className="text-xs text-muted-foreground">履约要求</p>
        <p className="mt-1 whitespace-pre-wrap text-foreground">{term.requirement || '未填写'}</p>
      </div>
      <dl className="grid grid-cols-1 gap-3 sm:grid-cols-3">
        <Field label="责任方">{parties[term.responsibleParty] || '待核对'}</Field>
        <Field label="履约期限">{term.deadlineDate}</Field>
        <Field label="履约日期">{term.fulfilledDate}</Field>
      </dl>
    </div>
  );
}

export function ContractMilestoneContent({ milestone }: { milestone: PortalContractMilestone }) {
  return (
    <div className="space-y-3 text-sm leading-relaxed">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="font-medium text-foreground">节点 {milestone.milestoneNo} · {milestone.milestoneName}</p>
        <span className="text-xs text-muted-foreground">{portalMilestoneStatus(milestone.status)}</span>
      </div>
      <dl className="grid grid-cols-1 gap-3 sm:grid-cols-4">
        <Field label="节点类型">{milestoneTypes[milestone.milestoneType] || '其他'}</Field>
        <Field label="金额">{portalContractMoney(milestone.amount, milestone.currency)}</Field>
        <Field label="计划日期">{milestone.plannedDate}</Field>
        <Field label="实际日期">{milestone.actualDate}</Field>
      </dl>
    </div>
  );
}

export function ContractPaymentContent({ payment }: { payment: PortalContractPayment }) {
  return (
    <div className="space-y-3 text-sm leading-relaxed">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="font-medium text-foreground">计划 {payment.paymentNo} · {payment.paymentName}</p>
        <span className="text-xs text-muted-foreground">{portalPaymentStatus(payment.status)}</span>
      </div>
      <dl className="grid grid-cols-1 gap-3 sm:grid-cols-4">
        <Field label="计划金额">{portalContractMoney(payment.amount, payment.currency)}</Field>
        <Field label="实际金额">{portalContractMoney(payment.actualAmount, payment.currency)}</Field>
        <Field label="计划日期">{payment.planDate}</Field>
        <Field label="实际日期">{payment.actualDate}</Field>
      </dl>
    </div>
  );
}

export default function PortalContractContent({ contract }: { contract: PortalContract }) {
  return (
    <div className="space-y-6">
      <section aria-label="公开履约条款">
        <h3 className="font-semibold text-foreground">履约条款</h3>
        <div className="mt-3 space-y-3">
          {contract.terms.map((term) => (
            <article className="rounded-[8px] border border-border bg-card p-3.5" key={term.termId}>
              <ContractTermContent term={term} />
            </article>
          ))}
        </div>
        {!contract.terms.length && <p className="mt-3 text-sm text-muted-foreground">暂无已公开的履约条款。</p>}
      </section>
      <section aria-label="公开关键节点">
        <h3 className="font-semibold text-foreground">关键节点</h3>
        <div className="mt-3 space-y-3">
          {contract.milestones.map((milestone) => (
            <article className="rounded-[8px] border border-border bg-card p-3.5" key={milestone.id}>
              <ContractMilestoneContent milestone={milestone} />
            </article>
          ))}
        </div>
        {!contract.milestones.length && <p className="mt-3 text-sm text-muted-foreground">暂无已公开的关键节点。</p>}
      </section>
      <section aria-label="公开付款计划">
        <h3 className="font-semibold text-foreground">付款计划</h3>
        <div className="mt-3 space-y-3">
          {contract.paymentSchedules.map((payment) => (
            <article className="rounded-[8px] border border-border bg-card p-3.5" key={payment.id}>
              <ContractPaymentContent payment={payment} />
            </article>
          ))}
        </div>
        {!contract.paymentSchedules.length && <p className="mt-3 text-sm text-muted-foreground">暂无已公开的付款计划。</p>}
      </section>
    </div>
  );
}
