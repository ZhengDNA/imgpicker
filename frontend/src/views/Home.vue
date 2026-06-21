<template>
  <!-- Thumbnail Strip -->
  <div class="thumbnail-strip">
    <div class="thumb-list" ref="thumbListRef">
      <div
        v-for="item in thumbWindow"
        :key="item.name"
        class="thumb-item"
        :class="{ active: item.index === currentIndex }"
        @click="goTo(item.index)"
      >
        <img :src="getThumbUrl(item.name)" :alt="item.name" loading="lazy" />
      </div>
    </div>
  </div>

  <!-- Image Viewer -->
  <div
    class="image-viewer"
    ref="viewerRef"
    @touchstart="onTouchStart"
    @touchmove="onTouchMove"
    @touchend="onTouchEnd"
    @touchcancel="onTouchEnd"
  >
    <!-- Preload hidden images -->
    <div class="preload-pool" aria-hidden="true">
      <img v-for="name in preloadNames" :key="'pre-'+name" :src="getImageUrl(name)" />
    </div>

    <!-- Trash drop zone overlay at bottom -->
    <div
      class="trash-drop-zone"
      :class="{ active: trashReady }"
      :style="{ opacity: trashZoneOpacity }"
    >
      <div class="trash-drop-bg"></div>
      <div class="trash-drop-content">
        <span class="trash-drop-icon">🗑️</span>
        <span v-if="trashReady" class="trash-drop-text">Release to delete</span>
        <span v-else class="trash-drop-text">Keep dragging down</span>
      </div>
    </div>

    <!-- Floating trash icon following finger when past threshold -->
    <div
      v-if="swipeDir === 'v' && deltaY > 40 && trashReady"
      class="trash-float-icon"
      :style="{ top: fingerYinViewer + 'px', left: '50%' }"
    >
      <span>🗑️</span>
    </div>

    <!-- Image stage: container moved by finger drag only, not during commit -->
    <div
      class="image-stage"
      :class="{ 'finger-drag': touchActive, 'spring-back': springBack }"
      :style="imageTransform"
    >
      <!-- During commit: old image slides out -->
      <img
        v-if="committing && commitFromName"
        :src="getImageUrl(commitFromName)"
        class="main-image"
        :class="commitDirection === 'next' ? 'slide-out-left' : 'slide-out-right'"
        alt="preview"
      />

      <!-- During commit: new image slides in -->
      <img
        v-if="incomingImage"
        :key="'in-' + incomingImage.name"
        :src="getImageUrl(incomingImage.name)"
        class="main-image incoming-image"
        :class="incomingImage.side"
        alt="preview"
      />

      <!-- Normal state: current image (hidden during commit) -->
      <img
        v-if="!committing && currentName && !trashing"
        :src="getImageUrl(currentName)"
        class="main-image"
        :class="{
          'trash-out': animTrashing,
          'no-transition': touchActive && swipeDir === 'h'
        }"
        alt="preview"
      />

      <!-- Peek preview during horizontal drag (uses preloaded original) -->
      <img
        v-if="dragPeek"
        :src="getImageUrl(dragPeek.name)"
        class="peek-image"
        :class="dragPeek.side"
        decoding="async"
        alt="preview"
      />
    </div>

    <!-- Trash placeholder during deletion animation -->
    <div v-if="trashing" class="trash-placeholder">
      <span>🗑️</span>
    </div>

    <!-- Skip-N jump buttons -->
    <button
      v-if="allNames.length > 1 && skipCount > 0"
      class="skip-btn skip-prev"
      @click="skipBack"
    >«{{ skipCount }}</button>
    <button
      v-if="allNames.length > 1 && skipCount > 0"
      class="skip-btn skip-next"
      @click="skipForward"
    >{{ skipCount }}»</button>

    <div v-if="!currentName && !trashing" class="no-image">No images found</div>
    <div class="swipe-hint" :class="{ show: hintVisible }">{{ hintText }}</div>

    <!-- Long-press download menu -->
    <div v-if="showDownloadMenu" class="download-overlay" @click.self="showDownloadMenu = false">
      <div class="download-menu">
        <p class="download-menu-title">{{ currentName }}</p>
        <button class="download-menu-btn" @click="doDownload">⬇ Download</button>
        <button class="download-menu-btn cancel" @click="showDownloadMenu = false">Cancel</button>
      </div>
    </div>
  </div>

  <!-- Page indicator -->
  <div class="page-indicator" v-if="allNames.length > 0">
    {{ currentIndex + 1 }} / {{ allNames.length }}
  </div>

  <!-- Bottom Nav -->
  <div class="bottom-nav">
    <button class="nav-btn active" @click="$router.push('/')">
      <span class="icon">🏠</span>
      <span>Home</span>
    </button>
    <button class="nav-btn" @click="$router.push('/trash')">
      <span class="icon">🗑️</span>
      <span>Trash</span>
    </button>
    <button class="nav-btn" @click="$router.push('/settings')">
      <span class="icon">⚙️</span>
      <span>Settings</span>
    </button>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, nextTick } from 'vue'
