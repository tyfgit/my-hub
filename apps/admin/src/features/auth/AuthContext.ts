import { createContext } from 'react'
import type { UserResponse } from '@my-hub/api-client'

export type AuthStatus = 'restoring' | 'anonymous' | 'authenticated'

export interface LoginInput {
  username: string
  password: string
}

export interface RegisterInput {
  username: string
  password: string
  nickname?: string
}

export interface CodeLoginInput {
  channel: 'email' | 'sms'
  target: string
  code: string
}

export interface AuthContextValue {
  status: AuthStatus
  user: UserResponse | null
  permissions: string[]
  login: (input: LoginInput) => Promise<void>
  loginByCode: (input: CodeLoginInput) => Promise<void>
  loginByOAuth: (provider: string, code: string, state: string) => Promise<void>
  register: (input: RegisterInput) => Promise<void>
  logout: () => Promise<void>
  reloadUser: () => Promise<void>
}

export const AuthContext = createContext<AuthContextValue | null>(null)