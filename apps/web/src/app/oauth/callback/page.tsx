"use client";

import { Suspense, useEffect, useRef, useState } from "react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useAuth } from "@/components/auth-provider";
import { describeAuthError } from "@/lib/errors";
import { clearPendingOAuth, readPendingOAuth } from "@/lib/oauth";

function OAuthCallbackInner() {
  const auth = useAuth();
  const router = useRouter();
  const searchParams = useSearchParams();
  const [error, setError] = useState<string | null>(null);
  const startedRef = useRef(false);

  useEffect(() => {
    if (startedRef.current) return;
    startedRef.current = true;
    void (async () => {
      const code = searchParams.get("code");
      const state = searchParams.get("state");
      const pending = readPendingOAuth();
      clearPendingOAuth();
      if (!code || !state) {
        setError("授权回调缺少必要参数，请重新发起登录");
        return;
      }
      if (!pending || pending.state !== state) {
        setError("授权请求已失效或与当前会话不匹配，请重新发起登录");
        return;
      }
      try {
        await auth.loginByOAuth(pending.provider, code, state);
        router.replace("/account");
      } catch (err) {
        setError(describeAuthError(err));
      }
    })();
  }, [auth, router, searchParams]);

  return (
    <div className="mh-page">
      <main className="mh-main">
        <div className="mh-brand">
          <span className="mh-brand-name">my-hub</span>
          <span className="mh-brand-note">第三方登录</span>
        </div>
        {error ? (
          <div className="mh-form">
            <p className="mh-error">{error}</p>
            <Link href="/login" className="mh-link">
              返回登录页
            </Link>
          </div>
        ) : (
          <p className="mh-loading">正在验证授权并登录…</p>
        )}
      </main>
    </div>
  );
}

export default function OAuthCallbackPage() {
  return (
    <Suspense fallback={<p className="mh-loading">正在验证授权并登录…</p>}>
      <OAuthCallbackInner />
    </Suspense>
  );
}