import { listImageNames, getImageUrl, getThumbUrl, moveToTrash, ensureThumbnails, getConfig } from '../api'

const CACHE_KEY = 'imgpicker-last-index'

// All image names
const allNames = ref([])
const currentIndex = ref(0)
const skipCount = ref(10)
const currentName = computed(() => allNames.value[currentIndex.value] || null)

// Transition animation
const animTrashing = ref(false)
const trashing = ref(false)
const committing = ref(false)
const commitDirection = ref('') // 'next' | 'prev'
const commitFromName = ref(null) // old image during commit
const commitToName = ref(null)   // new image during commit

// Touch state
const touchActive = ref(false)
const touchStartX = ref(0)
const touchStartY = ref(0)
const touchCurrentX = ref(0)
const touchCurrentY = ref(0)
const deltaX = ref(0)
const deltaY = ref(0)
const swipeDir = ref('')       // 'h' | 'v' | ''
const trashReady = ref(false)
const trashThreshold = 150
const springBack = ref(false)

// Long-press state
const showDownloadMenu = ref(false)
let longPressTimer = null
let longPressMoved = false

// Viewer refs
const viewerRef = ref(null)
const thumbListRef = ref(null)

// Hint
const hintVisible = ref(false)
const hintText = ref('')
let hintTimer = null

// ---- Computed: image transform (finger drag only, NOT during commit) ----
const imageTransform = computed(() => {
  if (!touchActive.value || swipeDir.value === '') {
    return { transform: 'translate(0, 0)' }
  }
  if (swipeDir.value === 'h') {
    return { transform: `translateX(${deltaX.value}px)` }
  }
  if (swipeDir.value === 'v' && deltaY.value > 0) {
    return { transform: `translateY(${deltaY.value}px)` }
  }
  return { transform: 'translate(0, 0)' }
})

// ---- Computed: trash zone opacity ----
const trashZoneOpacity = computed(() => {
  if (swipeDir.value !== 'v' || deltaY.value <= 0) return 0
  return Math.min(deltaY.value / trashThreshold, 1)
})

// ---- Computed: finger Y position within viewer ----
const fingerYinViewer = computed(() => {
  if (!viewerRef.value) return 0
  const rect = viewerRef.value.getBoundingClientRect()
  return touchCurrentY.value - rect.top - 30 // offset above finger
})

// ---- Computed: drag peek (non-overlapping, at edge of stage) ----
const dragPeek = computed(() => {
  if (swipeDir.value !== 'h' || Math.abs(deltaX.value) < 15) return null
  if (deltaX.value < 0 && currentIndex.value < allNames.value.length - 1) {
    return { name: allNames.value[currentIndex.value + 1], side: 'right' }
  }
  if (deltaX.value > 0 && currentIndex.value > 0) {
    return { name: allNames.value[currentIndex.value - 1], side: 'left' }
  }
  return null
})

// ---- Computed: incoming image during commit (slides into center) ----
const incomingImage = computed(() => {
  if (!committing.value || !commitToName.value) return null
  const side = commitDirection.value === 'next' ? 'from-right' : 'from-left'
  return { name: commitToName.value, side }
})

// ---- Thumbnail window: 9 items, current ± 4 ----
const thumbWindow = computed(() => {
  const total = allNames.value.length
  if (total === 0) return []
  const half = 4
  let start = currentIndex.value - half
  let end = currentIndex.value + half
  if (start < 0) {
    end = Math.min(total - 1, end - start)
    start = 0
  }
  if (end >= total) {
    start = Math.max(0, start - (end - total + 1))
    end = total - 1
  }
  const result = []
  for (let i = start; i <= end; i++) {
    result.push({ name: allNames.value[i], index: i })
  }
  return result
})

