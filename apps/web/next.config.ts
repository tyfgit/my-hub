import type { NextConfig } from "next";

/**
 * 开发环境将 /api/* 代理到本机后端（HUB_API_ORIGIN，默认 http://127.0.0.1:8080）；
 * 生产环境由网关 / 反向代理把 /api 转发到后端，浏览器始终同源请求。
 */
const apiOrigin = process.env.HUB_API_ORIGIN ?? "http://127.0.0.1:8080";

const nextConfig: NextConfig = {
  cacheComponents: true,
  partialPrefetching: true,
  turbopack: {
    rules: {
      "*.css": {
        loaders: ["@tailwindcss/turbopack"],
        as: "*.css",
      },
    },
  },
  async rewrites() {
    return [
      {
        source: "/api/:path*",
        destination: `${apiOrigin}/api/:path*`,
      },
    ];
  },
};

export default nextConfig;