<template>
  <div class="attendee-picker">
    <div class="picker-head">
      <span>Attendees</span>
      <small>Search by name, email, phone, or role</small>
    </div>

    <label class="search-field">
      <i class="ti ti-search"></i>
      <input
        v-model="search"
        type="search"
        placeholder="Search contacts…"
        @focus="showResults = true"
      />
    </label>

    <div v-if="showResults && search.trim()" class="search-results">
      <button
        v-for="c in filteredContacts"
        :key="c.id"
        type="button"
        class="result-row"
        @click="addAttendee(c)"
      >
        <span class="result-name">{{ c.name }}</span>
        <span class="result-meta">
          <span v-if="c.role" class="role-tag">{{ c.role }}</span>
          <span class="priority-badge" :class="`p${c.priority}`">P{{ c.priority }}</span>
          <span v-if="c.relationship" class="rel-tag">{{ relationshipLabel(c.relationship) }}</span>
          <span v-if="c.email" class="muted">{{ c.email }}</span>
          <span v-if="displayPhone(c)" class="muted">{{ displayPhone(c) }}</span>
        </span>
      </button>
      <div v-if="filteredContacts.length === 0" class="empty-results">No contacts match your search.</div>
    </div>

    <div v-if="modelValue.length" class="selected-list">
      <div v-for="(attendee, index) in modelValue" :key="attendee.contactId" class="selected-row">
        <div class="selected-info">
          <strong>{{ contactLabel(attendee.contactId) }}</strong>
          <span v-if="contactRole(attendee.contactId)" class="muted">{{ contactRole(attendee.contactId) }}</span>
        </div>
        <label class="priority-field">
          <span>Priority</span>
          <select :value="attendee.priority" @change="updatePriority(index, $event.target.value)">
            <option v-for="p in PRIORITY_OPTIONS" :key="p.value" :value="p.value">{{ p.label }}</option>
          </select>
        </label>
        <button type="button" class="btn-icon danger" title="Remove attendee" @click="removeAttendee(index)">
          <i class="ti ti-x"></i>
        </button>
      </div>
    </div>
    <p v-else class="hint">No attendees added yet.</p>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { contactHaystack, displayPhone, PRIORITY_OPTIONS, relationshipLabel } from '@/utils/contactLabels'

const props = defineProps({
  modelValue: { type: Array, default: () => [] },
  contacts: { type: Array, default: () => [] }
})

const emit = defineEmits(['update:modelValue'])

const search = ref('')
const showResults = ref(false)

const contactsById = computed(() => {
  const map = new Map()
  for (const contact of props.contacts) map.set(contact.id, contact)
  return map
})

const selectedIds = computed(() => new Set(props.modelValue.map(a => a.contactId)))

const filteredContacts = computed(() => {
  const q = search.value.trim().toLowerCase()
  if (!q) return []
  return props.contacts
    .filter(c => !selectedIds.value.has(c.id))
    .filter(c => contactHaystack(c).includes(q))
    .slice(0, 12)
})

function contactLabel(contactId) {
  return contactsById.value.get(contactId)?.name || `Contact #${contactId}`
}

function contactRole(contactId) {
  return contactsById.value.get(contactId)?.role || ''
}

function addAttendee(contact) {
  const next = [
    ...props.modelValue,
    { contactId: contact.id, priority: contact.priority || 3 }
  ]
  emit('update:modelValue', next)
  search.value = ''
  showResults.value = false
}

function removeAttendee(index) {
  const next = props.modelValue.filter((_, i) => i !== index)
  emit('update:modelValue', next)
}

function updatePriority(index, value) {
  const next = props.modelValue.map((attendee, i) =>
    i === index ? { ...attendee, priority: Number(value) } : attendee
  )
  emit('update:modelValue', next)
}
</script>

<style scoped>
.attendee-picker { display: flex; flex-direction: column; gap: 0.55rem; margin-bottom: 0.75rem; }
.picker-head { display: flex; flex-direction: column; gap: 0.15rem; font-size: 0.85rem; }
.picker-head small { color: var(--muted); font-size: 0.75rem; }

.search-field {
  display: flex; align-items: center; gap: 0.5rem;
  padding: 0.45rem 0.65rem; border: 1px solid var(--border); border-radius: 8px; background: var(--bg);
}
.search-field i { color: var(--muted); }
.search-field input { flex: 1; border: none; background: transparent; font-family: inherit; font-size: 0.875rem; outline: none; }

.search-results {
  border: 1px solid var(--border);
  border-radius: 8px;
  max-height: 220px;
  overflow-y: auto;
  background: #fff;
}
.result-row {
  width: 100%;
  text-align: left;
  border: none;
  border-bottom: 1px solid var(--border);
  background: #fff;
  padding: 0.55rem 0.65rem;
  cursor: pointer;
  font-family: inherit;
}
.result-row:hover { background: #f8fafc; }
.result-name { display: block; font-weight: 600; font-size: 0.85rem; }
.result-meta { display: flex; flex-wrap: wrap; gap: 0.35rem; margin-top: 0.2rem; font-size: 0.75rem; color: var(--muted); }

.selected-list { display: flex; flex-direction: column; gap: 0.45rem; }
.selected-row {
  display: grid;
  grid-template-columns: 1fr auto auto;
  gap: 0.5rem;
  align-items: center;
  padding: 0.55rem 0.65rem;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: var(--bg);
}
.selected-info { display: flex; flex-direction: column; gap: 0.1rem; min-width: 0; }
.selected-info strong { font-size: 0.85rem; }
.muted { color: var(--muted); font-size: 0.75rem; }
.priority-field { display: flex; flex-direction: column; gap: 0.2rem; font-size: 0.7rem; color: var(--muted); }
.priority-field select { padding: 0.35rem 0.45rem; border: 1px solid var(--border); border-radius: 8px; font-family: inherit; font-size: 0.8rem; min-width: 150px; }

.priority-badge { padding: 0.1rem 0.4rem; border-radius: 999px; font-weight: 700; font-size: 0.68rem; }
.priority-badge.p1 { background: #fecaca; color: #991b1b; }
.priority-badge.p2 { background: #fed7aa; color: #9a3412; }
.priority-badge.p3 { background: #dbeafe; color: #1e40af; }
.priority-badge.p4 { background: #e5e7eb; color: #374151; }
.priority-badge.p5 { background: #e9d5ff; color: #6b21a8; }
.priority-badge.p6 { background: #ccfbf1; color: #0f766e; }
.role-tag { font-weight: 600; color: var(--text); }
.rel-tag { color: #6b21a8; background: #f3e8ff; padding: 0.05rem 0.35rem; border-radius: 999px; }

.btn-icon { background: none; border: none; cursor: pointer; padding: 0.25rem; color: var(--muted); }
.btn-icon.danger:hover { color: #dc2626; }
.empty-results, .hint { font-size: 0.8rem; color: var(--muted); margin: 0; }
</style>
