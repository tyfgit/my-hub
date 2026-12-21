"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";
import { useAuth } from "@/components/auth-provider";

/** 首页：已登录进入账号设置，未登录进入登录页 */
export default function Home() {
  const auth = useAuth();
  const router = useRouter();

  useEffect(() => {
    if (auth.status === "authenticated") router.replace("/account");
    if (auth.status === "anonymous") router.replace("/login");
  }, [auth.status, router]);

  return (
    <div className="mh-page">
      <main className="mh-main">
        <p className="mh-loading">正在加载…</p>
      </main>
    </div>
  );
}