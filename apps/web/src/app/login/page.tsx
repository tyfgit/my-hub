"use client";

import { useEffect, useRef, useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import { useMutation, useQuery } from "@tanstack/react-query";
import { useAuth } from "@/components/auth-provider";
import { describeAuthError } from "@/lib/errors";
import { startOAuthLogin } from "@/lib/oauth";
import { api } from "@/lib/session";

type LoginMode = "password" | "email-code" | "sms-code";

const MODE_LABEL: Record<LoginMode, string> = {
  password: "账号密码",
  "email-code": "邮箱验证码",
  "sms-code": "手机验证码",
};

function isEnabled(
  data: { providers?: { code?: string; enabled?: boolean }[] } | undefined,
  code: string,
): boolean {
  return data?.providers?.some((p) => p.code === code && p.enabled === true) ?? false;
}

export default function LoginPage() {
  const auth = useAuth();
  const router = useRouter();
  const providersQuery = useQuery({
    queryKey: ["auth", "providers"],
    staleTime: 60_000,
    queryFn: async () => {
      const result = await api.auth.getProviders();
      return { registerEnabled: result?.registerEnabled ?? false, providers: result?.providers ?? [] };
    },
  });

  const [mode, setMode] = useState<LoginMode>("password");
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [target, setTarget] = useState("");
  const [code, setCode] = useState("");
  const [formError, setFormError] = useState<string | null>(null);
  const [sendHint, setSendHint] = useState<string | null>(null);
  const [countdown, setCountdown] = useState(0);
  const timerRef = useRef<number | null>(null);

  const passwordEnabled = isEnabled(providersQuery.data, "password");
  const emailEnabled = isEnabled(providersQuery.data, "email-code");
  const smsEnabled = isEnabled(providersQuery.data, "sms-code");
  const wechatEnabled = isEnabled(providersQuery.data, "wechat");
  const qqEnabled = isEnabled(providersQuery.data, "qq");

  const modes: LoginMode[] = [
    ...(passwordEnabled ? (["password"] as LoginMode[]) : []),
    ...(emailEnabled ? (["email-code"] as LoginMode[]) : []),
    ...(smsEnabled ? (["sms-code"] as LoginMode[]) : []),
  ];
  const activeMode: LoginMode = modes.includes(mode) ? mode : (modes[0] ?? "password");

  useEffect(() => {
    if (auth.status === "authenticated") router.replace("/account");
  }, [auth.status, router]);

  useEffect(() => {
    if (countdown <= 0) return;
    timerRef.current = window.setTimeout(() => setCountdown((value) => value - 1), 1000);
    return () => {
      if (timerRef.current) window.clearTimeout(timerRef.current);
    };
  }, [countdown]);

  const sendCodeMutation = useMutation({
    mutationFn: async () => {
      setSendHint(null);
      await api.auth.sendCode({
        channel: activeMode === "sms-code" ? "sms" : "email",
        target: target.trim(),
        scene: "login",
      });
    },
    onSuccess: () => {
      setSendHint("验证码已发送，5 分钟内有效");
      setCountdown(60);
    },
    onError: (error) => setFormError(describeAuthError(error)),
  });

  const submitPassword = async (event: FormEvent) => {
    event.preventDefault();
    setFormError(null);
    if (!username.trim() || !password) {
      setFormError("请输入用户名和密码");
      return;
    }
    try {
      await auth.loginPassword({ username, password });
      router.replace("/account");
    } catch (error) {
      setFormError(describeAuthError(error));
    }
  };

  const submitCode = async (event: FormEvent) => {
    event.preventDefault();
    setFormError(null);
    if (!target.trim()) {
      setFormError(activeMode === "sms-code" ? "请输入手机号" : "请输入邮箱");
      return;
    }
    if (!code.trim()) {
      setFormError("请输入验证码");
      return;
    }
    try {
      await auth.loginByCode({ channel: activeMode === "sms-code" ? "sms" : "email", target, code });
      router.replace("/account");
    } catch (error) {
      setFormError(describeAuthError(error));
    }
  };

  const handleOAuth = async (provider: string) => {
    setFormError(null);
    try {
      await startOAuthLogin(provider);
    } catch (error) {
      setFormError(describeAuthError(error));
    }
  };

  const submitting = auth.status === "restoring";

  return (
    <div className="mh-page">
      <aside className="mh-aside">
        <div>
          <p className="mh-brand">
            <span className="mh-brand-name">my-hub</span>
            <span className="mh-brand-note">账号中心</span>
          </p>
          <h1 className="mh-aside-title">一个账号，管理你在 my-hub 的所有入口。</h1>
        </div>
        <p className="mh-aside-note">
          支持账号密码与邮箱验证码登录；已绑定的登录方式可在登录后统一管理。验证码与第三方登录入口仅在管理员启用后出现。
        </p>
      </aside>

      <main className="mh-main">
        <div className="mh-brand">
          <span className="mh-brand-name">my-hub</span>
          <span className="mh-brand-note">登录</span>
        </div>

        {providersQuery.isPending ? (
          <p className="mh-loading">正在加载登录方式…</p>
        ) : providersQuery.isError ? (
          <p className="mh-error">{describeAuthError(providersQuery.error)}</p>
        ) : modes.length === 0 ? (
          <p className="mh-error">当前未启用任何登录方式，请联系管理员。</p>
        ) : (
          <>
            {formError ? <p className="mh-error">{formError}</p> : null}

            {modes.length > 1 ? (
              <div className="mh-modes" role="tablist" aria-label="登录方式">
                {modes.map((item) => (
                  <button
                    key={item}
                    type="button"
                    role="tab"
                    aria-selected={activeMode === item}
                    className="mh-mode"
                    onClick={() => {
                      setMode(item);
                      setFormError(null);
                      setSendHint(null);
                    }}
                  >
                    {MODE_LABEL[item]}
                  </button>
                ))}
              </div>
            ) : null}

            {activeMode === "password" ? (
              <form className="mh-form" noValidate onSubmit={submitPassword}>
                <div className="mh-field">
                  <label className="mh-label" htmlFor="username">
                    用户名
                  </label>
                  <input
                    id="username"
                    className="mh-input"
                    autoComplete="username"
                    autoFocus
                    placeholder="请输入用户名"
                    value={username}
                    onChange={(event) => setUsername(event.target.value)}
                  />
                </div>
                <div className="mh-field">
                  <label className="mh-label" htmlFor="password">
                    密码
                  </label>
                  <input
                    id="password"
                    type="password"
                    className="mh-input"
                    autoComplete="current-password"
                    placeholder="请输入密码"
                    value={password}
                    onChange={(event) => setPassword(event.target.value)}
                  />
                </div>
                <button type="submit" className="mh-btn mh-btn-primary" disabled={submitting}>
                  {submitting ? "正在恢复会话…" : "登录"}
                </button>
              </form>
            ) : (
              <form className="mh-form" noValidate onSubmit={submitCode}>
                <div className="mh-field">
                  <label className="mh-label" htmlFor="target">
                    {activeMode === "sms-code" ? "手机号" : "邮箱"}
                  </label>
                  <input
                    id="target"
                    className="mh-input"
                    autoComplete={activeMode === "sms-code" ? "tel" : "email"}
                    autoFocus
                    placeholder={activeMode === "sms-code" ? "11 位手机号" : "name@example.com"}
                    value={target}
                    onChange={(event) => setTarget(event.target.value)}
                  />
                </div>
                <div className="mh-field">
                  <div className="mh-inline-actions">
                    <label className="mh-label" htmlFor="code">
                      验证码
                    </label>
                    {sendHint ? <span className="mh-hint">{sendHint}</span> : null}
                  </div>
                  <div className="mh-input-row">
                    <input
                      id="code"
                      className="mh-input"
                      inputMode="numeric"
                      autoComplete="one-time-code"
                      maxLength={6}
                      placeholder="6 位验证码"
                      value={code}
                      onChange={(event) => setCode(event.target.value.replace(/\D/g, ""))}
                    />
                    <button
                      type="button"
                      className="mh-btn mh-btn-secondary mh-btn-small"
                      disabled={sendCodeMutation.isPending || countdown > 0 || target.trim().length === 0}
                      onClick={() => sendCodeMutation.mutate()}
                    >
                      {countdown > 0 ? `${countdown}s 后重发` : "发送验证码"}
                    </button>
                  </div>
                </div>
                <button type="submit" className="mh-btn mh-btn-primary" disabled={submitting}>
                  登录
                </button>
              </form>
            )}

            {wechatEnabled || qqEnabled ? (
              <div className="mh-form" style={{ marginTop: "20px" }}>
                <div className="mh-divider">第三方登录</div>
                {wechatEnabled ? (
                  <button
                    type="button"
                    className="mh-btn mh-btn-secondary"
                    onClick={() => void handleOAuth("wechat")}
                  >
                    使用微信登录
                  </button>
                ) : null}
                {qqEnabled ? (
                  <button
                    type="button"
                    className="mh-btn mh-btn-secondary"
                    onClick={() => void handleOAuth("qq")}
                  >
                    使用 QQ 登录
                  </button>
                ) : null}
              </div>
            ) : null}

            <p className="mh-footnote">
              还没有账号？在管理员开启注册后，可使用账号密码方式注册；或先登录后到「账号设置」绑定邮箱与第三方账号。
            </p>
          </>
        )}
      </main>
    </div>
  );
}