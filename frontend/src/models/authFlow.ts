export type AuthNextStep = 'LOGIN' | 'REGISTER'

export interface CheckedEmail {
  email: string
  nextStep: AuthNextStep
}
