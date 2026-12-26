import React, { useState } from 'react';
import { toast } from '@/components/ui/toast';
import { Button } from '@/components/ui/button';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { changeProfilePassword } from '@/services/auth/session';

interface ForcePasswordChangeDialogProps {
  open: boolean;
  onChanged: () => Promise<unknown>;
  onLogout: () => Promise<void>;
  clearForcePasswordChange: () => void;
}

export const ForcePasswordChangeDialog: React.FC<ForcePasswordChangeDialogProps> = ({
  open,
  onChanged,
  onLogout,
  clearForcePasswordChange,
}) => {
  const [oldPassword, setOldPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [saving, setSaving] = useState(false);

  const submit = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!oldPassword.trim() || !newPassword.trim()) {
      toast.error('请完整填写密码');
      return;
    }
    if (!/^[A-Za-z0-9]+$/.test(newPassword)) {
      toast.error('新密码只能包含字母或数字');
      return;
    }
    if (newPassword !== confirmPassword) {
      toast.error('两次输入的新密码不一致');
      return;
    }
    if (oldPassword === newPassword) {
      toast.error('新密码不能与当前密码相同');
      return;
    }

    setSaving(true);
    try {
      await changeProfilePassword(oldPassword, newPassword);
      setOldPassword('');
      setNewPassword('');
      setConfirmPassword('');
      clearForcePasswordChange();
      await onChanged();
      toast.success('密码已更新');
      window.dispatchEvent(new Event('cloudflow:password-updated'));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={() => {}}>
      <DialogContent className="max-w-md" showCloseButton={false}>
        <DialogHeader>
          <DialogTitle>首次登录需修改密码</DialogTitle>
          <DialogDescription>
            当前账号使用初始密码，完成修改后才能继续访问系统。
          </DialogDescription>
        </DialogHeader>
        <form id="force-password-change-form" onSubmit={submit} className="space-y-4">
          <div className="space-y-1.5">
            <label htmlFor="force-password-old" className="text-xs font-medium text-foreground">当前密码</label>
            <Input
              id="force-password-old"
              type="password"
              value={oldPassword}
              onChange={(event) => setOldPassword(event.target.value)}
              autoComplete="current-password"
              required
            />
          </div>
          <div className="space-y-1.5">
            <label htmlFor="force-password-new" className="text-xs font-medium text-foreground">新密码</label>
            <Input
              id="force-password-new"
              type="password"
              value={newPassword}
              onChange={(event) => setNewPassword(event.target.value)}
              autoComplete="new-password"
              required
            />
          </div>
          <div className="space-y-1.5">
            <label htmlFor="force-password-confirm" className="text-xs font-medium text-foreground">确认新密码</label>
            <Input
              id="force-password-confirm"
              type="password"
              value={confirmPassword}
              onChange={(event) => setConfirmPassword(event.target.value)}
              autoComplete="new-password"
              required
            />
          </div>
        </form>
        <DialogFooter className="flex w-full justify-between gap-3">
          <Button variant="outline" onClick={() => void onLogout()} disabled={saving}>
            退出登录
          </Button>
          <Button type="submit" form="force-password-change-form" disabled={saving}>
            {saving ? '提交中...' : '更新密码'}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
};