// ---- Preload: current ± 2 ----
const preloadNames = computed(() => {
  const names = []
  const total = allNames.value.length
  if (total === 0) return names
  for (let i = currentIndex.value - 2; i <= currentIndex.value + 2; i++) {
    if (i >= 0 && i < total) names.push(allNames.value[i])
  }
  return names
})

// ---- Preload window for unsolicited prefetch: ±5 for thumbnails ----
const thumbEnsureWindow = computed(() => {
  const names = []
  const total = allNames.value.length
  if (total === 0) return names
  for (let i = currentIndex.value - 5; i <= currentIndex.value + 5; i++) {
    if (i >= 0 && i < total) names.push(allNames.value[i])
  }
  return names
})

// ---- Cache current index to localStorage ----
function saveCache() {
  try {
    localStorage.setItem(CACHE_KEY, currentIndex.value)
  } catch (_) { /* ignore */ }
}

function loadCache() {
  try {
    const v = localStorage.getItem(CACHE_KEY)
    return v != null ? parseInt(v, 10) : null
  } catch (_) { return null }
}

// ---- Load data ----
async function loadData() {
  try {
    const res = await listImageNames()
    allNames.value = res.data.names || []
    // Restore cached position
    const cached = loadCache()
    if (cached != null && cached >= 0 && cached < allNames.value.length) {
      currentIndex.value = cached
    } else if (currentIndex.value >= allNames.value.length) {
      currentIndex.value = Math.max(0, allNames.value.length - 1)
    }
  } catch (e) {
    console.error('Failed to load image names:', e)
    allNames.value = []
  }
}

// ---- Trigger server thumbnail generation for ±5 window ----
function triggerThumbGen() {
  const names = thumbEnsureWindow.value
  if (names.length > 0) {
    ensureThumbnails(names).catch(() => {})
  }
}

// ---- Navigation (thumbnail click) ----
function goTo(idx) {
  if (idx === currentIndex.value || idx < 0 || idx >= allNames.value.length) return
  if (committing.value) return
  const direction = idx > currentIndex.value ? 'next' : 'prev'
  commitSwipe(direction)
}

function skipForward() {
  if (committing.value) return
  const n = Math.min(skipCount.value, allNames.value.length - 1 - currentIndex.value)
  if (n <= 0) return
  const newIdx = currentIndex.value + n
  currentIndex.value = newIdx
  saveCache()
  scrollThumbToActive()
  triggerThumbGen()
}

function skipBack() {
  if (committing.value) return
  const n = Math.min(skipCount.value, currentIndex.value)
  if (n <= 0) return
  const newIdx = currentIndex.value - n
  currentIndex.value = newIdx
  saveCache()
  scrollThumbToActive()
  triggerThumbGen()
}

function scrollThumbToActive() {
  nextTick(() => {
    const list = thumbListRef.value
    if (!list) return
    const active = list.querySelector('.thumb-item.active')
    if (active) active.scrollIntoView({ behavior: 'smooth', block: 'nearest', inline: 'center' })
  })
}

function onAnimEnd() {
  slideDirection.value = ''
}

// ---- Touch handlers ----
function onTouchStart(e) {
  const t = e.touches[0]
  touchActive.value = true
  touchStartX.value = t.clientX
  touchStartY.value = t.clientY
  touchCurrentX.value = t.clientX
  touchCurrentY.value = t.clientY
  deltaX.value = 0
  deltaY.value = 0
  swipeDir.value = ''
  trashReady.value = false
  springBack.value = false

  // Start long-press timer
  longPressMoved = false
  clearTimeout(longPressTimer)
  if (currentName.value && !committing.value) {
    longPressTimer = setTimeout(() => {
      if (!longPressMoved && touchActive.value) {
        showDownloadMenu.value = true
        touchActive.value = false
        springBack.value = false
      }
    }, 600)
  }
}

