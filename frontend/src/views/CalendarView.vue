<template>
  <div class="calendar-view">
    <div class="toolbar">
      <p class="intro">Add meetings, reminders, and tasks manually. View all calendar details in month and list views.</p>
      <button class="btn-primary" @click="openCreate()">
        <i class="ti ti-plus"></i> Add event
      </button>
    </div>

    <div class="filters-bar">
      <div class="filters-row">
        <label class="search-field">
          <i class="ti ti-search"></i>
          <input v-model="search" type="search" placeholder="Search title, location, description…" />
        </label>
        <label class="filter-field">
          <span>Type</span>
          <select v-model="typeFilter">
            <option value="all">All types</option>
            <option v-for="t in eventTypes" :key="t" :value="t">{{ t }}</option>
          </select>
        </label>
        <button v-if="hasFilters" type="button" class="btn-clear" @click="clearFilters">
          <i class="ti ti-filter-off"></i> Clear
        </button>
      </div>
    </div>

    <div class="calendar-layout">
      <section class="month-panel">
        <div class="month-header">
          <button class="btn-page" @click="prevMonth"><i class="ti ti-chevron-left"></i></button>
          <h2>{{ monthLabel }}</h2>
          <button class="btn-page" @click="nextMonth"><i class="ti ti-chevron-right"></i></button>
          <button class="btn-outline today-btn" @click="goToday">Today</button>
        </div>

        <div v-if="loading" class="loading">Loading calendar…</div>

        <div v-else class="month-grid">
          <div v-for="day in weekDays" :key="day" class="weekday">{{ day }}</div>
          <button
            v-for="cell in monthCells"
            :key="cell.key"
            type="button"
            class="day-cell"
            :class="{
              muted: !cell.inMonth,
              today: cell.isToday,
              selected: selectedDate === cell.dateKey
            }"
            @click="selectDate(cell.dateKey)"
          >
            <span class="day-num">{{ cell.day }}</span>
            <div class="day-events">
              <span
                v-for="ev in eventsForDate(cell.dateKey).slice(0, 3)"
                :key="ev.id"
                class="day-dot"
                :class="`type-${(ev.eventType || 'OTHER').toLowerCase()}`"
                :title="ev.title"
              ></span>
              <span v-if="eventsForDate(cell.dateKey).length > 3" class="more-count">
                +{{ eventsForDate(cell.dateKey).length - 3 }}
              </span>
            </div>
          </button>
        </div>
      </section>

      <section class="details-panel">
        <div class="details-header">
          <h3>{{ selectedDateLabel }}</h3>
          <span class="count-pill">{{ selectedDateEvents.length }} event(s)</span>
        </div>

        <div v-if="selectedEvent" class="event-detail-card">
          <div class="detail-head">
            <span class="type-badge" :class="`type-${(selectedEvent.eventType || 'OTHER').toLowerCase()}`">
              {{ selectedEvent.eventType || 'OTHER' }}
            </span>
            <div class="detail-actions">
              <button class="btn-icon" title="Edit" @click="openEdit(selectedEvent)"><i class="ti ti-edit"></i></button>
              <button class="btn-icon danger" title="Delete" @click="removeEvent(selectedEvent.id)"><i class="ti ti-trash"></i></button>
            </div>
          </div>
          <h4>{{ selectedEvent.title }}</h4>
          <dl class="detail-list">
            <div><dt>Start</dt><dd>{{ formatDateTime(selectedEvent.startAt, selectedEvent.allDay) }}</dd></div>
            <div v-if="selectedEvent.endAt"><dt>End</dt><dd>{{ formatDateTime(selectedEvent.endAt, selectedEvent.allDay) }}</dd></div>
            <div v-if="selectedEvent.location"><dt>Location</dt><dd>{{ selectedEvent.location }}</dd></div>
            <div v-if="selectedEvent.contactId"><dt>Contact</dt><dd>{{ contactName(selectedEvent.contactId) }}</dd></div>
            <div v-if="selectedEvent.reminderMinutes"><dt>Reminder</dt><dd>{{ selectedEvent.reminderMinutes }} min before</dd></div>
            <div v-if="selectedEvent.description"><dt>Description</dt><dd class="pre">{{ selectedEvent.description }}</dd></div>
            <div><dt>Created</dt><dd>{{ formatDateTime(selectedEvent.createdAt) }}</dd></div>
            <div><dt>Updated</dt><dd>{{ formatDateTime(selectedEvent.updatedAt) }}</dd></div>
          </dl>
        </div>

        <div class="events-list">
          <div
            v-for="ev in selectedDateEvents"
            :key="ev.id"
            class="event-row"
            :class="{ active: selectedEvent?.id === ev.id }"
            @click="selectedEvent = ev"
          >
            <div class="event-time">{{ formatTimeRange(ev) }}</div>
            <div class="event-info">
              <div class="event-title">{{ ev.title }}</div>
              <div class="event-sub">
                <span class="type-badge small" :class="`type-${(ev.eventType || 'OTHER').toLowerCase()}`">{{ ev.eventType }}</span>
                <span v-if="ev.location">{{ ev.location }}</span>
              </div>
            </div>
          </div>
          <div v-if="!loading && selectedDateEvents.length === 0" class="empty">No events on this day.</div>
        </div>

        <div class="all-events-section">
          <h3>All events this month ({{ filteredEvents.length }})</h3>
          <table class="events-table">
            <thead>
              <tr>
                <th>SL</th>
                <th>Date</th>
                <th>Time</th>
                <th>Title</th>
                <th>Type</th>
                <th>Location</th>
                <th>Contact</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="(ev, index) in paginatedMonthEvents"
                :key="ev.id"
                :class="{ active: selectedEvent?.id === ev.id }"
                @click="selectEventFromTable(ev)"
              >
                <td>{{ monthEventSerial(index) }}</td>
                <td>{{ formatDate(ev.startAt) }}</td>
                <td>{{ formatTimeRange(ev) }}</td>
                <td>{{ ev.title }}</td>
                <td><span class="type-badge small" :class="`type-${(ev.eventType || 'OTHER').toLowerCase()}`">{{ ev.eventType }}</span></td>
                <td>{{ ev.location || '—' }}</td>
                <td>{{ ev.contactId ? contactName(ev.contactId) : '—' }}</td>
                <td class="actions">
                  <button class="btn-icon" @click.stop="openEdit(ev)"><i class="ti ti-edit"></i></button>
                  <button class="btn-icon danger" @click.stop="removeEvent(ev.id)"><i class="ti ti-trash"></i></button>
                </td>
              </tr>
            </tbody>
          </table>
          <div v-if="filteredEvents.length === 0" class="empty">No events this month.</div>

          <div v-if="filteredEvents.length > 0" class="pagination-bar">
            <div class="pagination-info">{{ monthRangeStart }}–{{ monthRangeEnd }} of {{ filteredEvents.length }}</div>
            <div class="pagination-controls">
              <label class="page-size-field">
                <span>Per page</span>
                <select v-model.number="pageSize">
                  <option :value="10">10</option>
                  <option :value="25">25</option>
                  <option :value="50">50</option>
                </select>
              </label>
              <button class="btn-page" :disabled="page <= 1" @click="page--"><i class="ti ti-chevron-left"></i></button>
              <button
                v-for="p in visiblePages"
                :key="p"
                class="btn-page"
                :class="{ active: p === page }"
                @click="page = p"
              >{{ p }}</button>
              <button class="btn-page" :disabled="page >= totalPages" @click="page++"><i class="ti ti-chevron-right"></i></button>
            </div>
          </div>
        </div>
      </section>
    </div>

    <div v-if="showModal" class="modal-backdrop" @click.self="showModal = false">
      <div class="modal">
        <h2>{{ editingId ? 'Edit event' : 'New event' }}</h2>
        <form @submit.prevent="saveEvent">
          <label><span>Title *</span><input v-model="form.title" required placeholder="Client meeting" /></label>
          <label>
            <span>Type</span>
            <select v-model="form.eventType">
              <option v-for="t in eventTypes" :key="t" :value="t">{{ t }}</option>
            </select>
          </label>
          <label class="checkbox-row">
            <input v-model="form.allDay" type="checkbox" />
            <span>All day</span>
          </label>
          <label><span>Start *</span><input v-model="form.startAt" :type="form.allDay ? 'date' : 'datetime-local'" required /></label>
          <label><span>End</span><input v-model="form.endAt" :type="form.allDay ? 'date' : 'datetime-local'" /></label>
          <label><span>Location</span><input v-model="form.location" placeholder="Office / Zoom link" /></label>
          <label>
            <span>Contact (optional)</span>
            <select v-model="form.contactId">
              <option :value="null">None</option>
              <option v-for="c in sortedContacts" :key="c.id" :value="c.id">{{ c.name }}</option>
            </select>
          </label>
          <label><span>Reminder (minutes before)</span><input v-model.number="form.reminderMinutes" type="number" min="0" placeholder="30" /></label>
          <label><span>Description</span><textarea v-model="form.description" rows="4" placeholder="Agenda, discussion points, action items…"></textarea></label>
          <div class="modal-actions">
            <button type="button" class="btn-outline" @click="showModal = false">Cancel</button>
            <button type="submit" class="btn-primary">Save</button>
          </div>
        </form>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import api from '@/api/client'
