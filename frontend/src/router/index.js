import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/authStore'
import AppLayout from '@/layouts/AppLayout.vue'
import LoginView from '@/views/LoginView.vue'
import InboxView from '@/views/InboxView.vue'
import AnalyticsView from '@/views/AnalyticsView.vue'
import ConnectionsView from '@/views/ConnectionsView.vue'
import ContactsView from '@/views/ContactsView.vue'
import TasksView from '@/views/TasksView.vue'
import NotesView from '@/views/NotesView.vue'
import CalendarView from '@/views/CalendarView.vue'
import ProfileView from '@/views/ProfileView.vue'
import OutboxView from '@/views/OutboxView.vue'
import ActionCenterView from '@/views/ActionCenterView.vue'
import AuditView from '@/views/AuditView.vue'
import BatchView from '@/views/BatchView.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: LoginView,
      meta: { public: true, title: 'Sign in' }
    },
    {
      path: '/',
      component: AppLayout,
      meta: { requiresAuth: true },
      children: [
        { path: '', redirect: '/action-center' },
        { path: 'action-center', name: 'action-center', component: ActionCenterView, meta: { title: 'Action Center' } },
        { path: 'inbox', name: 'inbox', component: InboxView, meta: { title: 'Inbox' } },
        { path: 'tasks', name: 'tasks', component: TasksView, meta: { title: 'Tasks' } },
        { path: 'contacts', name: 'contacts', component: ContactsView, meta: { title: 'Contacts' } },
        { path: 'notes', name: 'notes', component: NotesView, meta: { title: 'Notes' } },
        { path: 'calendar', name: 'calendar', component: CalendarView, meta: { title: 'Calendar' } },
        { path: 'analytics', name: 'analytics', component: AnalyticsView, meta: { title: 'Analytics' } },
        { path: 'audit', name: 'audit', component: AuditView, meta: { title: 'Audit Log' } },
        { path: 'batch', name: 'batch', component: BatchView, meta: { title: 'Batch Process' } },
        { path: 'connections', name: 'connections', component: ConnectionsView, meta: { title: 'Connections' } },
        { path: 'profile', name: 'profile', component: ProfileView, meta: { title: 'Profile' } },
        { path: 'outbox', name: 'outbox', component: OutboxView, meta: { title: 'Outbox' } }
      ]
    }
  ]
})

router.beforeEach((to) => {
  const auth = useAuthStore()

  if (to.meta.public) {
    if (auth.isAuthenticated && to.name === 'login') {
      return '/action-center'
    }
    return true
  }

  if (to.meta.requiresAuth && !auth.isAuthenticated) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  return true
})

export default router
