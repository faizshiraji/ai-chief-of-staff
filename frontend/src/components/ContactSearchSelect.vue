<template>
  <div class="contact-search-select" ref="rootRef">
    <label v-if="label" class="field-label">
      <span>{{ label }}</span>
    </label>

    <div v-if="selectedContact" class="selected-box">
      <div class="selected-main">
        <strong>{{ selectedContact.name }}</strong>
        <span v-if="selectedContact.role" class="role">{{ selectedContact.role }}</span>
      </div>
      <span class="selected-meta">
        <span class="priority-badge" :class="`p${selectedContact.priority}`">P{{ selectedContact.priority }}</span>
        <span v-if="selectedContact.relationship" class="rel">{{ relationshipLabel(selectedContact.relationship) }}</span>
      </span>
      <button type="button" class="btn-clear-sel" title="Clear" @click="clearSelection">
        <i class="ti ti-x"></i>
      </button>
    </div>

    <template v-else>
      <label class="search-field">
        <i class="ti ti-search"></i>
        <input
          v-model="search"
          type="search"
          :placeholder="placeholder"
          :required="required && modelValue == null"
          @focus="open = true"
          @input="open = true"
        />
      </label>
      <div v-if="open && (search.trim() || showAllOnFocus)" class="search-results">
        <button
          v-for="c in filteredContacts"
          :key="c.id"
          type="button"
          class="result-row"
          @click="selectContact(c)"
        >
          <span class="result-name">{{ c.name }}</span>
          <span class="result-meta">
            <span v-if="c.role" class="role-tag">{{ c.role }}</span>
            <span class="priority-badge" :class="`p${c.priority}`">P{{ c.priority }}</span>
            <span v-if="c.relationship" class="rel-tag">{{ relationshipLabel(c.relationship) }}</span>
            <span v-if="c.email" class="muted">{{ c.email }}</span>
          </span>
        </button>
        <div v-if="filteredContacts.length === 0" class="empty-results">No contacts match your search.</div>
      </div>
      <p v-if="allowNone && !required" class="hint">
        <button type="button" class="link-btn" @click="selectNone">{{ noneLabel }}</button>
      </p>
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { contactHaystack, relationshipLabel } from '@/utils/contactLabels'

const props = defineProps({
  modelValue: { type: [Number, String, null], default: null },
  contacts: { type: Array, default: () => [] },
  label: { type: String, default: '' },
  placeholder: { type: String, default: 'Search name, role, email, phone…' },
  allowNone: { type: Boolean, default: true },
  required: { type: Boolean, default: false },
  showAllOnFocus: { type: Boolean, default: false },
  maxResults: { type: Number, default: 15 },
  noneLabel: { type: String, default: 'Leave unassigned' }
})

const emit = defineEmits(['update:modelValue'])

const search = ref('')
const open = ref(false)
const rootRef = ref(null)

const normalizedValue = computed(() => {
  if (props.modelValue == null || props.modelValue === '') return null
  return Number(props.modelValue)
})

const contactsById = computed(() => {
  const map = new Map()
  for (const c of props.contacts) map.set(c.id, c)
  return map
})

const selectedContact = computed(() => {
  const id = normalizedValue.value
  if (id == null) return null
  return contactsById.value.get(id) || null
})

const filteredContacts = computed(() => {
  const q = search.value.trim().toLowerCase()
  let list = [...props.contacts].sort((a, b) => (a.name || '').localeCompare(b.name || ''))
  if (q) {
    list = list.filter(c => contactHaystack(c).includes(q))
  } else if (!props.showAllOnFocus) {
    return list.slice(0, props.maxResults)
  }
  return list.slice(0, props.maxResults)
})

function selectContact(contact) {
  emit('update:modelValue', contact.id)
  search.value = ''
  open.value = false
}

function selectNone() {
  emit('update:modelValue', null)
  search.value = ''
  open.value = false
}

function clearSelection() {
  emit('update:modelValue', null)
  search.value = ''
  open.value = false
}

function onDocumentClick(e) {
  if (!rootRef.value?.contains(e.target)) open.value = false
}

watch(normalizedValue, (id) => {
  if (id == null) search.value = ''
})

onMounted(() => document.addEventListener('click', onDocumentClick))
onUnmounted(() => document.removeEventListener('click', onDocumentClick))
</script>

<style scoped>
.contact-search-select { position: relative; display: flex; flex-direction: column; gap: 0.35rem; }
.field-label { display: flex; flex-direction: column; gap: 0.25rem; font-size: 0.85rem; }

.search-field {
  display: flex; align-items: center; gap: 0.5rem;
  padding: 0.45rem 0.65rem; border: 1px solid var(--border); border-radius: 8px; background: var(--bg);
}
.search-field i { color: var(--muted); }
.search-field input { flex: 1; border: none; background: transparent; font-family: inherit; font-size: 0.875rem; outline: none; }

.search-results {
  position: absolute;
  left: 0; right: 0; top: 100%; z-index: 50; margin-top: 0.25rem;
  border: 1px solid var(--border); border-radius: 8px; max-height: 240px;
  overflow-y: auto; background: #fff; box-shadow: 0 8px 24px rgba(0,0,0,0.08);
}
.result-row {
  width: 100%; text-align: left; border: none; border-bottom: 1px solid var(--border);
  background: #fff; padding: 0.55rem 0.65rem; cursor: pointer; font-family: inherit;
}
.result-row:hover { background: #f8fafc; }
.result-name { display: block; font-weight: 600; font-size: 0.85rem; }
.result-meta { display: flex; flex-wrap: wrap; gap: 0.35rem; margin-top: 0.2rem; font-size: 0.75rem; align-items: center; }
.role-tag { font-weight: 600; color: var(--text); }
.rel-tag { color: #6b21a8; background: #f3e8ff; padding: 0.05rem 0.35rem; border-radius: 999px; }
.muted { color: var(--muted); }

.selected-box {
  display: grid; grid-template-columns: 1fr auto; gap: 0.35rem 0.5rem; align-items: center;
  padding: 0.55rem 0.65rem; border: 1px solid var(--border); border-radius: 8px; background: var(--bg);
}
.selected-main { display: flex; flex-direction: column; gap: 0.1rem; min-width: 0; }
.selected-main strong { font-size: 0.88rem; }
.role { font-size: 0.78rem; color: var(--muted); }
.selected-meta { grid-column: 1; display: flex; gap: 0.35rem; flex-wrap: wrap; align-items: center; }
.rel { font-size: 0.72rem; color: #6b21a8; }
.btn-clear-sel {
  grid-row: 1 / span 2; grid-column: 2;
  background: none; border: none; cursor: pointer; color: var(--muted); padding: 0.2rem;
}
.btn-clear-sel:hover { color: #dc2626; }

.priority-badge { padding: 0.1rem 0.4rem; border-radius: 999px; font-weight: 700; font-size: 0.68rem; }
.priority-badge.p1 { background: #fecaca; color: #991b1b; }
.priority-badge.p2 { background: #fed7aa; color: #9a3412; }
.priority-badge.p3 { background: #dbeafe; color: #1e40af; }
.priority-badge.p4 { background: #e5e7eb; color: #374151; }
.priority-badge.p5 { background: #e9d5ff; color: #6b21a8; }
.priority-badge.p6 { background: #ccfbf1; color: #0f766e; }

.empty-results, .hint { font-size: 0.8rem; color: var(--muted); margin: 0; }
.link-btn { background: none; border: none; color: var(--accent); cursor: pointer; font-family: inherit; font-size: 0.8rem; padding: 0; }
.link-btn:hover { text-decoration: underline; }
</style>
