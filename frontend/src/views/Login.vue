<template>
  <div class="login-page">
    <div class="login-card">
      <h1>🖼️ ImagePicker</h1>
      <p class="login-subtitle">Please sign in to continue</p>
      <form @submit.prevent="doLogin">
        <div class="form-group">
          <input
            v-model="username"
            type="text"
            placeholder="Username"
            autocomplete="username"
            required
          />
        </div>
        <div class="form-group">
          <input
            v-model="password"
            type="password"
            placeholder="Password"
            autocomplete="current-password"
            required
          />
        </div>
        <button type="submit" class="login-btn" :disabled="loading">
          {{ loading ? 'Signing in...' : 'Sign In' }}
        </button>
      </form>
      <p v-if="error" class="login-error">{{ error }}</p>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { login } from '../api'

const router = useRouter()
const username = ref('')
const password = ref('')
const loading = ref(false)
const error = ref('')

async function doLogin() {
  if (!username.value || !password.value) return
  loading.value = true
  error.value = ''
  try {
    const res = await login(username.value, password.value)
    const token = res.data.token
    localStorage.setItem('imgpicker-token', token)
    localStorage.setItem('imgpicker-user', username.value)
    router.replace('/')
  } catch (e) {
    error.value = e.response?.data?.error || 'Login failed'
  } finally {
    loading.value = false
  }
}
</script>