function onTouchMove(e) {
  if (!touchActive.value) return
  e.preventDefault()

  const t = e.touches[0]
  touchCurrentX.value = t.clientX
  touchCurrentY.value = t.clientY

  const dx = t.clientX - touchStartX.value
  const dy = t.clientY - touchStartY.value

  // Cancel long-press if moved more than 10px
  if (Math.abs(dx) > 10 || Math.abs(dy) > 10) {
    longPressMoved = true
    clearTimeout(longPressTimer)
  }

  // Determine primary direction after sufficient movement
  if (!swipeDir.value && (Math.abs(dx) > 8 || Math.abs(dy) > 8)) {
    swipeDir.value = Math.abs(dx) >= Math.abs(dy) ? 'h' : 'v'
  }

  if (swipeDir.value === 'h') {
    deltaX.value = dx
    deltaY.value = 0
    trashReady.value = false
  } else if (swipeDir.value === 'v') {
    deltaX.value = 0
    if (dy > 0) {
      deltaY.value = dy
      trashReady.value = dy > trashThreshold
    } else {
      deltaY.value = 0
      trashReady.value = false
    }
  }
}

function onTouchEnd(e) {
  if (!touchActive.value) return

  const dx = deltaX.value
  const dy = deltaY.value

  if (swipeDir.value === 'h' && Math.abs(dx) > 50) {
    // Horizontal swipe → commit with animation from current position
    touchActive.value = false
    trashReady.value = false
    swipeDir.value = ''
    if (dx < 0 && currentIndex.value < allNames.value.length - 1) {
      commitSwipe('next')
    } else if (dx > 0 && currentIndex.value > 0) {
      commitSwipe('prev')
    } else {
      springBackToCenter()
    }
  } else if (swipeDir.value === 'v' && trashReady.value && currentName.value) {
    touchActive.value = false
    trashReady.value = false
    swipeDir.value = ''
    handleMoveToTrash()
  } else {
    springBackToCenter()
  }
}

function springBackToCenter() {
  springBack.value = true
  touchActive.value = false
  trashReady.value = false
  swipeDir.value = ''
  setTimeout(() => {
    deltaX.value = 0
    deltaY.value = 0
    springBack.value = false
  }, 30)
}

function commitSwipe(direction) {
  const oldIdx = currentIndex.value
  const newIdx = direction === 'next'
    ? Math.min(oldIdx + 1, allNames.value.length - 1)
    : Math.max(oldIdx - 1, 0)

  if (oldIdx === newIdx) return // boundary check

  // Lock image names BEFORE enabling commit rendering
  commitFromName.value = allNames.value[oldIdx]
  commitToName.value = allNames.value[newIdx]
  commitDirection.value = direction
  committing.value = true

  touchActive.value = false
  springBack.value = false
  showHint(direction === 'next' ? 'Next →' : '← Previous')

  // Images animate individually via CSS (280ms animation + buffer)
  setTimeout(() => {
    // Update index first — this changes currentName
    currentIndex.value = newIdx
    saveCache()
    // Clear commit state — removes commit images, shows normal image
    committing.value = false
    commitFromName.value = null
    commitToName.value = null
    commitDirection.value = ''
    deltaX.value = 0
    deltaY.value = 0
    scrollThumbToActive()
    // Trigger server thumbnail generation for new ±5 window
    triggerThumbGen()
  }, 300)
}

// ---- Trash ----
async function handleMoveToTrash() {
  if (!currentName.value || animTrashing.value) return
  const name = currentName.value
  animTrashing.value = true
  trashing.value = true

  await new Promise(r => setTimeout(r, 400))

  try {
    await moveToTrash(name)
    animTrashing.value = false
    showHint('Moved to trash ✓')
    await loadData()
    if (allNames.value.length > 0 && currentIndex.value >= allNames.value.length) {
      currentIndex.value = allNames.value.length - 1
    }
    trashing.value = false
  } catch (e) {
    console.error('Failed to move to trash:', e)
    animTrashing.value = false
    trashing.value = false
    showHint('Failed to delete')
  }
}

function showHint(text) {
  hintText.value = text
  hintVisible.value = true
  clearTimeout(hintTimer)
  hintTimer = setTimeout(() => { hintVisible.value = false }, 1500)
}

function doDownload() {
  if (!currentName.value) return
  const a = document.createElement('a')
  a.href = getImageUrl(currentName.value)
  a.download = currentName.value
  document.body.appendChild(a)
  a.click()
  document.body.removeChild(a)
  showDownloadMenu.value = false
  showHint('Downloading... ⬇')
}

onMounted(async () => {
  await loadData()
  triggerThumbGen()
  // Load skip count from config
  getConfig().then(r => {
    skipCount.value = r.data.skipCount || 10
  }).catch(() => {})
})
</script>

