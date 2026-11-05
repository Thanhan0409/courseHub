import type {
  AuthResponseDto,
  CheckEmailRequestDto,
  CheckEmailResponseDto,
  LoginRequestDto,
  RefreshTokenRequestDto,
  RegisterRequestDto,
} from '../dtos/auth.dto'
import { postJson } from './httpClient'

export const authApi = {
  checkEmail(request: CheckEmailRequestDto) {
    return postJson<CheckEmailResponseDto>('/api/auth/check-email', request)
  },

  login(request: LoginRequestDto) {
    return postJson<AuthResponseDto>('/api/auth/login', request)
  },

  register(request: RegisterRequestDto) {
    return postJson<AuthResponseDto>('/api/auth/register', request)
  },

  refresh(request: RefreshTokenRequestDto) {
    return postJson<AuthResponseDto>('/api/auth/refresh', request)
  },

  logout(request: RefreshTokenRequestDto) {
    return postJson<void>('/api/auth/logout', request)
  },
}
