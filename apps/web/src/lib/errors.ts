import { isApiError } from "@my-hub/api-client";

/** 将后端错误码与网络异常映射为面向用户的中文提示（web） */
export function describeAuthError(error: unknown): string {
  if (isApiError(error)) {
    switch (error.code) {
      case "A0101":
        return "验证码错误，请重新输入";
      case "A0102":
        return "验证码已过期，请重新获取";
      case "A0103":
        return `操作过于频繁，请 ${error.retryAfterSeconds ?? 60} 秒后再试`;
      case "A0104":
        return "该登录方式暂未启用";
      case "A0105":
        return "用户名或密码错误";
      case "A0106":
        return `账号已被临时锁定，请 ${error.retryAfterSeconds ?? 900} 秒后再试`;
      case "A0107":
        return "密码不符合强度要求：8–64 位，需同时包含字母和数字，且不含空白";
      case "A0108":
        return "当前未开放注册";
      case "A0109":
        return "账号已被禁用，请联系管理员";
      case "A0201":
      case "A0202":
        return "登录状态已失效，请重新登录";
      case "A0301":
        return "没有执行该操作的权限";
      case "B0102":
        return "该登录方式已被其他账号绑定";
      case "B0103":
        return "至少保留一种登录方式，无法解绑最后一个";
      case "B0104":
        return "绑定关系不存在";
      case "B0404":
        return error.message || "账号不存在";
      default:
        if (error.httpStatus >= 500) return "服务暂时不可用，请稍后重试";
        return error.message || "请求失败，请稍后重试";
    }
  }
  if (error instanceof TypeError) {
    return "无法连接服务器，请检查网络或后端服务状态";
  }
  return "发生未知错误，请稍后重试";
}