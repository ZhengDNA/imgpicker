import { createRouter, createWebHashHistory } from 'vue-router'
import Home from '../views/Home.vue'
import Trash from '../views/Trash.vue'
import Settings from '../views/Settings.vue'
import Login from '../views/Login.vue'
import UserManagement from '../views/UserManagement.vue'

const routes = [
  { path: '/login', name: 'Login', component: Login, meta: { guest: true } },
  { path: '/', name: 'Home', component: Home, meta: { auth: true } },
  { path: '/trash', name: 'Trash', component: Trash, meta: { auth: true } },
  { path: '/settings', name: 'Settings', component: Settings, meta: { auth: true } },
  { path: '/users', name: 'Users', component: UserManagement, meta: { auth: true } }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes
})

router.beforeEach((to, from, next) => {
  const token = localStorage.getItem('imgpicker-token')
  if (to.meta.auth && !token) {
    next('/login')
  } else if (to.meta.guest && token) {
    next('/')
  } else {
    next()
  }
})

export default router
