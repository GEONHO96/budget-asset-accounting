import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue'),
    meta: { public: true },
  },
  {
    path: '/',
    component: () => import('@/components/AppLayout.vue'),
    children: [
      { path: '', redirect: '/dashboard' },
      {
        path: 'dashboard',
        name: 'dashboard',
        component: () => import('@/views/DashboardView.vue'),
      },
      {
        path: 'budgets',
        name: 'budgets',
        component: () => import('@/views/BudgetListView.vue'),
      },
      {
        path: 'expenditures',
        name: 'expenditures',
        component: () => import('@/views/ExpenditureListView.vue'),
      },
      {
        path: 'expenditures/new',
        name: 'expenditure-new',
        component: () => import('@/views/ExpenditureDraftView.vue'),
      },
      {
        path: 'trial-balances',
        name: 'trial-balances',
        component: () => import('@/views/TrialBalanceView.vue'),
      },
    ],
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/dashboard',
  },
]

export const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach((to) => {
  const auth = useAuthStore()
  if (!to.meta.public && !auth.isAuthenticated) {
    return { name: 'login' }
  }
  if (to.name === 'login' && auth.isAuthenticated) {
    return { name: 'dashboard' }
  }
})
