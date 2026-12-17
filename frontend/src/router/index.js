import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { homeForRole, canAccessRole } from './roleRoutes'
import LoginView from '@/views/LoginView.vue'
import WorkbenchView from '@/views/WorkbenchView.vue'
import ClubView from '@/views/ClubView.vue'
import VenueView from '@/views/VenueView.vue'
import ActivityView from '@/views/ActivityView.vue'
import MessageView from '@/views/MessageView.vue'
import ParticipationView from '@/views/ParticipationView.vue'
import CreditView from '@/views/CreditView.vue'
import ReviewView from '@/views/ReviewView.vue'
import ReportView from '@/views/ReportView.vue'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    { path: '/', redirect: '/login' },
    { path: '/login', name: 'login', component: LoginView },
    { path: '/activities', name: 'student', component: WorkbenchView, meta: { role: 'STUDENT' } },
    { path: '/leader', name: 'leader', component: WorkbenchView, meta: { role: 'LEADER' } },
    { path: '/admin', name: 'admin', component: WorkbenchView, meta: { role: 'ADMIN' } },
    { path: '/clubs', name: 'clubs', component: ClubView, meta: { requiresAuth: true } },
    { path: '/venues', name: 'venues', component: VenueView, meta: { requiresAuth: true, roles: ['LEADER', 'ADMIN'] } },
    { path: '/activity-list', name: 'activity-list', component: ActivityView, meta: { requiresAuth: true, activityMode: 'public' } },
    { path: '/activity/:id', name: 'activity-detail', component: ActivityView, meta: { requiresAuth: true, activityMode: 'public' } },
    { path: '/manage-activities', name: 'manage-activities', component: ActivityView, meta: { requiresAuth: true, roles: ['LEADER'], activityMode: 'mine' } },
    { path: '/activity-approvals', name: 'activity-approvals', component: ActivityView, meta: { requiresAuth: true, roles: ['ADMIN'], activityMode: 'admin' } },
    { path: '/messages', name: 'messages', component: MessageView, meta: { requiresAuth: true } },
    { path: '/participation/:id', component: ParticipationView, meta: { requiresAuth: true, roles: ['STUDENT'], participationMode: 'student' } },
    { path: '/my-registrations', component: ParticipationView, meta: { requiresAuth: true, roles: ['STUDENT'], participationMode: 'mine' } },
    { path: '/manage-participation/:id', component: ParticipationView, meta: { requiresAuth: true, roles: ['LEADER'], participationMode: 'leader' } },
    { path: '/my-quotas', component: ParticipationView, meta: { requiresAuth: true, roles: ['LEADER'], participationMode: 'quota' } },
    { path: '/quota-approvals', component: ParticipationView, meta: { requiresAuth: true, roles: ['ADMIN'], participationMode: 'admin' } },
    { path: '/my-credits', component: CreditView, meta: { requiresAuth: true, roles: ['STUDENT'], creditMode: 'student' } },
    { path: '/credit-corrections', component: CreditView, meta: { requiresAuth: true, roles: ['ADMIN'], creditMode: 'admin' } },
    { path: '/reviews', component: ReviewView, meta: { requiresAuth: true, roles: ['STUDENT', 'LEADER', 'ADMIN'] } },
    { path: '/reports', component: ReportView, meta: { requiresAuth: true, roles: ['LEADER', 'ADMIN'] } },
    { path: '/:pathMatch(.*)*', redirect: '/login' },
  ],
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  if (!auth.initialized || to.meta.role || to.meta.requiresAuth) {
    try {
      await auth.restore()
    } catch (error) {
      auth.clear()
      console.warn('无法恢复会话，请检查后端连接', error.message)
    }
  }
  if (to.meta.requiresAuth && !auth.actor) return to.name === 'activity-detail' && /^\d+$/.test(String(to.params.id)) ? { name: 'login', query: { next: to.path } } : '/login'
  if (to.meta.roles && !to.meta.roles.includes(auth.actor?.role)) return auth.actor ? homeForRole(auth.actor.role) : '/login'
  if (to.meta.role) {
    if (!auth.actor) return '/login'
    if (!canAccessRole(auth.actor.role, to.meta.role)) return homeForRole(auth.actor.role)
  }
  if (to.name === 'login' && auth.actor) return homeForRole(auth.actor.role)
  return true
})

export default router
