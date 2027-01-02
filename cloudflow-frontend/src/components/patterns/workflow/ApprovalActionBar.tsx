import * as React from 'react';
import { useMutation } from '@tanstack/react-query';
import {
  IconAlertOctagon,
  IconArrowBackUp,
  IconBellRinging,
  IconCheck,
  IconChecklist,
  IconLoader2,
  IconPlayerPause,
  IconPlayerPlay,
  IconShieldLock,
  IconSignature,
  IconUserMinus,
  IconUserPlus,
  IconUserShare,
  IconUsersGroup,
  IconX,
} from '@tabler/icons-react';
import { Button } from '@/components/ui/button';
import { Textarea } from '@/components/ui/textarea';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { RadioGroup } from '@/components/ui/radio-group';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { InputOTP, InputOTPGroup, InputOTPSlot } from '@/components/ui/input-otp';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { toast } from '@/components/ui/toast';
import { isMobileDevice } from '@/utils/device';
import { useBreakpoint } from '@/hooks/useBreakpoint';
import { MobileActionSheet, type MobileActionSheetItem } from '@/components/mobile';
import {
  addSignApprovalTask,
  approveApprovalTask,
  completeHandlingTask,
  consultApprovalTask,
  pauseInstance,
  rejectApprovalTask,
  removeSignApprovalTask,
  resumeInstance,
  terminateInstance,
  transferApprovalTask,
  urgeApprovalTask,
  withdrawInstance,
} from '@/services/workflow';
import type { ApprovalWorkspaceVO, RejectStrategy, TaskActionReq } from '@/services/workflow/types';
import { REJECT_STRATEGY_LABELS } from './workflowFormatters';
import { SignaturePadModal } from './SignaturePadModal';

export interface ApprovalActionBarProps {
  workspace: ApprovalWorkspaceVO;
  formData: Record<string, unknown>;
  onValidateForm?: () => boolean;
  onSuccess: () => void;
}

type ModalKind = 'REJECT' | 'TRANSFER' | 'CONSULT' | 'ADD_SIGN' | 'REMOVE_SIGN' | 'VERIFY' | null;
type ConfirmKind = 'WITHDRAW' | 'PAUSE' | 'RESUME' | 'TERMINATE' | null;

