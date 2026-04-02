import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../store/auth'

const routes = [
  { path: '/', redirect: '/index' },
  { path: '/login', component: () => import('../views/LoginView.vue') },
  { path: '/register', component: () => import('../views/RegisterView.vue') },
  { path: '/index', component: () => import('../views/IndexView.vue') },
  { path: '/conceive/history', component: () => import('../views/HistoryView.vue') },
  { path: '/conceive/result/:id', component: () => import('../views/ConceiveResultView.vue') },
  { path: '/user/center', component: () => import('../views/UserCenterView.vue') },
  { path: '/chapter/list/:id', component: () => import('../views/ChapterListView.vue') },
  { path: '/chapter/editor/:cid/:chid?', component: () => import('../views/ChapterEditorView.vue') }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to, from, next) => {
  const auth = useAuthStore()
  if (to.path !== '/login' && to.path !== '/register' && !auth.token) {
    next('/login')
    return
  }
  next()
})

export default router
