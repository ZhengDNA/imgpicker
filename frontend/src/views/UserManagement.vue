<template>
  <div class="settings-page">
    <h2>👥 Users</h2>

    <!-- Add user form -->
    <div class="form-group">
      <label>Add New User</label>
      <div class="add-user-row">
        <input v-model="newUsername" type="text" placeholder="Username" />
        <input v-model="newPassword" type="password" placeholder="Password" />
        <button class="add-user-btn" @click="doAddUser" :disabled="adding">+</button>
      </div>
      <div v-if="addError" class="login-error">{{ addError }}</div>
    </div>

    <!-- User list -->
    <div class="form-group">
      <label>Current Users ({{ userList.length }})</label>
      <div v-if="loadingUsers" class="hint">Loading...</div>
      <div v-else class="user-list">
        <div v-for="user in userList" :key="user" class="user-item">
          <span class="user-name">{{ user }}</span>
          <button
            class="user-delete-btn"
            @click="doDeleteUser(user)"
            :disabled="userList.length <= 1"
            title="Delete user"
          >✕</button>
        </div>
      </div>
    </div>

    <!-- Change password -->
    <h2 style="margin-top: 24px;">🔑 Change Password</h2>
    <div class="form-group">
      <label>Old Password</label>
      <input v-model="oldPw" type="password" placeholder="Current password" />
    </div>
    <div class="form-group">
      <label>New Password</label>
      <input v-model="newPw" type="password" placeholder="New password" />
    </div>
    <button class="save-btn" @click="doChangePassword">Update Password</button>
    <div v-if="pwMsg" class="login-error" style="text-align:center;margin-top:8px;">{{ pwMsg }}</div>

    <!-- Bottom Nav -->
    <div class="bottom-nav">
      <button class="nav-btn" @click="$router.push('/')">
        <span class="icon">🏠</span><span>Home</span>
      </button>
      <button class="nav-btn" @click="$router.push('/trash')">
        <span class="icon">🗑️</span><span>Trash</span>
      </button>
      <button class="nav-btn" @click="$router.push('/settings')">
        <span class="icon">⚙️</span><span>Settings</span>
      </button>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { listUsers, addUser, deleteUser, changePassword } from '../api'

const userList = ref([])
const loadingUsers = ref(false)
const newUsername = ref('')
const newPassword = ref('')
const adding = ref(false)
const addError = ref('')
const oldPw = ref('')
const newPw = ref('')
const pwMsg = ref('')
let pwTimer = null

async function loadUsers() {
  loadingUsers.value = true
  try {
    const res = await listUsers()
    userList.value = res.data.users || []
  } catch (e) {
    console.error('Failed to load users:', e)
  } finally {
    loadingUsers.value = false
  }
}

async function doAddUser() {
  if (!newUsername.value || !newPassword.value) return
  adding.value = true
  addError.value = ''
  try {
    await addUser(newUsername.value, newPassword.value)
    newUsername.value = ''
    newPassword.value = ''
    await loadUsers()
  } catch (e) {
    addError.value = e.response?.data?.error || 'Failed to add user'
  } finally {
    adding.value = false
  }
}

async function doDeleteUser(username) {
  if (!confirm(`Delete user "${username}"?`)) return
  try {
    await deleteUser(username)
    await loadUsers()
  } catch (e) {
    alert(e.response?.data?.error || 'Failed to delete')
  }
}

async function doChangePassword() {
  if (!oldPw.value || !newPw.value) {
    pwMsg.value = 'Please fill in both fields'
    return
  }
  try {
    await changePassword(oldPw.value, newPw.value)
    oldPw.value = ''
    newPw.value = ''
    pwMsg.value = 'Password updated ✓'
  } catch (e) {
    pwMsg.value = e.response?.data?.error || 'Failed to update password'
  }
  clearTimeout(pwTimer)
  pwTimer = setTimeout(() => { pwMsg.value = '' }, 2500)
}

onMounted(loadUsers)
</script>
