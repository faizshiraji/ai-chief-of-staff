<template>
  <div class="search-wrap" :class="{ 'search-expanded': expanded }">
    <label class="search-field">
      <i class="ti ti-search"></i>
      <input
        ref="inputRef"
        v-model="query"
        type="search"
        :placeholder="expanded ? 'Search messages, notes, tasks…' : 'Search…'"
        @focus="onFocus"
        @blur="onBlur"
        @keydown.escape="close"
        @keydown.enter.prevent="runSearch"
      />
    </label>

    <div v-if="showResults && (query.trim() || results.length)" class="search-dropdown">
      <div v-if="loading" class="search-status">Searching…</div>
      <div v-else-if="!query.trim()" class="search-status">Type to search across everything</div>
      <div v-else-if="results.length === 0" class="search-status">No results for "{{ query }}"</div>
      <button
        v-for="hit in results"
        :key="`${hit.type}-${hit.id}`"
        class="search-hit"
        @mousedown.prevent
        @click="openHit(hit)"
      >
        <span class="hit-type">{{ typeLabel(hit.type) }}</span>
        <span class="hit-title">{{ hit.title }}</span>
        <span v-if="hit.snippet" class="hit-snippet">{{ hit.snippet }}</span>
      </button>
    </div>
  </div>
</template>

<script setup>
import { ref, watch, onMounted, onUnmounted, nextTick } from 'vue'
import { useRouter } from 'vue-router'
import api from '@/api/client'

const router = useRouter()
const query = ref('')
const results = ref([])
const loading = ref(false)
const showResults = ref(false)
const expanded = ref(false)
const inputRef = ref(null)
let debounceTimer = null
let blurTimer = null

watch(query, (q) => {
  clearTimeout(debounceTimer)
  if (!q.trim()) {
    results.value = []
    return
  }
  debounceTimer = setTimeout(() => runSearch(), 300)
})

onMounted(() => document.addEventListener('click', onDocClick))
onUnmounted(() => {
  document.removeEventListener('click', onDocClick)
  clearTimeout(debounceTimer)
  clearTimeout(blurTimer)
})

function onDocClick(e) {
  if (!e.target.closest('.search-wrap')) showResults.value = false
}

async function runSearch() {
  const q = query.value.trim()
  if (!q) return
  loading.value = true
  showResults.value = true
  try {
    const res = await api.get('/api/search', { params: { q, limit: 30 } })
    results.value = res.data.results || []
  } catch {
    results.value = []
  } finally {
    loading.value = false
  }
}

function openHit(hit) {
  close()
  if (hit.route) router.push(hit.route)
}

function onFocus() {
  expanded.value = true
  showResults.value = true
}

function onBlur() {
  blurTimer = setTimeout(() => {
    if (!showResults.value && !query.value.trim()) {
      expanded.value = false
    }
  }, 200)
}

function close() {
  showResults.value = false
  expanded.value = false
  query.value = ''
  results.value = []
  nextTick(() => inputRef.value?.blur())
}

function typeLabel(type) {
  const map = {
    NOTE: 'Note',
    TASK: 'Task',
    CALENDAR: 'Calendar',
    CONTACT: 'Contact',
    MESSAGE_EMAIL: 'Email',
    MESSAGE_WHATSAPP: 'WhatsApp'
  }
  return map[type] || type
}
</script>

<style scoped>
.search-wrap {
  position: relative;
  min-width: 260px;
  max-width: 100%;
}

.search-field {
  display: flex;
  align-items: center;
  gap: 0.4rem;
  background: var(--bg);
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 0.35rem 0.65rem;
  min-height: 2.25rem;
}
.search-field input {
  border: none;
  background: transparent;
  outline: none;
  width: 100%;
  font-size: 0.85rem;
  font-family: inherit;
}
.search-dropdown {
  position: absolute;
  top: calc(100% + 0.35rem);
  left: 0;
  right: 0;
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: 8px;
  box-shadow: 0 12px 24px rgba(0,0,0,0.1);
  max-height: 360px;
  overflow-y: auto;
  z-index: 50;
}
.search-status {
  padding: 0.75rem;
  font-size: 0.8rem;
  color: var(--muted);
}
.search-hit {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  width: 100%;
  text-align: left;
  background: transparent;
  border: none;
  border-bottom: 1px solid var(--border);
  padding: 0.6rem 0.75rem;
  cursor: pointer;
}
.search-hit:hover { background: var(--bg); }
.search-hit:last-child { border-bottom: none; }
.hit-type {
  font-size: 0.65rem;
  font-weight: 700;
  text-transform: uppercase;
  color: var(--muted);
}
.hit-title { font-size: 0.85rem; font-weight: 600; }
.hit-snippet {
  font-size: 0.75rem;
  color: var(--muted);
  margin-top: 0.15rem;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 100%;
}

@media (max-width: 768px) {
  .search-wrap {
    min-width: 0;
    width: 2.5rem;
    flex: 0 0 2.5rem;
  }

  .search-wrap:not(.search-expanded) .search-field {
    width: 2.5rem;
    height: 2.5rem;
    min-height: 2.5rem;
    padding: 0;
    justify-content: center;
    border-radius: 10px;
    cursor: pointer;
  }

  .search-wrap:not(.search-expanded) .search-field input {
    position: absolute;
    width: 1px;
    height: 1px;
    padding: 0;
    margin: -1px;
    overflow: hidden;
    clip: rect(0, 0, 0, 0);
    border: 0;
    opacity: 0;
  }

  .search-wrap:not(.search-expanded) .search-field i {
    margin: 0;
    font-size: 1.15rem;
    pointer-events: none;
  }

  .search-wrap.search-expanded {
    position: fixed;
    left: 0.75rem;
    right: 0.75rem;
    top: calc(0.5rem + env(safe-area-inset-top, 0px));
    z-index: 60;
    width: auto;
    max-width: none;
    flex: none;
  }

  .search-wrap.search-expanded .search-field {
    width: 100%;
    height: auto;
    min-height: 2.5rem;
    padding: 0.35rem 0.65rem;
    cursor: text;
  }

  .search-wrap.search-expanded .search-field input {
    position: static;
    width: 100%;
    height: auto;
    margin: 0;
    clip: auto;
    opacity: 1;
    font-size: 1rem;
  }

  .search-wrap.search-expanded .search-dropdown {
    position: fixed;
    left: 0.75rem;
    right: 0.75rem;
    top: calc(3.25rem + env(safe-area-inset-top, 0px));
    max-height: 60dvh;
    z-index: 70;
  }
}
</style>
