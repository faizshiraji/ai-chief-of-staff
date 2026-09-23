<template>
  <div class="calendar-view">
    <div class="toolbar">
      <p class="intro">
        Sync meetings from Exchange ({{ store.exchange.email || 'mailbox' }}) or add events manually.
        <span v-if="store.exchange.calendarLastSyncAt" class="sync-meta">
          Last Exchange sync: {{ formatSyncTime(store.exchange.calendarLastSyncAt) }}
        </span>
      </p>
      <div class="toolbar-actions">
        <button class="btn-outline" :disabled="syncingExchange" @click="syncExchangeCalendar">
          <i class="ti ti-refresh" :class="{ spinning: syncingExchange }"></i>
          {{ syncingExchange ? 'Syncing…' : 'Sync Exchange' }}
        </button>
        <button class="btn-primary" @click="openCreate()">
          <i class="ti ti-plus"></i> Add event
        </button>
      </div>
    </div>

    <p v-if="syncMessage" class="sync-banner">{{ syncMessage }}</p>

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
          <div v-for="(day, wi) in weekDaysFull" :key="day" class="weekday">
            <span class="weekday-full">{{ day }}</span>
            <span class="weekday-short">{{ weekDaysShort[wi] }}</span>
          </div>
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
            <span v-if="selectedEvent.source === 'EXCHANGE'" class="source-badge">Exchange</span>
            <div class="detail-actions">
              <button v-if="selectedEvent.source !== 'EXCHANGE'" class="btn-icon" title="Edit" @click="openEdit(selectedEvent)"><i class="ti ti-edit"></i></button>
              <button v-if="selectedEvent.source !== 'EXCHANGE'" class="btn-icon danger" title="Delete" @click="removeEvent(selectedEvent.id)"><i class="ti ti-trash"></i></button>
            </div>
          </div>
          <h4>{{ selectedEvent.title }}</h4>
          <dl class="detail-list">
            <div><dt>Start</dt><dd>{{ formatDateTime(selectedEvent.startAt, selectedEvent.allDay) }}</dd></div>
            <div v-if="selectedEvent.endAt"><dt>End</dt><dd>{{ formatDateTime(selectedEvent.endAt, selectedEvent.allDay) }}</dd></div>
            <div v-if="selectedEvent.location"><dt>Location</dt><dd>{{ selectedEvent.location }}</dd></div>
            <div v-if="attendeeLabels(selectedEvent).length"><dt>Attendees</dt><dd>{{ attendeeLabels(selectedEvent).join(', ') }}</dd></div>
            <div v-if="selectedEvent.reminderMinutes"><dt>Reminder</dt><dd>{{ selectedEvent.reminderMinutes }} min before</dd></div>
            <div v-if="selectedEvent.description"><dt>Description</dt><dd class="pre">{{ selectedEvent.description }}</dd></div>
            <div><dt>Created</dt><dd>{{ formatDateTime(selectedEvent.createdAt) }}</dd></div>
            <div><dt>Updated</dt><dd>{{ formatDateTime(selectedEvent.updatedAt) }}</dd></div>
          </dl>

          <div class="meeting-notes">
            <div class="notes-head">
              <h5>Agenda</h5>
              <button type="button" class="btn-sm" :disabled="notesSaving" @click="saveMeetingNotes">
                {{ notesSaving ? 'Saving…' : 'Save agenda & minutes' }}
              </button>
            </div>
            <textarea
              v-model="notesForm.agenda"
              rows="4"
              placeholder="Discussion topics, prep points for this meeting…"
            ></textarea>
            <h5>Minutes</h5>
            <textarea
              v-model="notesForm.minutes"
              rows="5"
              placeholder="Decisions, action items, owners…"
            ></textarea>
            <p v-if="notesMessage" class="notes-msg" :class="{ error: notesError }">{{ notesMessage }}</p>
          </div>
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
          <div class="events-table-wrap responsive-table-wrap">
            <table class="events-table responsive-table">
              <thead>
                <tr>
                  <th>SL</th>
                  <th>Date</th>
                  <th>Time</th>
                  <th>Title</th>
                  <th>Type</th>
                  <th>Location</th>
                  <th>Attendees</th>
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
                  <td class="col-sl" data-label="SL">{{ monthEventSerial(index) }}</td>
                  <td data-label="Date">{{ formatDate(ev.startAt) }}</td>
                  <td data-label="Time">{{ formatTimeRange(ev) }}</td>
                  <td class="col-title" data-label="Title">{{ ev.title }}</td>
                  <td data-label="Type">
                    <span class="type-badge small" :class="`type-${(ev.eventType || 'OTHER').toLowerCase()}`">{{ ev.eventType }}</span>
                  </td>
                  <td class="desktop-only-cell" data-label="Location">{{ ev.location || '—' }}</td>
                  <td class="desktop-only-cell" data-label="Attendees">{{ attendeeLabels(ev).join(', ') || '—' }}</td>
                  <td class="actions col-actions" data-label="Actions">
                    <button class="btn-icon" @click.stop="openEdit(ev)"><i class="ti ti-edit"></i></button>
                    <button class="btn-icon danger" @click.stop="removeEvent(ev.id)"><i class="ti ti-trash"></i></button>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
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
          <AttendeePicker v-model="form.attendees" :contacts="store.contacts" />
          <label><span>Reminder (minutes before)</span><input v-model.number="form.reminderMinutes" type="number" min="0" placeholder="30" /></label>
          <p v-if="saveError" class="save-error">{{ saveError }}</p>
          <label><span>Description</span><textarea v-model="form.description" rows="3" placeholder="Exchange body / general notes…"></textarea></label>
          <label><span>Agenda</span><textarea v-model="form.agenda" rows="3" placeholder="Discussion topics for this meeting…"></textarea></label>
          <label><span>Minutes</span><textarea v-model="form.minutes" rows="3" placeholder="Decisions and action items…"></textarea></label>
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
import { formatDate as formatAppDate, formatDateTime as formatAppDateTime, formatTime as formatAppTime } from '@/utils/datetime'
import AttendeePicker from '@/components/AttendeePicker.vue'

