import type { AuthResponseDto, CheckEmailResponseDto } from '../dtos/auth.dto'
import type { Account } from '../models/account'
import type { CheckedEmail } from '../models/authFlow'
import type { AuthSession } from '../models/authSession'

export function toCheckedEmail(response: CheckEmailResponseDto): CheckedEmail {
  return {
    email: response.email,
    nextStep: response.nextStep,
  }
}

export function toAuthSession(response: AuthResponseDto, receivedAt = Date.now()): AuthSession {
  const account: Account = {
    id: response.account.id,
    email: response.account.email,
    firstName: response.account.firstName,
    lastName: response.account.lastName,
    role: response.account.role,
  }

  return {
    accessToken: response.accessToken,
    refreshToken: response.refreshToken,
    tokenType: response.tokenType,
    expiresAt: receivedAt + response.expiresIn * 1000,
    refreshExpiresAt: receivedAt + response.refreshTokenExpiresIn * 1000,
    account,
  }
}
