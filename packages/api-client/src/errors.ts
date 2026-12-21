/**
 * API 调用错误：封装后端 Result 中的业务错误码或 HTTP 层错误。
 * 业务成功码固定为 "0"。
 */
export class ApiError extends Error {
  readonly code: string
  readonly httpStatus: number
  readonly traceId?: string
  readonly retryAfterSeconds?: number

  constructor(params: {
    code: string
    message: string
    httpStatus: number
    traceId?: string
    retryAfterSeconds?: number
  }) {
    super(params.message)
    this.name = 'ApiError'
    this.code = params.code
    this.httpStatus = params.httpStatus
    this.traceId = params.traceId
    this.retryAfterSeconds = params.retryAfterSeconds
  }
}

export function isApiError(error: unknown): error is ApiError {
  return error instanceof ApiError
}