const store = useAssistantStore()
const eventTypes = ['MEETING', 'REMINDER', 'TASK', 'PERSONAL', 'OTHER']
const weekDaysShort = ['S', 'M', 'T', 'W', 'T', 'F', 'S']
const weekDaysFull = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat']

const loading = ref(false)
const syncingExchange = ref(false)
const syncMessage = ref('')
const events = ref([])
const currentMonth = ref(new Date())
const selectedDate = ref(toDateKey(new Date()))
const selectedEvent = ref(null)
const showModal = ref(false)
const editingId = ref(null)
const saveError = ref('')

const search = ref('')
const typeFilter = ref('all')
const page = ref(1)
const pageSize = ref(10)

const form = reactive({
  title: '',
  description: '',
  agenda: '',
  minutes: '',
  location: '',
  startAt: '',
  endAt: '',
  allDay: false,
  eventType: 'MEETING',
  attendees: [],
  reminderMinutes: null
})

const notesForm = reactive({
  agenda: '',
  minutes: ''
})
const notesSaving = ref(false)
const notesMessage = ref('')
const notesError = ref(false)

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
    const hay = [ev.title, ev.description, ev.agenda, ev.minutes, ev.location, ev.eventType]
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
  return formatAppDate(d, { weekday: 'long', month: 'long', day: 'numeric', year: 'numeric' })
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

