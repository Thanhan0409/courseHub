export type AuthNextStepDto = 'LOGIN' | 'REGISTER'

export interface CheckEmailRequestDto {
  email: string
}

export interface CheckEmailResponseDto {
  email: string
  nextStep: AuthNextStepDto
}

export interface LoginRequestDto {
  email: string
  password: string
}

export interface RegisterRequestDto {
  email: string
  firstName: string
  lastName: string
  password: string
}

export interface AccountResponseDto {
  id: string
  email: string
  firstName: string
  lastName: string
}

export interface AuthResponseDto {
  accessToken: string
  tokenType: string
  expiresIn: number
  account: AccountResponseDto
}

export interface ApiErrorDto {
  status?: number
  code?: string
  message?: string
  fieldErrors?: Record<string, string>
}
