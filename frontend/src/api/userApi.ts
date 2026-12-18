import type {
  TeacherRegistrationConfigResponseDto,
  TeacherRegistrationRequestDto,
  TeacherRegistrationResponseDto,
} from '../dtos/user.dto'
import { requestJson } from './httpClient'

export const userApi = {
  getTeacherRegistrationConfig(accessToken: string) {
    return requestJson<TeacherRegistrationConfigResponseDto>(
      '/api/users/me/teacher-registration/config',
      { method: 'GET', accessToken },
    )
  },

  registerTeacher(request: TeacherRegistrationRequestDto, accessToken: string) {
    return requestJson<TeacherRegistrationResponseDto>(
      '/api/users/me/teacher-registration',
      { method: 'POST', body: request, accessToken },
    )
  },
}
