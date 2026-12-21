import { z } from 'zod'

/** 与后端 RegisterRequest / LoginByPasswordRequest 校验规则对齐 */
export const usernameSchema = z
  .string()
  .trim()
  .min(4, '用户名至少 4 位')
  .max(32, '用户名最多 32 位')
  .regex(/^[a-z0-9_]+$/, '仅支持小写字母、数字和下划线')

export const passwordSchema = z
  .string()
  .min(8, '密码至少 8 位')
  .max(64, '密码最多 64 位')
  .regex(/^(?=.*[A-Za-z])(?=.*\d)\S+$/, '需包含字母和数字，且不含空白')

export const loginSchema = z.object({
  username: z.string().trim().min(1, '请输入用户名').max(32, '用户名最多 32 位'),
  password: z.string().min(1, '请输入密码').max(64, '密码最多 64 位'),
})

export type LoginValues = z.infer<typeof loginSchema>

export const registerSchema = z
  .object({
    username: usernameSchema,
    nickname: z.string().trim().max(32, '昵称最多 32 位').optional(),
    password: passwordSchema,
    confirmPassword: z.string().min(1, '请再次输入密码'),
  })
  .refine((values) => values.password === values.confirmPassword, {
    message: '两次输入的密码不一致',
    path: ['confirmPassword'],
  })

export type RegisterValues = z.infer<typeof registerSchema>

export const changePasswordSchema = z
  .object({
    oldPassword: z.string().min(1, '请输入原密码').max(64, '密码最多 64 位'),
    newPassword: passwordSchema,
    confirmPassword: z.string().min(1, '请再次输入新密码'),
  })
  .refine((values) => values.newPassword === values.confirmPassword, {
    message: '两次输入的新密码不一致',
    path: ['confirmPassword'],
  })

export type ChangePasswordValues = z.infer<typeof changePasswordSchema>