import { useAssistantStore } from '@/stores/assistantStore'

const store = useAssistantStore()
const eventTypes = ['MEETING', 'REMINDER', 'TASK', 'PERSONAL', 'OTHER']
const weekDays = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat']

const loading = ref(false)
const events = ref([])
const currentMonth = ref(new Date())
const selectedDate = ref(toDateKey(new Date()))
const selectedEvent = ref(null)
const showModal = ref(false)
const editingId = ref(null)

const search = ref('')
const typeFilter = ref('all')
const page = ref(1)
const pageSize = ref(10)

const form = reactive({
  title: '',
  description: '',
  location: '',
  startAt: '',
  endAt: '',
  allDay: false,
  eventType: 'MEETING',
  contactId: null,
  reminderMinutes: null
})

const sortedContacts = computed(() =>
  [...store.contacts].sort((a, b) => (a.name || '').localeCompare(b.name || ''))
)

const monthLabel = computed(() =>
  currentMonth.value.toLocaleString(undefined, { month: 'long', year: 'numeric' })
)

const monthRange = computed(() => {
  const y = currentMonth.value.getFullYear()
  const m = currentMonth.value.getMonth()
  const from = new Date(y, m, 1)
  const to = new Date(y, m + 1, 0)
  return { from: toDateKey(from), to: toDateKey(to) }
})