export function ApprovalActionBar({
  workspace,
  formData,
  onValidateForm,
  onSuccess,
}: ApprovalActionBarProps) {
  const allowed = new Set(workspace.allowedActions ?? []);
  const task = workspace.currentTask;
  const instance = workspace.instance;
  const verification = workspace.verification;

  const [comment, setComment] = React.useState('');
  const [modal, setModal] = React.useState<ModalKind>(null);
  const [confirmKind, setConfirmKind] = React.useState<ConfirmKind>(null);

  // 驳回状态
  const defaultStrategy: RejectStrategy = (workspace.allowedRejectStrategies?.[0] ?? 'TO_INITIATOR') as RejectStrategy;
  const [rejectStrategy, setRejectStrategy] = React.useState<RejectStrategy>(defaultStrategy);
  const [targetNodeKey, setTargetNodeKey] = React.useState<string>('');
  const [rejectComment, setRejectComment] = React.useState('');

  // 转办/征询/加签/减签
  const [targetUserId, setTargetUserId] = React.useState<number | undefined>(undefined);
  const [targetUserIds, setTargetUserIds] = React.useState<number[]>([]);
  const [addSignType, setAddSignType] = React.useState<'BEFORE' | 'AFTER' | 'PARALLEL'>('BEFORE');
  const [actionNote, setActionNote] = React.useState('');

  // 高敏手写签名 + 二次核验
  const [sigModalOpen, setSigModalOpen] = React.useState(false);
  const [signatureFileId, setSignatureFileId] = React.useState<string | undefined>(undefined);
  const [verifyCode, setVerifyCode] = React.useState('');
  const [pendingSubmitMode, setPendingSubmitMode] = React.useState<'APPROVE' | 'HANDLE'>('APPROVE');
  const isMobile = useBreakpoint() === 'mobile';
  const [moreSheetOpen, setMoreSheetOpen] = React.useState(false);

  const needSignature = Boolean(verification?.requireSignature);
  const secondaryAuth = verification?.secondaryAuth ?? 'NONE';
  const needSecondaryAuth = secondaryAuth !== 'NONE';

  const execAction = useMutation({
    mutationFn: async (fn: () => Promise<unknown>) => fn(),
    onSuccess: () => {
      setComment('');
      setModal(null);
      setConfirmKind(null);
      setVerifyCode('');
      setRejectComment('');
      setActionNote('');
      setTargetUserId(undefined);
      setTargetUserIds([]);
      onSuccess();
    },
  });

  const submitPrimary = (mode: 'APPROVE' | 'HANDLE', sigId?: string, code?: string) => {
    if (!task) return;
    const payload: TaskActionReq = {
      comment: comment.trim() || (mode === 'HANDLE' ? '已完成办理' : '同意'),
      formData,
      signatureFileId: sigId ?? signatureFileId,
      verifyMode: needSecondaryAuth ? secondaryAuth : undefined,
      verifyCode: code ?? (verifyCode.trim() || undefined),
      sourceChannel: isMobileDevice() ? 'MOBILE' : 'WEB',
    };
    execAction.mutate(async () => {
      if (mode === 'HANDLE') {
        await completeHandlingTask(task.taskId, payload);
        toast.success('办理任务已提交完成');
      } else {
        await approveApprovalTask(task.taskId, payload);
        toast.success('已同意该审批任务');
      }
    });
  };

  const handlePrimaryClick = (mode: 'APPROVE' | 'HANDLE') => {
    if (!task) return;
    if (onValidateForm && !onValidateForm()) return;
    if (task.commentRequiredOnApprove && !comment.trim()) {
      toast.warning('当前节点要求必填审批/办理意见');
      return;
    }
    setPendingSubmitMode(mode);
    if (needSignature && !signatureFileId) {
      setSigModalOpen(true);
      return;
    }
    if (needSecondaryAuth) {
      setVerifyCode('');
      setModal('VERIFY');
      return;
    }
    submitPrimary(mode);
  };

  const handleAfterSignature = (sigFileId: string) => {
    setSignatureFileId(sigFileId);
    if (needSecondaryAuth) {
      setVerifyCode('');
      setModal('VERIFY');
      return;
    }
    submitPrimary(pendingSubmitMode, sigFileId);
  };

  const hasAnyAction = allowed.size > 0;
  if (!hasAnyAction) return null;

  const isHandling = task?.taskKind === 'HANDLING' || allowed.has('COMPLETE_HANDLING');

  const mobileSecondaryActions: MobileActionSheetItem[] = [];
  if (task && allowed.has('TRANSFER')) {
    mobileSecondaryActions.push({
      key: 'TRANSFER',
      label: '转办他人处理',
      icon: <IconUserShare className="size-4" />,
      disabled: execAction.isPending,
      onSelect: () => {
        setTargetUserId(undefined);
        setActionNote('');
        setModal('TRANSFER');
      },
    });
  }
  if (task && allowed.has('CONSULT')) {
    mobileSecondaryActions.push({
      key: 'CONSULT',
      label: '委派征询意见',
      icon: <IconUsersGroup className="size-4" />,
      disabled: execAction.isPending,
      onSelect: () => {
        setTargetUserId(undefined);
        setActionNote('');
        setModal('CONSULT');
      },
    });
  }
  if (task && allowed.has('ADD_SIGN')) {
    mobileSecondaryActions.push({
      key: 'ADD_SIGN',
      label: '加签审批人',
      icon: <IconUserPlus className="size-4" />,
      disabled: execAction.isPending,
      onSelect: () => {
        setTargetUserIds([]);
        setAddSignType('BEFORE');
        setActionNote('');
        setModal('ADD_SIGN');
      },
    });
  }
  if (task && allowed.has('REMOVE_SIGN')) {
    mobileSecondaryActions.push({
      key: 'REMOVE_SIGN',
      label: '减签审批人',
      icon: <IconUserMinus className="size-4" />,
      disabled: execAction.isPending,
      onSelect: () => {
        setTargetUserIds([]);
        setActionNote('');
        setModal('REMOVE_SIGN');
      },
    });
  }
  if (task && allowed.has('URGE')) {
    mobileSecondaryActions.push({
      key: 'URGE',
      label: '发送催办提醒',
      icon: <IconBellRinging className="size-4" />,
      disabled: execAction.isPending,
      onSelect: () =>
        execAction.mutate(async () => {
          await urgeApprovalTask(task.taskId, { comment: '请尽快处理审批' });
          toast.success('已向当前审批人发送催办提醒');
        }),
    });
  }
  if (allowed.has('WITHDRAW')) {
    mobileSecondaryActions.push({
      key: 'WITHDRAW',
      label: '撤回申请',
      icon: <IconArrowBackUp className="size-4" />,
      disabled: execAction.isPending,
      onSelect: () => setConfirmKind('WITHDRAW'),
    });
  }
  if (allowed.has('PAUSE')) {
    mobileSecondaryActions.push({
      key: 'PAUSE',
      label: '挂起流程',
      icon: <IconPlayerPause className="size-4" />,
      disabled: execAction.isPending,
      onSelect: () => setConfirmKind('PAUSE'),
    });
  }
  if (allowed.has('RESUME')) {
    mobileSecondaryActions.push({
      key: 'RESUME',
      label: '恢复流程',
      icon: <IconPlayerPlay className="size-4" />,
      disabled: execAction.isPending,
      onSelect: () => setConfirmKind('RESUME'),
    });
  }
  if (allowed.has('TERMINATE')) {
    mobileSecondaryActions.push({
      key: 'TERMINATE',
      label: '强制终止流程',
      icon: <IconAlertOctagon className="size-4" />,
      destructive: true,
      disabled: execAction.isPending,
      onSelect: () => setConfirmKind('TERMINATE'),
    });
  }

  return (
    <>
      <div className="shrink-0 space-y-2.5 border-t border-border bg-card px-4 py-3 pb-[calc(12px+env(safe-area-inset-bottom))] sm:px-6 sm:py-3.5 sm:pb-3.5">
        {task && (allowed.has('APPROVE') || allowed.has('COMPLETE_HANDLING')) ? (
          <div className="flex flex-col gap-2 sm:flex-row sm:items-center">
            <Input
              value={comment}
              onChange={(e) => setComment(e.target.value)}
              placeholder={
                isHandling
                  ? `填写办理说明${task.voucherHint ? `（凭证要求：${task.voucherHint}）` : ''}…`
                  : `填写审批意见${task.commentRequiredOnApprove ? '（必填）' : '（选填）'}…`
              }
              className="flex-1"
            />
            {signatureFileId ? (
              <Badge tone="neutral" className="h-8 shrink-0 gap-1 px-2 text-xs text-emerald-700 dark:text-emerald-400">
                <IconSignature className="size-3.5" />
                已签署
              </Badge>
            ) : null}
          </div>
        ) : null}

        {isMobile ? (
          <div className="flex items-center gap-2">
            {mobileSecondaryActions.length > 0 ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                className="min-h-11 shrink-0 px-3"
                disabled={execAction.isPending}
                onClick={() => setMoreSheetOpen(true)}
              >
                更多({mobileSecondaryActions.length})
              </Button>
            ) : null}

            {task && allowed.has('REJECT') ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                className="min-h-11 flex-1 border-destructive/35 text-destructive hover:bg-destructive/10 hover:text-destructive"
                disabled={execAction.isPending}
                onClick={() => {
                  setRejectStrategy(defaultStrategy);
                  setTargetNodeKey(workspace.rewindTargets?.[0]?.nodeKey ?? '');
                  setRejectComment(comment);
                  setModal('REJECT');
                }}
              >
                <IconX className="mr-1 size-4" />
                {isHandling ? '退回' : '驳回'}
              </Button>
            ) : null}

            {task && isHandling && allowed.has('COMPLETE_HANDLING') ? (
              <Button
                type="button"
                size="sm"
                className="min-h-11 flex-1"
                disabled={execAction.isPending}
                onClick={() => handlePrimaryClick('HANDLE')}
              >
                {execAction.isPending ? (
                  <IconLoader2 className="mr-1.5 size-4 animate-spin" />
                ) : (
                  <IconChecklist className="mr-1.5 size-4" />
                )}
                提交办理
              </Button>
            ) : null}

            {task && !isHandling && allowed.has('APPROVE') ? (
              <Button
                type="button"
                size="sm"
                className="min-h-11 flex-1"
                disabled={execAction.isPending}
                onClick={() => handlePrimaryClick('APPROVE')}
              >
                {execAction.isPending ? (
                  <IconLoader2 className="mr-1.5 size-4 animate-spin" />
                ) : (
                  <IconCheck className="mr-1.5 size-4" />
                )}
                同意审批
              </Button>
            ) : null}
          </div>
        ) : (
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex flex-wrap items-center gap-1.5">
            {task && allowed.has('TRANSFER') ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                disabled={execAction.isPending}
                onClick={() => {
                  setTargetUserId(undefined);
                  setActionNote('');
                  setModal('TRANSFER');
                }}
              >
                <IconUserShare className="mr-1 size-3.5" />
                转办
              </Button>
            ) : null}
            {task && allowed.has('CONSULT') ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                disabled={execAction.isPending}
                onClick={() => {
                  setTargetUserId(undefined);
                  setActionNote('');
                  setModal('CONSULT');
                }}
              >
                <IconUsersGroup className="mr-1 size-3.5" />
                委派征询
              </Button>
            ) : null}
            {task && allowed.has('ADD_SIGN') ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                disabled={execAction.isPending}
                onClick={() => {
                  setTargetUserIds([]);
                  setAddSignType('BEFORE');
                  setActionNote('');
                  setModal('ADD_SIGN');
                }}
              >
                <IconUserPlus className="mr-1 size-3.5" />
                加签
              </Button>
            ) : null}
            {task && allowed.has('REMOVE_SIGN') ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                disabled={execAction.isPending}
                onClick={() => {
                  setTargetUserIds([]);
                  setActionNote('');
                  setModal('REMOVE_SIGN');
                }}
              >
                <IconUserMinus className="mr-1 size-3.5" />
                减签
              </Button>
            ) : null}
            {task && allowed.has('URGE') ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                disabled={execAction.isPending}
                onClick={() =>
                  execAction.mutate(async () => {
                    await urgeApprovalTask(task.taskId, { comment: '请尽快处理审批' });
                    toast.success('已向当前审批人发送催办提醒');
                  })
                }
              >
                <IconBellRinging className="mr-1 size-3.5" />
                催办
              </Button>
            ) : null}
            {allowed.has('WITHDRAW') ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                disabled={execAction.isPending}
                onClick={() => setConfirmKind('WITHDRAW')}
              >
                <IconArrowBackUp className="mr-1 size-3.5" />
                撤回申请
              </Button>
            ) : null}
            {allowed.has('PAUSE') ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                disabled={execAction.isPending}
                onClick={() => setConfirmKind('PAUSE')}
              >
                <IconPlayerPause className="mr-1 size-3.5" />
                挂起
              </Button>
            ) : null}
            {allowed.has('RESUME') ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                disabled={execAction.isPending}
                onClick={() => setConfirmKind('RESUME')}
              >
                <IconPlayerPlay className="mr-1 size-3.5" />
                恢复
              </Button>
            ) : null}
            {allowed.has('TERMINATE') ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                className="border-destructive/35 text-destructive hover:bg-destructive/10 hover:text-destructive"
                disabled={execAction.isPending}
                onClick={() => setConfirmKind('TERMINATE')}
              >
                <IconAlertOctagon className="mr-1 size-3.5" />
                强制终止
              </Button>
            ) : null}
          </div>

          <div className="flex items-center gap-2">
            {task && allowed.has('REJECT') ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                className="border-destructive/35 text-destructive hover:bg-destructive/10 hover:text-destructive"
                disabled={execAction.isPending}
                onClick={() => {
                  setRejectStrategy(defaultStrategy);
                  setTargetNodeKey(workspace.rewindTargets?.[0]?.nodeKey ?? '');
                  setRejectComment(comment);
                  setModal('REJECT');
                }}
              >
                <IconX className="mr-1 size-3.5" />
                {isHandling ? '退回补材料' : '驳回 / 退回'}
              </Button>
            ) : null}

            {task && isHandling && allowed.has('COMPLETE_HANDLING') ? (
              <Button
                type="button"
                size="sm"
                disabled={execAction.isPending}
                onClick={() => handlePrimaryClick('HANDLE')}
              >
                {execAction.isPending ? (
                  <IconLoader2 className="mr-1.5 size-3.5 animate-spin" />
                ) : (
                  <IconChecklist className="mr-1.5 size-3.5" />
                )}
                提交办理完成
              </Button>
            ) : null}

            {task && !isHandling && allowed.has('APPROVE') ? (
              <Button
                type="button"
                size="sm"
                disabled={execAction.isPending}
                onClick={() => handlePrimaryClick('APPROVE')}
              >
                {execAction.isPending ? (
                  <IconLoader2 className="mr-1.5 size-3.5 animate-spin" />
                ) : (
                  <IconCheck className="mr-1.5 size-3.5" />
                )}
                同意审批
              </Button>
            ) : null}
          </div>
        </div>
        )}
      </div>

      <MobileActionSheet
        open={moreSheetOpen}
        onOpenChange={setMoreSheetOpen}
        title="更多审批操作"
        actions={mobileSecondaryActions}
      />

      {/* 手写电子签名板 */}
      <SignaturePadModal
        open={sigModalOpen}
        onOpenChange={setSigModalOpen}
        allowReuseLast={verification?.allowReuseSignature !== false}
        onConfirm={(sig) => handleAfterSignature(sig.fileId)}
      />

      {/* 高敏节点二次安全核验弹窗 */}
      <Dialog open={modal === 'VERIFY'} onOpenChange={(o) => !o && setModal(null)}>
        <DialogContent className="max-w-sm">
          <DialogHeader>
            <DialogTitle className="flex items-center gap-2">
              <IconShieldLock className="size-4 text-primary" />
              高敏节点二次身份核验
            </DialogTitle>
            <DialogDescription>
              {secondaryAuth === 'PASSWORD'
                ? '请输入您的登录密码完成审批签署核验'
                : `请输入 6 位${secondaryAuth === 'SMS_OTP' ? '短信验证码' : 'TOTP 动态口令'}完成核验`}
            </DialogDescription>
          </DialogHeader>

          <div className="py-2">
            {secondaryAuth === 'PASSWORD' ? (
              <Input
                type="password"
                value={verifyCode}
                onChange={(e) => setVerifyCode(e.target.value)}
                placeholder="请输入登录密码…"
                autoFocus
              />
            ) : (
              <div className="flex justify-center">
                <InputOTP maxLength={6} value={verifyCode} onChange={setVerifyCode}>
                  <InputOTPGroup>
                    <InputOTPSlot index={0} />
                    <InputOTPSlot index={1} />
                    <InputOTPSlot index={2} />
                    <InputOTPSlot index={3} />
                    <InputOTPSlot index={4} />
                    <InputOTPSlot index={5} />
                  </InputOTPGroup>
                </InputOTP>
              </div>
            )}
          </div>

          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setModal(null)}>
              取消
            </Button>
            <Button
              type="button"
              size="sm"
              disabled={!verifyCode.trim() || execAction.isPending}
              onClick={() => submitPrimary(pendingSubmitMode, signatureFileId, verifyCode.trim())}
            >
              验证并提交
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 驳回/退回 5 策略弹窗 */}
      <Dialog open={modal === 'REJECT'} onOpenChange={(o) => !o && setModal(null)}>
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>选择驳回 / 退回策略</DialogTitle>
            <DialogDescription>根据业务情况选择退回方式并说明驳回原因</DialogDescription>
          </DialogHeader>

          <div className="space-y-3.5">
            <RadioGroup
              variant="card"
              orientation="vertical"
              value={rejectStrategy}
              onChange={(v) => setRejectStrategy(v as RejectStrategy)}
              options={(workspace.allowedRejectStrategies?.length
                ? workspace.allowedRejectStrategies
                : (['TO_INITIATOR', 'TO_PREVIOUS_NODE', 'TO_SPECIFIED_NODE', 'RETURN_TO_CURRENT', 'TERMINATE'] as RejectStrategy[])
              ).map((s) => ({
                value: s,
                label: REJECT_STRATEGY_LABELS[s]?.label ?? s,
                description: REJECT_STRATEGY_LABELS[s]?.desc,
              }))}
            />

            {rejectStrategy === 'TO_SPECIFIED_NODE' ? (
              <div className="space-y-1.5">
                <label className="text-xs font-medium text-foreground">指定退回历史节点</label>
                <Select value={targetNodeKey} onValueChange={setTargetNodeKey}>
                  <SelectTrigger>
                    <SelectValue placeholder="请选择历史节点" />
                  </SelectTrigger>
                  <SelectContent>
                    {(workspace.rewindTargets ?? []).map((t) => (
                      <SelectItem key={t.nodeKey} value={t.nodeKey}>
                        {t.nodeName} ({t.nodeKey})
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
            ) : null}

            <div className="space-y-1.5">
              <label className="text-xs font-medium text-foreground">
                驳回意见 <span className="text-destructive">*</span>
              </label>
              <Textarea
                rows={3}
                value={rejectComment}
                onChange={(e) => setRejectComment(e.target.value)}
                placeholder="请清晰说明驳回原因或需补充的材料…"
              />
            </div>
          </div>

          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setModal(null)}>
              取消
            </Button>
            <Button
              type="button"
              variant="destructive"
              size="sm"
              disabled={!rejectComment.trim() || execAction.isPending}
              onClick={() => {
                if (!task) return;
                if (rejectStrategy === 'TO_SPECIFIED_NODE' && !targetNodeKey) {
                  toast.warning('请选择目标历史节点');
                  return;
                }
                execAction.mutate(async () => {
                  await rejectApprovalTask(task.taskId, {
                    rejectStrategy,
                    targetNodeKey: rejectStrategy === 'TO_SPECIFIED_NODE' ? targetNodeKey : undefined,
                    comment: rejectComment.trim(),
                    formData,
                  });
                  toast.success('已完成驳回/退回操作');
                });
              }}
            >
              确认驳回
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 转办 / 征询 / 加签 / 减签 选人弹窗（全部 UnifiedOrgPicker，零手填 ID） */}
      <Dialog
        open={modal === 'TRANSFER' || modal === 'CONSULT' || modal === 'ADD_SIGN' || modal === 'REMOVE_SIGN'}
        onOpenChange={(o) => !o && setModal(null)}
      >
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>
              {modal === 'TRANSFER'
                ? '转办给其他同事'
                : modal === 'CONSULT'
                  ? '委派同事征询意见'
                  : modal === 'ADD_SIGN'
                    ? '临时加签审批人'
                    : '减签移除审批人'}
            </DialogTitle>
          </DialogHeader>

          <div className="space-y-3.5">
            {modal === 'ADD_SIGN' ? (
              <div className="space-y-1.5">
                <label className="text-xs font-medium text-foreground">加签方式</label>
                <RadioGroup
                  variant="card"
                  orientation="vertical"
                  value={addSignType}
                  onChange={(v) => setAddSignType(v as 'BEFORE' | 'AFTER' | 'PARALLEL')}
                  options={[
                    { value: 'BEFORE', label: '前加签', description: '加签人先审，通过后回到本人继续审批' },
                    { value: 'AFTER', label: '后加签', description: '本人立即通过，随后由加签人审批' },
                    { value: 'PARALLEL', label: '并行加签', description: '在当前会签组内并行增加审批人' },
                  ]}
                />
              </div>
            ) : null}

            <div className="space-y-1.5">
              <label className="text-xs font-medium text-foreground">
                选择目标人员 <span className="text-destructive">*</span>
              </label>
              {modal === 'TRANSFER' || modal === 'CONSULT' ? (
                <UnifiedOrgPicker
                  mode="user"
                  multiple={false}
                  value={targetUserId}
                  placeholder="搜索同事姓名…"
                  onChange={(v) => setTargetUserId(typeof v === 'number' ? v : undefined)}
                />
              ) : (
                <UnifiedOrgPicker
                  mode="user"
                  multiple
                  value={targetUserIds}
                  placeholder="搜索并选择一名或多名同事…"
                  onChange={(v) => setTargetUserIds(Array.isArray(v) ? v : v ? [v] : [])}
                />
              )}
            </div>

            <div className="space-y-1.5">
              <label className="text-xs font-medium text-foreground">说明备注</label>
              <Textarea
                rows={2}
                value={actionNote}
                onChange={(e) => setActionNote(e.target.value)}
                placeholder="填写说明（选填）…"
              />
            </div>
          </div>

          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setModal(null)}>
              取消
            </Button>
            <Button
              type="button"
              size="sm"
              disabled={execAction.isPending}
              onClick={() => {
                if (!task) return;
                if (modal === 'TRANSFER') {
                  if (!targetUserId) return toast.warning('请选择转办接收人');
                  execAction.mutate(async () => {
                    await transferApprovalTask(task.taskId, { targetUserId, comment: actionNote.trim() });
                    toast.success('任务已转办');
                  });
                } else if (modal === 'CONSULT') {
                  if (!targetUserId) return toast.warning('请选择被征询人');
                  execAction.mutate(async () => {
                    await consultApprovalTask(task.taskId, { targetUserId, comment: actionNote.trim() });
                    toast.success('已发起意见征询');
                  });
                } else if (modal === 'ADD_SIGN') {
                  if (targetUserIds.length === 0) return toast.warning('请至少选择一名加签人');
                  execAction.mutate(async () => {
                    await addSignApprovalTask(task.taskId, {
                      targetUserIds,
                      addSignType,
                      comment: actionNote.trim(),
                    });
                    toast.success('加签成功');
                  });
                } else if (modal === 'REMOVE_SIGN') {
                  if (targetUserIds.length === 0) return toast.warning('请选择要减签的人员');
                  execAction.mutate(async () => {
                    await removeSignApprovalTask(task.taskId, {
                      targetUserIds,
                      comment: actionNote.trim(),
                    });
                    toast.success('减签成功');
                  });
                }
              }}
            >
              确认执行
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 高危实例控制二次确认弹窗 */}
      <ConfirmAlertDialog
        open={confirmKind !== null}
        onOpenChange={(o) => !o && setConfirmKind(null)}
        title={
          confirmKind === 'WITHDRAW'
            ? '确认撤回审批申请'
            : confirmKind === 'PAUSE'
              ? '确认挂起流程实例'
              : confirmKind === 'RESUME'
                ? '确认恢复流程实例'
                : '确认强制终止流程'
        }
        description={`单号：${instance.processNo || instance.instanceId} · ${instance.title}`}
        alertMessage={
          confirmKind === 'WITHDRAW'
            ? '撤回后流程将结束并自动通知关联业务单据释放占用状态（如考勤配额/请假天数/关联独占锁）。'
            : confirmKind === 'TERMINATE'
              ? '强制终止不可撤销，将立即关闭全部在途待办任务并向业务模块回写终止终态。'
              : confirmKind === 'PAUSE'
                ? '挂起期间所有待办任务暂停处理，SLA 计时将冻结直至恢复。'
                : '恢复后在途审批节点将继续流转。'
        }
        destructive={confirmKind === 'TERMINATE' || confirmKind === 'WITHDRAW'}
        requireReason={confirmKind === 'TERMINATE' || confirmKind === 'PAUSE'}
        loading={execAction.isPending}
        onConfirm={(reason) => {
          execAction.mutate(async () => {
            if (confirmKind === 'WITHDRAW') {
              await withdrawInstance(instance.instanceId, reason || '发起人主动撤回');
              toast.success('申请已撤回');
            } else if (confirmKind === 'PAUSE') {
              await pauseInstance(instance.instanceId, reason);
              toast.success('流程已挂起');
            } else if (confirmKind === 'RESUME') {
              await resumeInstance(instance.instanceId, reason || '管理员恢复流转');
              toast.success('流程已恢复');
            } else if (confirmKind === 'TERMINATE') {
              await terminateInstance(instance.instanceId, reason);
              toast.success('流程已强制终止');
            }
          });
        }}
      />
    </>
  );
}
