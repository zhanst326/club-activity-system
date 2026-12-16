export const roleHome = Object.freeze({
  STUDENT: '/activities',
  LEADER: '/leader',
  ADMIN: '/admin',
})

export function homeForRole(role) {
  return Object.hasOwn(roleHome, role) ? roleHome[role] : '/login'
}

export function canAccessRole(role, allowedRole) {
  return role === allowedRole && Object.hasOwn(roleHome, role)
}