const hasFilters = computed(() => search.value.trim() !== '' || typeFilter.value !== 'all')

const filteredEvents = computed(() => {
  const q = search.value.trim().toLowerCase()
  return events.value.filter(ev => {
    if (typeFilter.value !== 'all' && ev.eventType !== typeFilter.value) return false
    if (!q) return true
    const hay = [ev.title, ev.description, ev.location, ev.eventType]
      .filter(Boolean)
      .join(' ')
      .toLowerCase()
    return hay.includes(q)
  })
})

const monthCells = computed(() => {
  const y = currentMonth.value.getFullYear()
  const m = currentMonth.value.getMonth()
  const first = new Date(y, m, 1)
  const startOffset = first.getDay()
  const daysInMonth = new Date(y, m + 1, 0).getDate()
  const cells = []
  const todayKey = toDateKey(new Date())

  for (let i = 0; i < startOffset; i++) {
    const d = new Date(y, m, -startOffset + i + 1)
    cells.push({ key: `p-${i}`, day: d.getDate(), dateKey: toDateKey(d), inMonth: false, isToday: false })
  }
  for (let day = 1; day <= daysInMonth; day++) {
    const d = new Date(y, m, day)
    const dateKey = toDateKey(d)
    cells.push({ key: dateKey, day, dateKey, inMonth: true, isToday: dateKey === todayKey })
  }
  const trailing = 42 - cells.length
  for (let i = 1; i <= trailing; i++) {
    const d = new Date(y, m + 1, i)
    cells.push({ key: `n-${i}`, day: d.getDate(), dateKey: toDateKey(d), inMonth: false, isToday: false })
  }
  return cells
})

const selectedDateLabel = computed(() => {
  const d = parseDateKey(selectedDate.value)
  return d.toLocaleDateString(undefined, { weekday: 'long', month: 'long', day: 'numeric', year: 'numeric' })
})

const selectedDateEvents = computed(() =>
  filteredEvents.value.filter(ev => eventDateKey(ev) === selectedDate.value)
    .sort((a, b) => new Date(a.startAt) - new Date(b.startAt))
)

const totalPages = computed(() => Math.max(1, Math.ceil(filteredEvents.value.length / pageSize.value)))

const paginatedMonthEvents = computed(() => {
  const start = (page.value - 1) * pageSize.value
  return filteredEvents.value.slice(start, start + pageSize.value)
})

const monthRangeStart = computed(() =>
  filteredEvents.value.length === 0 ? 0 : (page.value - 1) * pageSize.value + 1
)
const monthRangeEnd = computed(() => Math.min(page.value * pageSize.value, filteredEvents.value.length))

