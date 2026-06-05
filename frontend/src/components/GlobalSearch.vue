<template>
  <div class="search-wrap">
    <label class="search-field">
      <i class="ti ti-search"></i>
      <input
        v-model="query"
        type="search"
        placeholder="Search messages, notes, tasks…"
        @focus="showResults = true"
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
import { ref, watch, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import api from '@/api/client'

const router = useRouter()
const query = ref('')
const results = ref([])
const loading = ref(false)
const showResults = ref(false)
let debounceTimer = null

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

function close() {
  showResults.value = false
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
.search-wrap { position: relative; min-width: 260px; }
.search-field {
  display: flex;
  align-items: center;
  gap: 0.4rem;
  background: var(--bg);
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 0.35rem 0.65rem;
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
</style>
