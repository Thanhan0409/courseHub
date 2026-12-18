import type {
  TeacherRegistrationConfigResponseDto,
  TeacherRegistrationRequestDto,
  TeacherRegistrationResponseDto,
} from '../dtos/user.dto'
import type {
  TeacherRegistration,
  TeacherRegistrationConfig,
  TeacherRegistrationInput,
} from '../models/teacherRegistration'

export function toTeacherRegistrationConfig(
  dto: TeacherRegistrationConfigResponseDto,
): TeacherRegistrationConfig {
  return {
    feeAmount: dto.feeAmount,
    currency: dto.currency,
    paymentRequired: dto.paymentRequired,
    currentRole: dto.currentRole,
    eligible: dto.eligible,
  }
}

export function toTeacherRegistration(
  dto: TeacherRegistrationResponseDto,
): TeacherRegistration {
  return {
    registrationId: dto.registrationId,
    userId: dto.userId,
    expertise: dto.expertise,
    motivation: dto.motivation,
    feeAmount: dto.feeAmount,
    currency: dto.currency,
    paymentStatus: dto.paymentStatus,
    status: dto.status,
    paymentRequired: dto.paymentRequired,
    paymentUrl: dto.paymentUrl,
    newRole: dto.newRole,
    createdAt: dto.createdAt,
    completedAt: dto.completedAt,
  }
}

export function toTeacherRegistrationRequestDto(
  input: TeacherRegistrationInput,
): TeacherRegistrationRequestDto {
  return {
    expertise: input.expertise.trim(),
    motivation: input.motivation.trim(),
  }
}