watch(() => form.allDay, (allDay) => {
  if (allDay) {
    if (form.startAt?.includes('T')) form.startAt = form.startAt.split('T')[0]
    if (form.endAt?.includes('T')) form.endAt = form.endAt.split('T')[0]
  } else if (form.startAt && !form.startAt.includes('T')) {
    form.startAt = `${form.startAt}T09:00`
    form.endAt = form.endAt ? `${form.endAt}T10:00` : `${form.startAt.split('T')[0]}T10:00`
  }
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

watch(selectedEvent, (ev) => {
  notesMessage.value = ''
  notesError.value = false
  notesForm.agenda = ev?.agenda || ''
  notesForm.minutes = ev?.minutes || ''
}, { immediate: true })

async function saveMeetingNotes() {
  if (!selectedEvent.value?.id) return
  notesSaving.value = true
  notesMessage.value = ''
  notesError.value = false
  try {
    const saved = await store.updateCalendarNotes(selectedEvent.value.id, {
      agenda: notesForm.agenda,
      minutes: notesForm.minutes
    })
    const idx = events.value.findIndex(e => e.id === saved.id)
    if (idx >= 0) events.value[idx] = saved
    selectedEvent.value = saved
    notesMessage.value = 'Agenda & minutes saved'
  } catch (err) {
    notesError.value = true
    notesMessage.value = err.response?.data?.message || err.message || 'Could not save notes'
  } finally {
    notesSaving.value = false
  }
}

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

function attendeeLabels(event) {
  if (!event) return []
  if (Array.isArray(event.attendees) && event.attendees.length) {
    return event.attendees.map(a => {
      const name = a.contactName || store.contacts.find(c => c.id === a.contactId)?.name || `#${a.contactId}`
      return a.priority ? `${name} (P${a.priority})` : name
    })
  }
  if (event.contactId) {
    return [store.contacts.find(c => c.id === event.contactId)?.name || `#${event.contactId}`]
  }
  return []
}

function attendeesFromEvent(event) {
  if (Array.isArray(event.attendees) && event.attendees.length) {
    return event.attendees.map(a => ({
      contactId: a.contactId,
      priority: a.priority || store.contacts.find(c => c.id === a.contactId)?.priority || 3
    }))
  }
  if (event.contactId) {
    const contact = store.contacts.find(c => c.id === event.contactId)
    return [{ contactId: event.contactId, priority: contact?.priority || 3 }]
  }
  return []
}

function formatDate(iso) {
  return formatAppDate(iso)
}

function formatDateTime(iso, allDay = false) {
  if (!iso) return '—'
  if (allDay) return formatAppDate(iso)
  return formatAppDateTime(iso)
}

function formatTimeRange(ev) {
  if (ev.allDay) return 'All day'
  const start = formatAppTime(ev.startAt)
  if (!ev.endAt) return start
  const end = formatAppTime(ev.endAt)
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
  const datePart = value.includes('T') ? value.split('T')[0] : value
  if (allDay) {
    return endOfDay ? `${datePart}T23:59:59` : `${datePart}T00:00:00`
  }
  if (value.length === 16) return `${value}:00`
  if (value.length === 10) return `${datePart}T00:00:00`
  return value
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
  saveError.value = ''
  const baseDate = dateKey || toDateKey(new Date())
  Object.assign(form, {
    title: '',
    description: '',
    agenda: '',
    minutes: '',
    location: '',
    startAt: `${baseDate}T09:00`,
    endAt: `${baseDate}T10:00`,
    allDay: false,
    eventType: 'MEETING',
    attendees: [],
    reminderMinutes: 30
  })
  showModal.value = true
}

function openEdit(ev) {
  editingId.value = ev.id
  saveError.value = ''
  Object.assign(form, {
    title: ev.title,
    description: ev.description || '',
    agenda: ev.agenda || '',
    minutes: ev.minutes || '',
    location: ev.location || '',
    startAt: toInputValue(ev.startAt, ev.allDay),
    endAt: toInputValue(ev.endAt, ev.allDay),
    allDay: !!ev.allDay,
    eventType: ev.eventType || 'MEETING',
    attendees: attendeesFromEvent(ev),
    reminderMinutes: ev.reminderMinutes ?? null
  })
  showModal.value = true
}

function formatSyncTime(iso) {
  if (!iso) return ''
  return formatAppDateTime(iso)
}

async function syncExchangeCalendar() {
  syncingExchange.value = true
  syncMessage.value = ''
  try {
    const res = await api.post('/api/calendar/sync-exchange')
    syncMessage.value = res.data.message || `Synced ${res.data.synced} event(s)`
    await store.loadExchangeSettings()
    await loadEvents()
  } catch (err) {
    syncMessage.value = err.response?.data?.message || err.message || 'Exchange calendar sync failed'
  } finally {
    syncingExchange.value = false
  }
}

async function loadEvents() {
  loading.value = true
  try {
    if (!store.contacts.length) await store.loadContacts()
    if (!store.exchange.email) await store.loadExchangeSettings()
    const res = await api.get('/api/calendar', {
      params: { from: monthRange.value.from, to: monthRange.value.to }
    })
    events.value = res.data
  } finally {
    loading.value = false
  }
}

async function saveEvent() {
  saveError.value = ''
  const startAt = fromInputValue(form.startAt, form.allDay)
  const endAt = form.endAt ? fromInputValue(form.endAt, form.allDay, true) : null
  if (endAt && startAt && new Date(endAt) < new Date(startAt)) {
    saveError.value = 'End time must be on or after start time.'
    return
  }

  const payload = {
    title: form.title.trim(),
    description: form.description || null,
    agenda: form.agenda || null,
    minutes: form.minutes || null,
    location: form.location || null,
    startAt,
    endAt,
    allDay: form.allDay,
    eventType: form.eventType,
    attendees: form.attendees.map(a => ({
      contactId: Number(a.contactId),
      priority: Number(a.priority)
    })),
    reminderMinutes: form.reminderMinutes ?? null
  }

  try {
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
  } catch (err) {
    saveError.value = err.response?.data?.message || err.message || 'Could not save calendar event.'
  }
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
.calendar-view {
  max-width: 1300px;
  width: 100%;
  min-width: 0;
  overflow-x: hidden;
}
.toolbar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 1rem; flex-wrap: wrap; gap: 0.75rem; }
.toolbar-actions { display: flex; gap: 0.5rem; flex-wrap: wrap; }
.intro { margin: 0; color: var(--muted); font-size: 0.9rem; max-width: 700px; min-width: 0; }
.sync-meta { display: block; margin-top: 0.25rem; font-size: 0.8rem; }
.sync-banner { margin: 0 0 0.75rem; padding: 0.55rem 0.75rem; border-radius: 8px; background: #eff6ff; color: #1e40af; font-size: 0.85rem; }
.source-badge { display: inline-block; margin-left: 0.35rem; font-size: 0.68rem; font-weight: 700; padding: 0.15rem 0.45rem; border-radius: 999px; background: #dbeafe; color: #1e40af; text-transform: uppercase; }
.spinning { animation: spin 1s linear infinite; }
@keyframes spin { to { transform: rotate(360deg); } }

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

.calendar-layout {
  display: grid;
  grid-template-columns: minmax(0, 420px) minmax(0, 1fr);
  gap: 1rem;
  align-items: start;
  width: 100%;
  min-width: 0;
}

.month-panel, .details-panel {
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 1rem;
  min-width: 0;
  width: 100%;
}
.month-header { display: flex; align-items: center; gap: 0.35rem; margin-bottom: 0.75rem; flex-wrap: wrap; min-width: 0; }
.month-header h2 { margin: 0; flex: 1 1 120px; font-size: 1.05rem; min-width: 0; }
.today-btn { margin-left: auto; flex-shrink: 0; }

.month-grid {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: clamp(0.15rem, 1.2vw, 0.35rem);
  width: 100%;
  min-width: 0;
}
.weekday {
  text-align: center;
  font-size: 0.7rem;
  font-weight: 700;
  color: var(--muted);
  text-transform: uppercase;
  padding: 0.2rem 0;
  min-width: 0;
  overflow: hidden;
}
.weekday-short { display: none; }
.day-cell {
  aspect-ratio: 1;
  min-height: 0;
  min-width: 0;
  width: 100%;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: #fff;
  padding: clamp(0.15rem, 1.5vw, 0.35rem);
  text-align: left;
  cursor: pointer;
  font-family: inherit;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.day-cell.muted { opacity: 0.45; background: var(--bg); }
.day-cell.today { border-color: var(--accent); box-shadow: inset 0 0 0 1px var(--accent); }
.day-cell.selected { background: #eef2ff; }
.day-num { font-size: clamp(0.68rem, 2.5vw, 0.8rem); font-weight: 600; line-height: 1.1; }
.day-events {
  display: flex;
  flex-wrap: wrap;
  gap: 0.15rem;
  margin-top: auto;
  padding-top: 0.15rem;
  align-items: center;
}
.day-dot { width: clamp(5px, 1.5vw, 7px); height: clamp(5px, 1.5vw, 7px); border-radius: 50%; display: inline-block; flex-shrink: 0; }
.more-count { font-size: 0.58rem; color: var(--muted); line-height: 1; }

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
.detail-list div { display: grid; grid-template-columns: minmax(0, 110px) minmax(0, 1fr); gap: 0.5rem; font-size: 0.85rem; }
.detail-list dt { color: var(--muted); font-weight: 600; }
.detail-list dd { margin: 0; }
.detail-list .pre { white-space: pre-wrap; }
.meeting-notes {
  margin-top: 0.85rem;
  padding-top: 0.75rem;
  border-top: 1px dashed var(--border);
  display: grid;
  gap: 0.45rem;
}
.notes-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
}
.meeting-notes h5 {
  margin: 0;
  font-size: 0.85rem;
  color: var(--muted);
}
.meeting-notes textarea {
  width: 100%;
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 0.5rem 0.6rem;
  font: inherit;
  background: var(--bg);
  color: var(--text);
  resize: vertical;
}
.notes-msg { margin: 0; font-size: 0.8rem; color: #166534; }
.notes-msg.error { color: #b91c1c; }
.btn-sm {
  border: 1px solid var(--border);
  background: var(--bg);
  border-radius: 6px;
  padding: 0.25rem 0.55rem;
  font-size: 0.75rem;
  cursor: pointer;
}

.events-list { display: flex; flex-direction: column; gap: 0.45rem; margin-bottom: 1rem; max-height: 220px; overflow-y: auto; }
.event-row {
  display: grid;
  grid-template-columns: minmax(0, 110px) minmax(0, 1fr);
  gap: 0.5rem;
  padding: 0.55rem 0.65rem;
  border: 1px solid var(--border);
  border-radius: 8px;
  cursor: pointer;
  min-width: 0;
}
.event-row.active, .events-table tr.active { background: #eef2ff; }
.event-time { font-size: 0.8rem; color: var(--muted); }
.event-title { font-weight: 600; font-size: 0.9rem; }
.event-sub { display: flex; gap: 0.4rem; align-items: center; flex-wrap: wrap; font-size: 0.75rem; color: var(--muted); margin-top: 0.15rem; }

.all-events-section { min-width: 0; overflow: hidden; }
.all-events-section h3 { margin: 0 0 0.6rem; font-size: 0.95rem; }
.events-table-wrap { width: 100%; min-width: 0; }
.events-table { width: 100%; border-collapse: collapse; font-size: 0.82rem; table-layout: fixed; }
.events-table .col-title { word-break: break-word; }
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
.save-error { margin: 0; color: #dc2626; font-size: 0.85rem; }

@media (max-width: 980px) {
  .calendar-layout { grid-template-columns: minmax(0, 1fr); }
}

@media (max-width: 768px) {
  .calendar-view { max-width: 100%; }
  .month-panel, .details-panel { padding: 0.75rem; border-radius: 14px; }
  .month-header h2 { font-size: 0.95rem; }
  .today-btn { margin-left: 0; width: 100%; justify-content: center; order: 4; }
  .month-header .btn-page { flex-shrink: 0; }

  .weekday-full { display: none; }
  .weekday-short { display: inline; font-size: 0.62rem; }

  .day-cell { border-radius: 6px; }
  .day-events { gap: 0.1rem; }

  .details-header { flex-wrap: wrap; }
  .details-header h3 { font-size: 0.92rem; line-height: 1.3; }

  .event-detail-card h4 { font-size: 0.95rem; word-break: break-word; }
  .detail-list div { grid-template-columns: 1fr; gap: 0.15rem; }
  .detail-list dt { font-size: 0.72rem; }
  .detail-list dd { margin-bottom: 0.35rem; word-break: break-word; }

  .events-list { max-height: none; }
  .event-row {
    grid-template-columns: 1fr;
    gap: 0.25rem;
  }
  .event-time { font-size: 0.75rem; }

  .toolbar-actions { width: 100%; }
  .toolbar-actions button { flex: 1; justify-content: center; }

  .events-table .desktop-only-cell { display: none !important; }

  .responsive-table tbody tr td.col-title {
    font-weight: 700;
    font-size: 0.9rem;
    flex-direction: column;
    align-items: flex-start;
    text-align: left;
    padding-top: 0.65rem;
  }

  .responsive-table tbody tr td.col-title::before { display: none; }
}

@media (max-width: 380px) {
  .month-grid { gap: 0.12rem; }
  .day-cell { padding: 0.12rem; border-radius: 4px; }
  .day-num { font-size: 0.62rem; }
  .day-dot { width: 4px; height: 4px; }
  .more-count { font-size: 0.5rem; }
}
</style>
