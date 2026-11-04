import type { Account } from './account'

export interface AuthSession {
  accessToken: string
  tokenType: string
  expiresAt: number
  account: Account
}
