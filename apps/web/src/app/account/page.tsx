"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import type { IdentityResponse } from "@my-hub/api-client";
import { useAuth } from "@/components/auth-provider";
import { describeAuthError } from "@/lib/errors";
import { api } from "@/lib/session";

const PROVIDER_LABEL: Record<string, string> = {
  password: "账号密码",
  email: "邮箱",
  phone: "手机号",
  wechat: "微信",
  qq: "QQ",
};

function isEnabled(
  data: { providers?: { code?: string; enabled?: boolean }[] } | undefined,
  code: string,
): boolean {
  return data?.providers?.some((p) => p.code === code && p.enabled === true) ?? false;
}

function formatDate(value: string | undefined): string {
  if (!value) return "";
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return "";
  return d.toLocaleDateString("zh-CN");
}

function AccountView() {
  const auth = useAuth();
  const router = useRouter();
  const queryClient = useQueryClient();

  useEffect(() => {
    if (auth.status === "anonymous") router.replace("/login");
  }, [auth.status, router]);

  const identitiesQuery = useQuery({
    queryKey: ["me", "identities"],
    enabled: auth.status === "authenticated",
    queryFn: async () => (await api.me.listIdentities()) ?? [],
  });

  const providersQuery = useQuery({
    queryKey: ["auth", "providers"],
    staleTime: 60_000,
    queryFn: async () => {
      const result = await api.auth.getProviders();
      return { providers: result?.providers ?? [] };
    },
  });

  const emailEnabled = isEnabled(providersQuery.data, "email-code");
  const smsEnabled = isEnabled(providersQuery.data, "sms-code");
  const bindChannels: ("email" | "sms")[] = [
    ...(emailEnabled ? (["email"] as const) : []),
    ...(smsEnabled ? (["sms"] as const) : []),
  ];

  const [bindChannel, setBindChannel] = useState<"email" | "sms">("email");
  const activeBindChannel = bindChannels.includes(bindChannel) ? bindChannel : (bindChannels[0] ?? "email");
  const [bindTarget, setBindTarget] = useState("");
  const [bindCode, setBindCode] = useState("");
  const [bindError, setBindError] = useState<string | null>(null);
  const [bindSuccess, setBindSuccess] = useState<string | null>(null);
  const [bindCountdown, setBindCountdown] = useState(0);

  const [unbinding, setUnbinding] = useState<IdentityResponse | null>(null);
  const [unbindTarget, setUnbindTarget] = useState("");
  const [unbindCode, setUnbindCode] = useState("");
  const [unbindError, setUnbindError] = useState<string | null>(null);
  const [unbindCountdown, setUnbindCountdown] = useState(0);

  useEffect(() => {
    if (bindCountdown <= 0) return;
    const t = window.setTimeout(() => setBindCountdown((v) => v - 1), 1000);
    return () => window.clearTimeout(t);
  }, [bindCountdown]);

  useEffect(() => {
    if (unbindCountdown <= 0) return;
    const t = window.setTimeout(() => setUnbindCountdown((v) => v - 1), 1000);
    return () => window.clearTimeout(t);
  }, [unbindCountdown]);

  const bindMutation = useMutation({
    mutationFn: (body: { channel: "email" | "sms"; target: string; code: string }) => api.me.bindIdentity(body),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["me", "identities"] });
    },
  });

  const unbindMutation = useMutation({
    mutationFn: ({ id, body }: { id: string; body?: { channel?: string; code?: string } }) =>
      api.me.unbindIdentity(id, body),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["me", "identities"] });
    },
  });

  const sendBindCode = async () => {
    setBindError(null);
    setBindSuccess(null);
    if (!bindTarget.trim()) {
      setBindError(activeBindChannel === "sms" ? "请输入手机号" : "请输入邮箱");
      return;
    }
    try {
      await api.auth.sendCode({ channel: activeBindChannel, target: bindTarget.trim(), scene: "bind" });
      setBindSuccess("验证码已发送，5 分钟内有效");
      setBindCountdown(60);
    } catch (error) {
      setBindError(describeAuthError(error));
    }
  };

  const submitBind = async () => {
    setBindError(null);
    setBindSuccess(null);
    if (!bindTarget.trim() || !bindCode.trim()) {
      setBindError(!bindTarget.trim() ? (activeBindChannel === "sms" ? "请输入手机号" : "请输入邮箱") : "请输入验证码");
      return;
    }
    try {
      await bindMutation.mutateAsync({
        channel: activeBindChannel,
        target: bindTarget.trim(),
        code: bindCode.trim(),
      });
      setBindSuccess("绑定成功");
      setBindTarget("");
      setBindCode("");
    } catch (error) {
      setBindError(describeAuthError(error));
    }
  };

  const openUnbind = (identity: IdentityResponse) => {
    setUnbinding(identity);
    setUnbindTarget("");
    setUnbindCode("");
    setUnbindError(null);
    setUnbindCountdown(0);
  };

  const needsCode = unbinding?.provider === "email" || unbinding?.provider === "phone";

  const sendUnbindCode = async () => {
    if (!unbinding) return;
    setUnbindError(null);
    if (!unbindTarget.trim()) {
      setUnbindError(unbinding.provider === "phone" ? "请输入原手机号" : "请输入原邮箱");
      return;
    }
    try {
      await api.auth.sendCode({
        channel: unbinding.provider === "phone" ? "sms" : "email",
        target: unbindTarget.trim(),
        scene: "unbind",
      });
      setUnbindCountdown(60);
    } catch (error) {
      setUnbindError(describeAuthError(error));
    }
  };

  const submitUnbind = async () => {
    if (!unbinding) return;
    setUnbindError(null);
    if (needsCode && !unbindCode.trim()) {
      setUnbindError("请输入验证码");
      return;
    }
    try {
      await unbindMutation.mutateAsync({
        id: unbinding.id ?? "",
        ...(needsCode
          ? { body: { channel: unbinding.provider === "phone" ? "sms" : "email", code: unbindCode.trim() } }
          : {}),
      });
      setUnbinding(null);
    } catch (error) {
      setUnbindError(describeAuthError(error));
    }
  };

  const handleLogout = async () => {
    await auth.logout();
    router.replace("/login");
  };

  if (auth.status !== "authenticated") {
    return (
      <div className="mh-page">
        <main className="mh-main">
          <p className="mh-loading">正在恢复登录状态…</p>
        </main>
      </div>
    );
  }

  const identities = identitiesQuery.data ?? [];

  return (
    <div className="mh-page">
      <aside className="mh-aside">
        <div>
          <p className="mh-brand">
            <span className="mh-brand-name">my-hub</span>
            <span className="mh-brand-note">账号设置</span>
          </p>
          <h1 className="mh-aside-title">管理登录方式，让账号只属于你。</h1>
        </div>
        <p className="mh-aside-note">
          绑定邮箱或第三方账号后，可以在任一已启用的入口登录同一个账号。解绑邮箱或手机号时，需要向原地址发送验证码确认。
        </p>
      </aside>

      <main className="mh-main">
        <div className="mh-brand">
          <span className="mh-brand-name">{auth.user?.nickname || auth.user?.username || "账号"}</span>
          <button type="button" className="mh-btn mh-btn-quiet" onClick={() => void handleLogout()}>
            退出登录
          </button>
        </div>

        <section className="mh-section">
          <h2 className="mh-section-title">已绑定的登录方式</h2>
          <p className="mh-section-desc">至少保留一种登录方式；邮箱与手机号需发送原渠道验证码后才能解绑。</p>

          {identitiesQuery.isPending ? (
            <p className="mh-loading">正在加载…</p>
          ) : identitiesQuery.isError ? (
            <p className="mh-error">{describeAuthError(identitiesQuery.error)}</p>
          ) : identities.length === 0 ? (
            <p className="mh-hint">暂未绑定任何登录方式</p>
          ) : (
            <ul className="mh-list">
              {identities.map((identity) => (
                <li key={identity.id ?? identity.provider} className="mh-list-item">
                  <div className="mh-list-main">
                    <span className="mh-list-name">
                      {PROVIDER_LABEL[identity.provider ?? ""] ?? identity.provider}
                      {identity.provider === "password" ? <span className="mh-tag">主账号</span> : null}
                    </span>
                    <span className="mh-list-value">
                      {identity.displayValue || "—"}
                      {identity.createdAt ? ` · 绑定于 ${formatDate(identity.createdAt)}` : ""}
                    </span>
                  </div>
                  <button
                    type="button"
                    className="mh-btn mh-btn-secondary mh-btn-small"
                    onClick={() => openUnbind(identity)}
                  >
                    解绑
                  </button>
                </li>
              ))}
            </ul>
          )}

          {unbinding ? (
            <div className="mh-bind-box">
              <div className="mh-row">
                <strong style={{ fontSize: 14 }}>
                  解绑{PROVIDER_LABEL[unbinding.provider ?? ""] ?? unbinding.provider}
                </strong>
                <button type="button" className="mh-btn mh-btn-quiet" onClick={() => setUnbinding(null)}>
                  取消
                </button>
              </div>
              {needsCode ? (
                <>
                  <div className="mh-field">
                    <label className="mh-label" htmlFor="unbind-target">
                      原{unbinding.provider === "phone" ? "手机号" : "邮箱"}
                    </label>
                    <input
                      id="unbind-target"
                      className="mh-input"
                      placeholder={unbinding.provider === "phone" ? "11 位手机号" : "name@example.com"}
                      value={unbindTarget}
                      onChange={(event) => setUnbindTarget(event.target.value)}
                    />
                  </div>
                  <div className="mh-field">
                    <label className="mh-label" htmlFor="unbind-code">
                      验证码
                    </label>
                    <div className="mh-input-row">
                      <input
                        id="unbind-code"
                        className="mh-input"
                        inputMode="numeric"
                        maxLength={6}
                        placeholder="6 位验证码"
                        value={unbindCode}
                        onChange={(event) => setUnbindCode(event.target.value.replace(/\D/g, ""))}
                      />
                      <button
                        type="button"
                        className="mh-btn mh-btn-secondary mh-btn-small"
                        disabled={unbindCountdown > 0 || unbindTarget.trim().length === 0}
                        onClick={() => void sendUnbindCode()}
                      >
                        {unbindCountdown > 0 ? `${unbindCountdown}s 后重发` : "发送验证码"}
                      </button>
                    </div>
                  </div>
                </>
              ) : (
                <p className="mh-hint">解绑后将无法使用该方式登录同一个账号。</p>
              )}
              {unbindError ? <p className="mh-error">{unbindError}</p> : null}
              <button
                type="button"
                className="mh-btn mh-btn-primary"
                disabled={unbindMutation.isPending}
                onClick={() => void submitUnbind()}
              >
                确认解绑
              </button>
            </div>
          ) : null}
        </section>

        <section className="mh-section">
          <h2 className="mh-section-title">绑定新的登录方式</h2>
          <p className="mh-section-desc">
            {bindChannels.length === 0
              ? "管理员尚未启用邮箱 / 手机验证码登录，暂不可绑定。"
              : "通过验证码验证后，可将邮箱或手机号绑定到当前账号。"}
          </p>

          {bindChannels.length > 0 ? (
            <div className="mh-bind-box" style={{ marginTop: 0 }}>
              {bindChannels.length > 1 ? (
                <div className="mh-modes">
                  {bindChannels.map((channel) => (
                    <button
                      key={channel}
                      type="button"
                      role="tab"
                      aria-selected={activeBindChannel === channel}
                      className="mh-mode"
                      onClick={() => {
                        setBindChannel(channel);
                        setBindTarget("");
                        setBindCode("");
                        setBindError(null);
                        setBindSuccess(null);
                      }}
                    >
                      {channel === "sms" ? "手机号" : "邮箱"}
                    </button>
                  ))}
                </div>
              ) : null}
              <div className="mh-field">
                <label className="mh-label" htmlFor="bind-target">
                  {activeBindChannel === "sms" ? "手机号" : "邮箱"}
                </label>
                <input
                  id="bind-target"
                  className="mh-input"
                  placeholder={activeBindChannel === "sms" ? "11 位手机号" : "name@example.com"}
                  value={bindTarget}
                  onChange={(event) => setBindTarget(event.target.value)}
                />
              </div>
              <div className="mh-field">
                <label className="mh-label" htmlFor="bind-code">
                  验证码
                </label>
                <div className="mh-input-row">
                  <input
                    id="bind-code"
                    className="mh-input"
                    inputMode="numeric"
                    maxLength={6}
                    placeholder="6 位验证码"
                    value={bindCode}
                    onChange={(event) => setBindCode(event.target.value.replace(/\D/g, ""))}
                  />
                  <button
                    type="button"
                    className="mh-btn mh-btn-secondary mh-btn-small"
                    disabled={bindCountdown > 0 || bindTarget.trim().length === 0}
                    onClick={() => void sendBindCode()}
                  >
                    {bindCountdown > 0 ? `${bindCountdown}s 后重发` : "发送验证码"}
                  </button>
                </div>
              </div>
              {bindError ? <p className="mh-error">{bindError}</p> : null}
              {bindSuccess ? <p className="mh-success">{bindSuccess}</p> : null}
              <button
                type="button"
                className="mh-btn mh-btn-primary"
                disabled={bindMutation.isPending}
                onClick={() => void submitBind()}
              >
                {bindMutation.isPending ? "绑定中…" : "绑定"}
              </button>
            </div>
          ) : null}
        </section>
      </main>
    </div>
  );
}

export default function AccountPage() {
  const auth = useAuth();
  const router = useRouter();

  useEffect(() => {
    if (auth.status === "anonymous") router.replace("/login");
  }, [auth.status, router]);

  if (auth.status !== "authenticated") {
    return (
      <div className="mh-page">
        <main className="mh-main">
          <p className="mh-loading">正在恢复登录状态…</p>
        </main>
      </div>
    );
  }

  // 按会话重建表单状态：退出后重新登录时，不复用上一次残留的输入与报错
  return <AccountView key={auth.sessionEpoch} />;
}