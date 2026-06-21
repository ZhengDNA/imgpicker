<template>
  <div class="settings-page">
    <h2>⚙️ Settings</h2>

    <!-- Base Path Browser -->
    <div class="form-group">
      <label>Server File Base Path</label>
      <div class="path-breadcrumb">{{ baseBrowsePath || '(Root)' }}</div>
      <div class="folder-picker">
        <!-- Go up -->
        <div
          v-if="baseParentPath !== null"
          class="folder-option folder-up"
          @click="browseTo(baseParentPath)"
        >
          <span class="folder-icon">↩</span>
          <span class="folder-name">..</span>
        </div>
        <!-- Loading -->
        <div v-if="loadingBasePath" class="folder-option muted">
          <span class="folder-name">Loading...</span>
        </div>
        <!-- Empty -->
        <div v-else-if="baseFolders.length === 0 && !loadingBasePath" class="folder-option muted">
          <span class="folder-name">No folders found</span>
        </div>
        <!-- Folder list -->
        <div
          v-for="folder in baseFolders"
          :key="folder"
          class="folder-option"
          @click="browseInto(folder)"
        >
          <span class="folder-icon">📁</span>
          <span class="folder-name">{{ folder }}</span>
        </div>
      </div>
      <div class="hint">Browse and select the root directory where images are stored.</div>
    </div>

    <!-- Current Folder Picker -->
    <div class="form-group">
      <label>Current Folder</label>
      <div class="folder-picker">
        <div
          v-for="folder in folderList"
          :key="folder"
          class="folder-option"
          :class="{ active: form.currentFolder === folder }"
          @click="form.currentFolder = folder"
        >
          <span class="folder-icon">{{ folder === '' ? '📁' : '📂' }}</span>
          <span class="folder-name">{{ folder === '' ? '(Root)' : folder }}</span>
          <span v-if="form.currentFolder === folder" class="check-mark">✓</span>
        </div>
      </div>
      <div v-if="loadingFolders" class="hint">Loading folders...</div>
      <div v-else class="hint">Select a sub-folder under the base path to display.</div>
    </div>

    <div class="form-group">
      <label>Skip Count (jump N images)</label>
      <input
        v-model.number="form.skipCount"
        type="number"
        min="1"
        max="999"
        placeholder="10"
      />
      <div class="hint">Number of images to skip when using the jump buttons on the home page.</div>
    </div>

    <button class="save-btn" @click="saveSettings">Save Settings</button>

    <button class="link-btn" @click="$router.push('/users')">👥 Manage Users</button>
    <button class="logout-btn" @click="doLogout">🚪 Sign Out</button>

    <div v-if="toast" class="save-toast">{{ toast }}</div>

    <!-- Bottom Nav -->
    <div class="bottom-nav">
      <button class="nav-btn" @click="$router.push('/')">
        <span class="icon">🏠</span>
        <span>Home</span>
      </button>
      <button class="nav-btn" @click="$router.push('/trash')">
        <span class="icon">🗑️</span>
        <span>Trash</span>
      </button>
      <button class="nav-btn active" @click="$router.push('/settings')">
        <span class="icon">⚙️</span>
        <span>Settings</span>
      </button>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { getConfig, updateConfig, listFolders, browsePath, logout } from '../api'

const router = useRouter()

const form = ref({
  basePath: '',
  currentFolder: '',
  skipCount: 10
})

// Base path browser state
const baseBrowsePath = ref('')
const baseParentPath = ref(null)
const baseFolders = ref([])
const loadingBasePath = ref(false)

// Current folder state
const folderList = ref([])
const loadingFolders = ref(false)

const toast = ref('')
let toastTimer = null

async function loadConfig() {
  try {
    const res = await getConfig()
    form.value.basePath = res.data.basePath || ''
    form.value.currentFolder = res.data.currentFolder || ''
    form.value.skipCount = res.data.skipCount || 10
    // Open the base path browser at the current basePath
    await browseTo(form.value.basePath)
    // Load subfolder list
    await loadFolderList()
  } catch (e) {
    console.error('Failed to load config:', e)
    await browseTo('')
  }
}

async function browseTo(path) {
  loadingBasePath.value = true
  try {
    const res = await browsePath(path)
    baseBrowsePath.value = res.data.currentPath || ''
    baseParentPath.value = res.data.parentPath !== undefined ? res.data.parentPath : null
    baseFolders.value = res.data.folders || []
    // Update form.basePath with the selected path
    form.value.basePath = baseBrowsePath.value
  } catch (e) {
    console.error('Failed to browse path:', e)
    baseFolders.value = []
  } finally {
    loadingBasePath.value = false
  }
}

function browseInto(folderName) {
  // Join current path with folder name
  const current = baseBrowsePath.value
  const sep = current.endsWith('/') || current.endsWith('\\') || current === '' ? '' : '/'
  browseTo(current + sep + folderName)
}

async function loadFolderList() {
  loadingFolders.value = true
  try {
    const res = await listFolders()
    folderList.value = res.data || ['']
    if (!folderList.value.includes(form.value.currentFolder)) {
      form.value.currentFolder = ''
    }
  } catch (e) {
    console.error('Failed to load folders:', e)
    folderList.value = ['']
  } finally {
    loadingFolders.value = false
  }
}

async function saveSettings() {
  try {
    // Sync basePath before saving
    form.value.basePath = baseBrowsePath.value
    await updateConfig({
      basePath: form.value.basePath,
      currentFolder: form.value.currentFolder,
      skipCount: form.value.skipCount
    })
    // Reload subfolder list after save (basePath might have changed)
    await loadFolderList()
    showToast('Settings saved ✓')
  } catch (e) {
    console.error('Failed to save config:', e)
    showToast('Failed to save')
  }
}

function showToast(msg) {
  toast.value = msg
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => {
    toast.value = ''
  }, 2000)
}

async function doLogout() {
  try { await logout() } catch (_) { /* ignore */ }
  localStorage.removeItem('imgpicker-token')
  localStorage.removeItem('imgpicker-user')
  router.replace('/login')
}

onMounted(loadConfig)
</script>
