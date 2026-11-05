import type { CheckedEmail } from '../models/authFlow'
import type { AuthSession } from '../models/authSession'
import { toAuthSession, toCheckedEmail } from '../mappers/authMapper'
import { authApi } from '../api/authApi'

export const authService = {
  async checkEmail(email: string): Promise<CheckedEmail> {
    const response = await authApi.checkEmail({ email })
    return toCheckedEmail(response)
  },

  async signIn(email: string, password: string): Promise<AuthSession> {
    const response = await authApi.login({ email, password })
    return toAuthSession(response)
  },

  async signUp(input: { email: string; firstName: string; lastName: string; password: string }): Promise<AuthSession> {
    const response = await authApi.register(input)
    return toAuthSession(response)
  },

  async refresh(refreshToken: string): Promise<AuthSession> {
    const response = await authApi.refresh({ refreshToken })
    return toAuthSession(response)
  },

  async logout(refreshToken: string): Promise<void> {
    await authApi.logout({ refreshToken })
  },
}
