export type AccountRole = 'STUDENT' | 'TEACHER' | 'ADMIN'

export interface Account {
  id: string
  email: string
  firstName: string
  lastName: string
  role: AccountRole
}