const visiblePages = computed(() => {
  const total = totalPages.value
  const current = page.value
  const window = 5
  let start = Math.max(1, current - Math.floor(window / 2))
  let end = Math.min(total, start + window - 1)
  start = Math.max(1, end - window + 1)
  const pages = []
  for (let i = start; i <= end; i++) pages.push(i)
  return pages
})

watch([search, typeFilter, pageSize], () => { page.value = 1 })
watch(filteredEvents, () => { if (page.value > totalPages.value) page.value = totalPages.value })
watch(selectedDateEvents, (list) => {
  if (!list.length) {
    selectedEvent.value = null
    return
  }
  if (!selectedEvent.value || !list.some(ev => ev.id === selectedEvent.value.id)) {
    selectedEvent.value = list[0]
  }
})

function toDateKey(date) {
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

function parseDateKey(key) {
  const [y, m, d] = key.split('-').map(Number)
  return new Date(y, m - 1, d)
}

function eventDateKey(ev) {
  return toDateKey(new Date(ev.startAt))
}

function eventsForDate(dateKey) {
  return filteredEvents.value.filter(ev => eventDateKey(ev) === dateKey)
}

function monthEventSerial(index) {
  return (page.value - 1) * pageSize.value + index + 1
}

function contactName(id) {
  return store.contacts.find(c => c.id === id)?.name || `#${id}`
}

function formatDate(iso) {
  if (!iso) return '—'
  return new Date(iso).toLocaleDateString()
}

function formatDateTime(iso, allDay = false) {
  if (!iso) return '—'
  const d = new Date(iso)
  if (allDay) return d.toLocaleDateString()
  return d.toLocaleString()
}

function formatTimeRange(ev) {
  if (ev.allDay) return 'All day'
  const start = new Date(ev.startAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
  if (!ev.endAt) return start
  const end = new Date(ev.endAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
  return `${start} – ${end}`
}

function toInputValue(iso, allDay) {
  if (!iso) return ''
  const d = new Date(iso)
  const pad = n => String(n).padStart(2, '0')
  if (allDay) {
    return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
  }
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`
}

function fromInputValue(value, allDay, endOfDay = false) {
  if (!value) return null
  if (allDay) {
    return endOfDay ? `${value}T23:59:59` : `${value}T00:00:00`
  }
  return value.length === 16 ? `${value}:00` : value
}

function selectDate(dateKey) {
  selectedDate.value = dateKey
}

function selectEventFromTable(ev) {
  selectedDate.value = eventDateKey(ev)
  selectedEvent.value = ev
}

function prevMonth() {
  const d = new Date(currentMonth.value)
  d.setMonth(d.getMonth() - 1)
  currentMonth.value = d
  loadEvents()
}

function nextMonth() {
  const d = new Date(currentMonth.value)
  d.setMonth(d.getMonth() + 1)
  currentMonth.value = d
  loadEvents()
}

function goToday() {
  currentMonth.value = new Date()
  selectedDate.value = toDateKey(new Date())
  loadEvents()
}

function clearFilters() {
  search.value = ''
  typeFilter.value = 'all'
}

function openCreate(dateKey = selectedDate.value) {
  editingId.value = null
  const baseDate = dateKey || toDateKey(new Date())
  Object.assign(form, {
    title: '',
    description: '',
    location: '',
    startAt: `${baseDate}T09:00`,
    endAt: `${baseDate}T10:00`,
    allDay: false,
    eventType: 'MEETING',
    contactId: null,
    reminderMinutes: 30
  })
  showModal.value = true
}

function openEdit(ev) {
  editingId.value = ev.id
  Object.assign(form, {
    title: ev.title,
    description: ev.description || '',
    location: ev.location || '',
    startAt: toInputValue(ev.startAt, ev.allDay),
    endAt: toInputValue(ev.endAt, ev.allDay),
    allDay: !!ev.allDay,
    eventType: ev.eventType || 'MEETING',
    contactId: ev.contactId || null,
    reminderMinutes: ev.reminderMinutes ?? null
  })
  showModal.value = true
}

async function loadEvents() {
  loading.value = true
  try {
    if (!store.contacts.length) await store.loadContacts()
    const res = await api.get('/api/calendar', {
      params: { from: monthRange.value.from, to: monthRange.value.to }
    })
    events.value = res.data
  } finally {
    loading.value = false
  }
}

async function saveEvent() {
  const payload = {
    title: form.title,
    description: form.description || null,
    location: form.location || null,
    startAt: fromInputValue(form.startAt, form.allDay),
    endAt: fromInputValue(form.endAt, form.allDay, true),
    allDay: form.allDay,
    eventType: form.eventType,
    contactId: form.contactId,
    reminderMinutes: form.reminderMinutes || null
  }

  let res
  if (editingId.value) {
    res = await api.put(`/api/calendar/${editingId.value}`, payload)
    const idx = events.value.findIndex(e => e.id === editingId.value)
    if (idx >= 0) events.value[idx] = res.data
    selectedEvent.value = res.data
  } else {
    res = await api.post('/api/calendar', payload)
    events.value.push(res.data)
    selectedDate.value = eventDateKey(res.data)
    selectedEvent.value = res.data
  }
  events.value.sort((a, b) => new Date(a.startAt) - new Date(b.startAt))
  showModal.value = false
}

async function removeEvent(id) {
  if (!confirm('Delete this calendar event?')) return
  await api.delete(`/api/calendar/${id}`)
  events.value = events.value.filter(e => e.id !== id)
  if (selectedEvent.value?.id === id) selectedEvent.value = selectedDateEvents.value[0] || null
}

onMounted(loadEvents)
</script>

<style scoped>
.calendar-view { max-width: 1300px; }
.toolbar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 1rem; flex-wrap: wrap; gap: 0.75rem; }
.intro { margin: 0; color: var(--muted); font-size: 0.9rem; max-width: 700px; }

.filters-bar {
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 0.85rem 1rem;
  margin-bottom: 0.75rem;
}
.filters-row { display: flex; flex-wrap: wrap; gap: 0.65rem; align-items: flex-end; }
.search-field {
  flex: 1 1 220px;
  display: flex; align-items: center; gap: 0.5rem;
  padding: 0.45rem 0.65rem; border: 1px solid var(--border); border-radius: 8px; background: var(--bg);
}
.search-field i { color: var(--muted); }
.search-field input { flex: 1; border: none; background: transparent; font-family: inherit; font-size: 0.875rem; outline: none; }
.filter-field { display: flex; flex-direction: column; gap: 0.25rem; font-size: 0.75rem; color: var(--muted); }
.filter-field select { padding: 0.45rem 0.55rem; border: 1px solid var(--border); border-radius: 8px; font-family: inherit; min-width: 140px; }
.btn-clear { background: transparent; border: 1px solid var(--border); color: var(--muted); padding: 0.45rem 0.75rem; font-size: 0.8rem; }

.calendar-layout { display: grid; grid-template-columns: minmax(320px, 420px) 1fr; gap: 1rem; align-items: start; }
@media (max-width: 980px) { .calendar-layout { grid-template-columns: 1fr; } }

.month-panel, .details-panel {
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 1rem;
}
.month-header { display: flex; align-items: center; gap: 0.5rem; margin-bottom: 0.75rem; }
.month-header h2 { margin: 0; flex: 1; font-size: 1.05rem; }
.today-btn { margin-left: auto; }

.month-grid { display: grid; grid-template-columns: repeat(7, 1fr); gap: 0.35rem; }
.weekday { text-align: center; font-size: 0.7rem; font-weight: 700; color: var(--muted); text-transform: uppercase; padding: 0.25rem; }
.day-cell {
  min-height: 64px;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: #fff;
  padding: 0.35rem;
  text-align: left;
  cursor: pointer;
  font-family: inherit;
}
.day-cell.muted { opacity: 0.45; background: var(--bg); }
.day-cell.today { border-color: var(--accent); box-shadow: inset 0 0 0 1px var(--accent); }
.day-cell.selected { background: #eef2ff; }
.day-num { font-size: 0.8rem; font-weight: 600; }
.day-events { display: flex; flex-wrap: wrap; gap: 0.2rem; margin-top: 0.25rem; }
.day-dot { width: 7px; height: 7px; border-radius: 50%; display: inline-block; }
.more-count { font-size: 0.65rem; color: var(--muted); }

.details-header { display: flex; align-items: center; justify-content: space-between; gap: 0.5rem; margin-bottom: 0.75rem; }
.details-header h3 { margin: 0; font-size: 1rem; }
.count-pill { font-size: 0.75rem; color: var(--muted); border: 1px solid var(--border); border-radius: 999px; padding: 0.15rem 0.5rem; }

.event-detail-card {
  border: 1px solid var(--border);
  border-radius: 10px;
  padding: 0.85rem;
  margin-bottom: 0.75rem;
  background: var(--bg);
}
.detail-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 0.35rem; }
.event-detail-card h4 { margin: 0 0 0.5rem; }
.detail-list { margin: 0; display: grid; gap: 0.45rem; }
.detail-list div { display: grid; grid-template-columns: 110px 1fr; gap: 0.5rem; font-size: 0.85rem; }
.detail-list dt { color: var(--muted); font-weight: 600; }
.detail-list dd { margin: 0; }
.detail-list .pre { white-space: pre-wrap; }

.events-list { display: flex; flex-direction: column; gap: 0.45rem; margin-bottom: 1rem; max-height: 220px; overflow-y: auto; }
.event-row {
  display: grid;
  grid-template-columns: 110px 1fr;
  gap: 0.5rem;
  padding: 0.55rem 0.65rem;
  border: 1px solid var(--border);
  border-radius: 8px;
  cursor: pointer;
}
.event-row.active, .events-table tr.active { background: #eef2ff; }
.event-time { font-size: 0.8rem; color: var(--muted); }
.event-title { font-weight: 600; font-size: 0.9rem; }
.event-sub { display: flex; gap: 0.4rem; align-items: center; flex-wrap: wrap; font-size: 0.75rem; color: var(--muted); margin-top: 0.15rem; }

.all-events-section h3 { margin: 0 0 0.6rem; font-size: 0.95rem; }
.events-table { width: 100%; border-collapse: collapse; font-size: 0.82rem; }
.events-table th, .events-table td { padding: 0.55rem 0.6rem; border-bottom: 1px solid var(--border); text-align: left; }
.events-table th { color: var(--muted); font-size: 0.72rem; text-transform: uppercase; }
.events-table tbody tr { cursor: pointer; }
.events-table tbody tr:hover { background: #fafafa; }
.actions { white-space: nowrap; }

.type-badge {
  display: inline-block;
  font-size: 0.7rem;
  font-weight: 700;
  padding: 0.15rem 0.45rem;
  border-radius: 999px;
  text-transform: uppercase;
}
.type-badge.small { font-size: 0.65rem; }
.type-meeting, .day-dot.type-meeting { background: #dbeafe; color: #1e40af; }
.type-reminder, .day-dot.type-reminder { background: #fef3c7; color: #92400e; }
.type-task, .day-dot.type-task { background: #dcfce7; color: #166534; }
.type-personal, .day-dot.type-personal { background: #ede9fe; color: #5b21b6; }
.type-other, .day-dot.type-other { background: #e5e7eb; color: #374151; }
.day-dot.type-meeting { background: #3b82f6; }
.day-dot.type-reminder { background: #f59e0b; }
.day-dot.type-task { background: #22c55e; }
.day-dot.type-personal { background: #8b5cf6; }
.day-dot.type-other { background: #9ca3af; }

.btn-icon { background: none; border: none; cursor: pointer; padding: 0.25rem; color: var(--muted); }
.btn-icon.danger:hover { color: #dc2626; }
.btn-page { min-width: 2rem; height: 2rem; padding: 0 0.5rem; background: var(--surface); border: 1px solid var(--border); }
.btn-page.active { background: var(--accent); border-color: var(--accent); color: #fff; }
.pagination-bar { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 0.75rem; padding-top: 0.75rem; }
.pagination-info { font-size: 0.85rem; color: var(--muted); }
.pagination-controls { display: flex; align-items: center; gap: 0.35rem; flex-wrap: wrap; }
.page-size-field { display: flex; align-items: center; gap: 0.4rem; font-size: 0.8rem; color: var(--muted); }

.modal-backdrop { position: fixed; inset: 0; background: rgba(0,0,0,0.4); display: flex; align-items: center; justify-content: center; z-index: 100; }
.modal { background: #fff; border-radius: 12px; padding: 1.5rem; width: min(520px, 92vw); max-height: 90vh; overflow-y: auto; }
.modal h2 { margin: 0 0 1rem; font-size: 1.1rem; }
.modal label { display: flex; flex-direction: column; gap: 0.3rem; margin-bottom: 0.75rem; font-size: 0.85rem; }
.modal input, .modal select, .modal textarea { padding: 0.5rem 0.65rem; border: 1px solid var(--border); border-radius: 8px; font-family: inherit; }
.checkbox-row { flex-direction: row !important; align-items: center; gap: 0.5rem !important; }
.modal-actions { display: flex; gap: 0.5rem; justify-content: flex-end; margin-top: 1rem; }
.empty, .loading { padding: 1.25rem; text-align: center; color: var(--muted); }
</style>
