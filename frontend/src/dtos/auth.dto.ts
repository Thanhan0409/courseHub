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

export type AccountRoleDto = 'STUDENT' | 'TEACHER' | 'ADMIN'

export interface AccountResponseDto {
  id: string
  email: string
  firstName: string
  lastName: string
  role: AccountRoleDto
}

export interface AuthResponseDto {
  accessToken: string
  refreshToken: string
  tokenType: string
  expiresIn: number
  refreshTokenExpiresIn: number
  account: AccountResponseDto
}

export interface RefreshTokenRequestDto {
  refreshToken: string
}

export interface ApiErrorDto {
  status?: number
  code?: string
  message?: string
  fieldErrors?: Record<string, string>
}
