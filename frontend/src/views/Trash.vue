<template>
  <div class="trash-page">
    <h2>🗑️ Trash</h2>

    <div v-if="restoreToast" class="save-toast">{{ restoreToast }}</div>

    <div v-if="loading" class="loading">Loading...</div>

    <div v-else-if="trashItems.length === 0" class="trash-empty">
      Trash is empty
    </div>

    <div v-else>
      <div class="trash-toolbar" v-if="trashItems.length > 0">
        <button class="delete-all-btn" @click="confirmDeleteAll">🗑️ Delete All</button>
      </div>
      <div class="trash-grid">
        <div v-for="item in trashItems" :key="item.name" class="trash-card" @click="viewImage(item)">
          <img :src="getTrashThumbUrl(item.name)" :alt="item.name" loading="lazy" />
          <button class="restore-btn" @click.stop="doRestore(item)" title="Restore">↩</button>
          <button class="delete-btn" @click.stop="confirmDelete(item)">✕</button>
          <div class="file-name">{{ item.name }}</div>
        </div>
      </div>
    </div>

    <!-- Full-image viewer overlay -->
    <div v-if="viewingImage" class="trash-viewer-overlay" @click.self="viewingImage = null">
      <img
        v-if="viewingImage"
        :src="getTrashFileUrl(viewingImage.name)"
        :alt="viewingImage.name"
        class="trash-viewer-image"
      />
      <button class="trash-viewer-close" @click="viewingImage = null">✕</button>
      <div class="trash-viewer-name">{{ viewingImage?.name }}</div>
      <div class="trash-viewer-actions">
        <button class="viewer-action-btn restore" @click="doRestore(viewingImage); viewingImage = null">↩ Restore</button>
        <button class="viewer-action-btn delete" @click="deleteFromViewer">✕ Delete</button>
      </div>
    </div>

    <!-- Confirm delete-all dialog -->
    <div v-if="showConfirmAll" class="confirm-dialog" @click.self="showConfirmAll = false">
      <div class="dialog-box">
        <p>Delete ALL {{ trashItems.length }} files in trash?<br/><strong>This cannot be undone.</strong></p>
        <div class="dialog-actions">
          <button class="btn-cancel" @click="showConfirmAll = false">Cancel</button>
          <button class="btn-confirm" @click="doDeleteAll">Delete All</button>
        </div>
      </div>
    </div>
    <div v-if="showConfirm" class="confirm-dialog" @click.self="showConfirm = false">
      <div class="dialog-box">
        <p>Permanently delete this file?<br/><strong>{{ deleteTarget?.name }}</strong></p>
        <div class="dialog-actions">
          <button class="btn-cancel" @click="showConfirm = false">Cancel</button>
          <button class="btn-confirm" @click="doDelete">Delete</button>
        </div>
      </div>
    </div>

    <!-- Bottom Nav -->
    <div class="bottom-nav">
      <button class="nav-btn" @click="$router.push('/')">
        <span class="icon">🏠</span>
        <span>Home</span>
      </button>
      <button class="nav-btn active" @click="$router.push('/trash')">
        <span class="icon">🗑️</span>
        <span>Trash</span>
      </button>
      <button class="nav-btn" @click="$router.push('/settings')">
        <span class="icon">⚙️</span>
        <span>Settings</span>
      </button>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { listTrash, getTrashThumbUrl, getTrashFileUrl, permanentDelete, permanentDeleteAll, restoreFromTrash } from '../api'

const trashItems = ref([])
const loading = ref(true)
const showConfirm = ref(false)
const showConfirmAll = ref(false)
const deleteTarget = ref(null)
const viewingImage = ref(null)
const restoreToast = ref('')
let toastTimer = null

async function loadTrash() {
  loading.value = true
  try {
    const res = await listTrash()
    trashItems.value = res.data || []
  } catch (e) {
    console.error('Failed to load trash:', e)
    trashItems.value = []
  } finally {
    loading.value = false
  }
}

function confirmDelete(item) {
  deleteTarget.value = item
  showConfirm.value = true
}

function viewImage(item) {
  viewingImage.value = item
}

function deleteFromViewer() {
  if (!viewingImage.value) return
  deleteTarget.value = viewingImage.value
  showConfirm.value = true
}

async function doDelete() {
  if (!deleteTarget.value) return
  try {
    await permanentDelete(deleteTarget.value.name)
    showConfirm.value = false
    deleteTarget.value = null
    await loadTrash()
  } catch (e) {
    console.error('Failed to delete:', e)
  }
}

async function doRestore(item) {
  try {
    await restoreFromTrash(item.name)
    showToast('Restored ✓')
    await loadTrash()
  } catch (e) {
    console.error('Failed to restore:', e)
    showToast('Restore failed')
  }
}

function showToast(msg) {
  restoreToast.value = msg
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => { restoreToast.value = '' }, 1500)
}

function confirmDeleteAll() {
  showConfirmAll.value = true
}

async function doDeleteAll() {
  try {
    await permanentDeleteAll()
    showConfirmAll.value = false
    showToast('All deleted ✓')
    await loadTrash()
  } catch (e) {
    console.error('Failed to delete all:', e)
    showToast('Failed')
  }
}

onMounted(loadTrash)
</script>
