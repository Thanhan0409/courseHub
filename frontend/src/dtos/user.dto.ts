import type { AccountRoleDto } from './auth.dto'

export interface TeacherRegistrationConfigResponseDto {
  feeAmount: number
  currency: string
  paymentRequired: boolean
  currentRole: AccountRoleDto
  eligible: boolean
}

export interface TeacherRegistrationRequestDto {
  expertise: string
  motivation: string
}

export interface TeacherRegistrationResponseDto {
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
  newRole: AccountRoleDto
  createdAt: string
  completedAt: string | null
}
