import type { Account } from './account'

export interface AuthSession {
  accessToken: string
  refreshToken: string
  tokenType: string
  expiresAt: number
  refreshExpiresAt: number
  account: Account
}
