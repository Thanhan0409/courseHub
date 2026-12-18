import { userApi } from '../api/userApi'
import {
  toTeacherRegistration,
  toTeacherRegistrationConfig,
  toTeacherRegistrationRequestDto,
} from '../mappers/userMapper'
import type {
  TeacherRegistration,
  TeacherRegistrationConfig,
  TeacherRegistrationInput,
} from '../models/teacherRegistration'

export const userService = {
  async getTeacherRegistrationConfig(accessToken: string): Promise<TeacherRegistrationConfig> {
    const response = await userApi.getTeacherRegistrationConfig(accessToken)
    return toTeacherRegistrationConfig(response)
  },

  async registerTeacher(
    input: TeacherRegistrationInput,
    accessToken: string,
  ): Promise<TeacherRegistration> {
    const response = await userApi.registerTeacher(
      toTeacherRegistrationRequestDto(input),
      accessToken,
    )
    return toTeacherRegistration(response)
  },
}
