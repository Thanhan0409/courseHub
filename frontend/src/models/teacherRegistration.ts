import type { AccountRole } from './account'

export interface TeacherRegistrationConfig {
  feeAmount: number
  currency: string
  paymentRequired: boolean
  currentRole: AccountRole
  eligible: boolean
}

export interface TeacherRegistrationInput {
  expertise: string
  motivation: string
}

export interface TeacherRegistration {
  registrationId: string
  userId: string
  expertise: string
  motivation: string
  feeAmount: number
  currency: string
  paymentStatus: string
  status: string
  paymentRequired: boolean
  paymentUrl: string | null
  newRole: AccountRole
  createdAt: string
  completedAt: string | null
}
