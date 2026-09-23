<template>
  <div class="tasks-view">
    <div class="toolbar">
      <p class="intro">অপেক্ষমাণ টাস্ক থেকে আপনার কাজ তৈরি করুন — প্রতিটি অ্যাকশন ক্যালেন্ডারে দেখা যাবে (কী করবেন, কখন করবেন)।</p>
      <button class="btn-refresh" :disabled="loading" @click="refresh">
        <i class="ti ti-refresh"></i> Refresh
      </button>
      <button class="btn-outline" :disabled="repairing" @click="repairAttribution">
        <i class="ti ti-user-check"></i> Fix sender labels
      </button>
      <button class="btn-outline" :disabled="cleaningJunk" @click="cleanupApiErrors">
        <i class="ti ti-trash"></i> Remove API error tasks
      </button>
      <button class="btn-outline" :disabled="repairingDates" @click="repairDates">
        <i class="ti ti-calendar-time"></i> Fix message dates
      </button>
    </div>

    <div class="filter-tabs">
      <button
        v-for="tab in tabs"
        :key="tab.id"
        class="filter-tab"
        :class="{ active: statusFilter === tab.id }"
        @click="setFilter(tab.id)"
      >
        {{ tab.label }}
        <span class="tab-count">{{ tabCount(tab.id) }}</span>
      </button>
    </div>

    <div class="filters-bar">
      <label class="search-field">
        <i class="ti ti-search"></i>
        <input
          v-model="search"
          type="search"
          placeholder="নাম, সারাংশ, পরামর্শ, ইমেইল খুঁজুন…"
          @keydown.enter="applySearch"
        />
      </label>
      <label class="filter-field">
        <span>জরুরি</span>
        <select v-model="urgencyFilter">
          <option value="all">সব</option>
          <option value="HIGH">HIGH</option>
          <option value="MEDIUM">MEDIUM</option>
          <option value="LOW">LOW</option>
        </select>
      </label>
      <label class="filter-field">
        <span>উৎস</span>
        <select v-model="sourceFilter">
          <option value="all">সব</option>
          <option value="EMAIL">ইমেইল</option>
          <option value="WHATSAPP">হোয়াটসঅ্যাপ</option>
          <option value="JIRA">Jira</option>
        </select>
      </label>
      <label class="filter-field">
        <span>সাজান</span>
        <select v-model="sortBy">
          <option value="createdAt">তৈরির তারিখ</option>
          <option value="sourceReceivedAt">বার্তার তারিখ</option>
          <option value="urgency">জরুরি</option>
          <option value="sourceSenderName">প্রেরক</option>
          <option value="status">স্ট্যাটাস</option>
          <option value="title">শিরোনাম</option>
        </select>
      </label>
      <label class="filter-field">
        <span>ক্রম</span>
        <select v-model="sortDir">
          <option value="desc">অবরোহী (নতুন → পুরনো)</option>
          <option value="asc">আরোহী (পুরনো → নতুন)</option>
        </select>
      </label>
      <button
        type="button"
        class="btn-sort-toggle"
        :title="sortDir === 'desc' ? 'অবরোহী' : 'আরোহী'"
        @click="toggleSortDir"
      >
        <i :class="sortDir === 'desc' ? 'ti ti-sort-descending' : 'ti ti-sort-ascending'"></i>
      </button>
      <button v-if="hasActiveFilters" type="button" class="btn-clear" @click="clearFilters">
        <i class="ti ti-filter-off"></i> Clear
      </button>
    </div>
    <p class="filter-summary">
      দেখানো <strong>{{ totalElements }}</strong> টি টাস্ক
      <span v-if="search.trim()"> — “{{ search.trim() }}” অনুসন্ধানে</span>
    </p>

    <div v-if="selectedCount > 0" class="bulk-bar">
      <span class="bulk-count"><strong>{{ selectedCount }}</strong> টি নির্বাচিত</span>
      <button type="button" class="btn-outline btn-sm" @click="selectAllOnPage">এই পৃষ্ঠার সব</button>
      <button type="button" class="btn-outline btn-sm" @click="clearSelection">নির্বাচন মুছুন</button>
      <button type="button" class="btn-dismiss btn-sm" @click="bulkDismiss">
        <i class="ti ti-x"></i> বাতিল
      </button>
      <button type="button" class="btn-outline btn-sm" @click="bulkComplete">
        <i class="ti ti-circle-check"></i> সম্পন্ন
      </button>
    </div>

    <div v-if="loading" class="loading">টাস্ক লোড হচ্ছে…</div>

    <div v-else class="task-table-wrap responsive-table-wrap">
      <table v-if="tasks.length > 0" class="task-table responsive-table">
        <thead>
          <tr>
            <th class="col-check">
              <input type="checkbox" :checked="allPageSelected" @change="toggleSelectAllPage" />
            </th>
            <th>বার্তার তারিখ</th>
            <th>প্রেরক</th>
            <th>সারাংশ</th>
            <th>জরুরি</th>
            <th>স্ট্যাটাস</th>
            <th>পরামর্শ</th>
            <th class="col-actions">অ্যাকশন</th>
          </tr>
        </thead>
        <tbody>
          <template v-for="task in tasks" :key="task.id">
            <tr
              class="task-row"
              :class="{ selected: isSelected(task.id), expanded: expandedId === task.id }"
              @click="toggleExpand(task.id)"
            >
              <td class="col-check" @click.stop>
                <input
                  type="checkbox"
                  :checked="isSelected(task.id)"
                  @change="toggleSelect(task.id)"
                />
              </td>
              <td class="col-date" data-label="বার্তার তারিখ">{{ formatTime(sourceDate(task)) }}</td>
              <td class="col-sender" data-label="প্রেরক">
                <span class="sender-cell">
                  <i :class="sourceIcon(task.messageSource)"></i>
                  {{ task.sourceSenderName || '—' }}
                  <span v-if="task.jiraIssueKey" class="jira-key-badge">{{ task.jiraIssueKey }}</span>
                </span>
              </td>
              <td class="col-summary bn-text" data-label="সারাংশ" :title="task.summaryBn || task.summary || task.title">
                {{ truncate(task.summaryBn || task.summary || task.title, 80) }}
              </td>
              <td data-label="জরুরি">
                <span class="urgency-tag" :class="`u-${(task.urgency || 'medium').toLowerCase()}`">
                  {{ task.urgency || 'MEDIUM' }}
                </span>
              </td>
              <td data-label="স্ট্যাটাস">
                <span class="status-badge" :class="task.status.toLowerCase()">{{ task.status }}</span>
                <span v-if="task.actionType" class="action-type-badge">{{ actionTypeLabel(task.actionType) }}</span>
              </td>
              <td class="col-suggest" data-label="পরামর্শ">{{ suggestedActionBn(task.suggestedAction) }}</td>
              <td class="col-actions" data-label="অ্যাকশন" @click.stop>
                <button
                  v-if="task.status === 'PENDING'"
                  type="button"
                  class="btn-icon"
                  title="আমার কাজ তৈরি"
                  @click="openConvertWithAction(task, null)"
                >
                  <i class="ti ti-bolt"></i>
                </button>
                <RouterLink
                  v-if="messageLink(task)"
                  :to="messageLink(task)"
                  class="btn-icon"
                  title="মূল বার্তা"
                >
                  <i class="ti ti-external-link"></i>
                </RouterLink>
                <a
                  v-if="jiraLink(task)"
                  :href="jiraLink(task)"
                  target="_blank"
                  rel="noopener"
                  class="btn-icon"
                  title="Jira-তে খুলুন"
                  @click.stop
                >
                  <i class="ti ti-brand-jira"></i>
                </a>
                <button type="button" class="btn-icon" :title="expandedId === task.id ? 'সংকুচিত' : 'বিস্তারিত'" @click="toggleExpand(task.id)">
                  <i :class="expandedId === task.id ? 'ti ti-chevron-up' : 'ti ti-chevron-down'"></i>
                </button>
              </td>
            </tr>
            <tr v-if="expandedId === task.id" class="task-detail-row">
              <td colspan="8">
                <div class="task-detail-panel">
                  <section class="task-section">
                    <h4 class="section-label">সিস্টেম যা শনাক্ত করেছে</h4>
                    <p class="section-body bn-text">{{ task.summaryBn || task.summary || task.title || '—' }}</p>
                  </section>
                  <section class="task-section">
                    <h4 class="section-label">সিস্টেম যা পরামর্শ দিচ্ছে</h4>
                    <p class="section-body bn-text">{{ task.actionDetailBn || task.actionDetail || '—' }}</p>
                  </section>

                  <section v-if="task.actionType && task.status !== 'PENDING'" class="task-section my-action-section">
                    <h4 class="section-label">আমার কাজ — কী ও কখন</h4>
                    <div class="my-action-card">
                      <span class="my-action-type">
                        <i :class="`ti ${actionIcon(task.actionType)}`"></i>
                        {{ actionTypeLabel(task.actionType) }}
                      </span>
                      <p v-if="task.reminderLabel" class="my-action-what bn-text">{{ task.reminderLabel }}</p>
                      <p v-if="myActionWhen(task)" class="my-action-when">
                        <i class="ti ti-clock"></i> {{ myActionWhen(task) }}
                      </p>
                      <RouterLink v-if="task.calendarEventId" :to="{ name: 'calendar' }" class="calendar-link">
                        <i class="ti ti-calendar"></i> ক্যালেন্ডারে দেখুন
                      </RouterLink>
                    </div>
                  </section>

                  <section v-if="task.status === 'PENDING'" class="task-section action-section">
                    <h4 class="section-label">আপনি কী করতে পারেন</h4>
                    <div class="action-options">
                      <button
                        v-for="opt in actionOptionsFor(task)"
                        :key="opt.id"
                        type="button"
                        class="action-option"
                        :class="{ recommended: opt.recommended }"
                        @click.stop="openConvertWithAction(task, opt.id)"
                      >
                        <i :class="`ti ${opt.icon}`"></i>
                        <span class="opt-label">{{ opt.labelBn }}</span>
                        <span class="opt-hint">{{ opt.hintBn }}</span>
                      </button>
                    </div>
                  </section>

                  <div v-if="taskDrafts[task.id]?.length" class="delegation-drafts">
                    <div v-for="d in taskDrafts[task.id]" :key="d.id" class="delegation-row">
                      <span>{{ d.draftType }} → {{ d.recipientName }} ({{ d.channel }}) — {{ d.status }}</span>
                      <button
                        v-if="d.channel === 'WHATSAPP' && d.status !== 'SENT'"
                        class="btn-primary btn-sm"
                        @click="sendDelegation(task.id, d.id)"
                      >
                        পাঠান
                      </button>
                      <button
                        v-else-if="d.channel === 'EMAIL' && d.status !== 'SENT'"
                        class="btn-outline btn-sm"
                        @click="copyDraft(d)"
                      >
                        ইমেইল কপি
                      </button>
                    </div>
                  </div>

                  <section
                    v-if="task.status !== 'PENDING' && task.status !== 'DISMISSED'"
                    class="task-section work-log-section"
                  >
                    <h4 class="section-label">আমার আপডেট ও ফলাফল</h4>
                    <p v-if="task.outcomeSummary" class="outcome-summary bn-text">
                      <strong>শেষ ফলাফল:</strong> {{ task.outcomeSummary }}
                    </p>
                    <div v-if="taskUpdates[task.id]?.length" class="update-timeline">
                      <div v-for="u in taskUpdates[task.id]" :key="u.id" class="update-item">
                        <div class="update-meta">
                          <span class="update-type">{{ updateTypeLabel(u.updateType) }}</span>
                          <span class="update-time">{{ formatTime(u.createdAt) }}</span>
                        </div>
                        <p class="update-body bn-text">{{ u.content }}</p>
                      </div>
                    </div>
                    <div v-if="isActiveWork(task)" class="work-log-form">
                      <textarea
                        v-model="updateDrafts[task.id]"
                        rows="3"
                        placeholder="কী করলেন, কী পেলেন, পরবর্তী পদক্ষেপ…"
                      />
                      <div class="work-log-actions">
                        <button
                          type="button"
                          class="btn-outline btn-sm"
                          :disabled="savingUpdateId === task.id"
                          @click.stop="saveTaskUpdate(task, 'COMMENT')"
                        >
                          <i class="ti ti-note"></i> আপডেট সংরক্ষণ
                        </button>
                        <button
                          type="button"
                          class="btn-outline btn-sm"
                          :disabled="savingUpdateId === task.id"
                          @click.stop="saveTaskUpdate(task, 'RESULT')"
                        >
                          <i class="ti ti-report"></i> ফলাফল সংরক্ষণ
                        </button>
                      </div>
                    </div>
                  </section>

                  <div class="row-actions">
                    <button v-if="task.status === 'PENDING'" class="btn-dismiss btn-sm" @click="dismiss(task.id)">
                      <i class="ti ti-x"></i> বাতিল
                    </button>
                    <button
                      v-if="isActiveWork(task)"
                      type="button"
                      class="btn-outline btn-sm"
                      @click.stop="openFollowUp(task)"
                    >
                      <i class="ti ti-git-branch"></i> নতুন ফলো-আপ টাস্ক
                    </button>
                    <button
                      v-if="isActiveWork(task)"
                      class="btn-outline btn-sm"
                      @click.stop="openComplete(task)"
                    >
                      <i class="ti ti-circle-check"></i> সম্পন্ন
                    </button>
                  </div>
                </div>
              </td>
            </tr>
          </template>
        </tbody>
      </table>
      <div v-if="tasks.length === 0" class="empty">এই ফিল্টারে কোনো টাস্ক নেই।</div>
    </div>

    <div v-if="!loading && totalElements > 0" class="pagination-bar">
      <div class="pagination-info">{{ rangeStart }}–{{ rangeEnd }} of {{ totalElements }}</div>
      <div class="pagination-controls">
        <label class="page-size">
          <span>Per page</span>
          <select v-model.number="pageSize">
            <option :value="10">10</option>
            <option :value="20">20</option>
            <option :value="50">50</option>
          </select>
        </label>
        <button class="btn-page" :disabled="page <= 0" @click="page--">
          <i class="ti ti-chevron-left"></i>
        </button>
        <button
          v-for="p in visiblePages"
          :key="p"
          class="btn-page"
          :class="{ active: p === page + 1 }"
          @click="page = p - 1"
        >
          {{ p }}
        </button>
        <button class="btn-page" :disabled="page >= totalPages - 1" @click="page++">
          <i class="ti ti-chevron-right"></i>
        </button>
      </div>
    </div>

    <ConvertActionModal
      :open="convertOpen"
      :task="convertTask"
      :contacts="store.contacts"
      :initial-action-type="convertActionType"
      @close="closeConvert"
      @converted="onConverted"
    />

    <FeedbackModal
      :open="feedbackOpen"
      :title="feedbackTitle"
      :original-urgency="feedbackUrgency"
      @confirm="onFeedbackConfirm"
      @skip="onFeedbackSkip"
    />

    <div v-if="completeModal.open" class="modal-backdrop" @click.self="closeComplete">
      <div class="modal-card complete-modal">
        <h3>টাস্ক সম্পন্ন</h3>
        <p class="modal-hint">কী করলেন এবং কী ফলাফল পেলেন — সিস্টেম পরবর্তী বিশ্লেষণে এটি ব্যবহার করবে।</p>
        <textarea
          v-model="completeModal.outcome"
          rows="4"
          placeholder="উদাহরণ: টিকেট #4521 ওপেন করা হয়েছে, MiME টিম রিস্টোর করেছে, সার্ভিস ঠিক আছে…"
        />
        <div class="modal-actions">
          <button type="button" class="btn-outline" @click="closeComplete">বাতিল</button>
          <button type="button" class="btn-primary" :disabled="completing" @click="submitComplete">
            <i class="ti ti-circle-check"></i> সম্পন্ন করুন
          </button>
        </div>
      </div>
    </div>

    <div v-if="followUpModal.open" class="modal-backdrop" @click.self="closeFollowUp">
      <div class="modal-card followup-modal">
        <h3>নতুন ফলো-আপ টাস্ক</h3>
        <p class="modal-hint">এই ইস্যু থেকে আলাদা নতুন কাজ তৈরি করুন — মূল টাস্কের সাথে লিংক থাকবে।</p>
        <label>
          <span>শিরোনাম (ঐচ্ছিক)</span>
          <input v-model="followUpModal.title" type="text" placeholder="যেমন: MiME outage — vendor follow-up" />
        </label>
        <label>
          <span>কী করতে হবে *</span>
          <textarea
            v-model="followUpModal.content"
            rows="4"
            placeholder="নতুন টাস্কের বিবরণ লিখুন…"
          />
        </label>
        <label>
          <span>জরুরি</span>
          <select v-model="followUpModal.urgency">
            <option value="HIGH">HIGH</option>
            <option value="MEDIUM">MEDIUM</option>
            <option value="LOW">LOW</option>
          </select>
        </label>
        <div class="modal-actions">
          <button type="button" class="btn-outline" @click="closeFollowUp">বাতিল</button>
          <button type="button" class="btn-primary" :disabled="creatingFollowUp" @click="submitFollowUp">
            <i class="ti ti-plus"></i> টাস্ক তৈরি
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, reactive, watch } from 'vue'
import api from '@/api/client'
import { useAssistantStore } from '@/stores/assistantStore'
import FeedbackModal from '@/components/FeedbackModal.vue'
import ConvertActionModal from '@/components/ConvertActionModal.vue'
import { formatDateTime } from '@/utils/datetime'
import {
  ACTION_OPTIONS,
  SOURCE_CHANNEL_BN,
  suggestedActionBn,
  recommendedActions
} from '@/utils/taskLabels'

const store = useAssistantStore()
const loading = ref(false)
const repairing = ref(false)
const cleaningJunk = ref(false)
const repairingDates = ref(false)
const statusFilter = ref('all')
const search = ref('')
const urgencyFilter = ref('all')
const sourceFilter = ref('all')
const sortBy = ref('sourceReceivedAt')
const sortDir = ref('desc')
const page = ref(0)
const pageSize = ref(20)
const tasks = ref([])
const totalElements = ref(0)
const totalPages = ref(1)
const statusCounts = reactive({ all: 0 })
const taskDrafts = reactive({})
const taskUpdates = reactive({})
const updateDrafts = reactive({})
const selectedIds = ref(new Set())
const expandedId = ref(null)
const savingUpdateId = ref(null)
const completing = ref(false)
const creatingFollowUp = ref(false)

const DRAFT_STATUSES = new Set(['APPROVED', 'SENT', 'DELIVERY_PENDING'])

const tabs = [
  { id: 'all', label: 'সব' },
  { id: 'PENDING', label: 'অপেক্ষমাণ' },
  { id: 'APPROVED', label: 'আমার কাজ' },
  { id: 'SENT', label: 'পাঠানো' },
  { id: 'DELIVERY_PENDING', label: 'ডেলিভারি' },
  { id: 'COMPLETED', label: 'সম্পন্ন' }
]

const convertOpen = ref(false)
const convertTask = ref(null)
const convertActionType = ref(null)

const feedbackOpen = ref(false)
const feedbackTitle = ref('')
const feedbackUrgency = ref('')
const pendingAction = ref(null)

const completeModal = reactive({
  open: false,
  taskId: null,
  outcome: ''
})

const followUpModal = reactive({
  open: false,
  taskId: null,
  title: '',
  content: '',
  urgency: 'MEDIUM'
})

const ACTION_TYPE_LABELS_BN = {
  DO_NOW: 'আমার কাজ',
  MEETING: 'মিটিং',
  CALL: 'কল',
  ASK: 'জিজ্ঞাসা',
  EMAIL: 'ইমেইল'
}

const hasActiveFilters = computed(() =>
  search.value.trim() || urgencyFilter.value !== 'all' || sourceFilter.value !== 'all'
)

const rangeStart = computed(() =>
  totalElements.value === 0 ? 0 : page.value * pageSize.value + 1
)
const rangeEnd = computed(() =>
  Math.min((page.value + 1) * pageSize.value, totalElements.value)
)

const visiblePages = computed(() => {
  const total = totalPages.value
  const current = page.value + 1
  const pages = []
  const start = Math.max(1, current - 2)
  const end = Math.min(total, current + 2)
  for (let p = start; p <= end; p++) pages.push(p)
  return pages
})

const pageTaskIds = computed(() => tasks.value.map(t => t.id))

const selectedCount = computed(() => selectedIds.value.size)

const allPageSelected = computed(() =>
  pageTaskIds.value.length > 0 && pageTaskIds.value.every(id => selectedIds.value.has(id))
)

let searchTimer = null

onMounted(async () => {
  if (!store.contacts.length) await store.loadContacts()
  await refresh()
})

watch([statusFilter, urgencyFilter, sourceFilter, pageSize, sortBy, sortDir], () => {
  page.value = 0
  clearSelection()
  refresh()
})

watch(page, () => refresh())

watch(search, () => {
  clearTimeout(searchTimer)
  searchTimer = setTimeout(() => {
    page.value = 0
    refresh()
  }, 350)
})

function tabCount(id) {
  return statusCounts[id] ?? 0
}

async function refresh() {
  loading.value = true
  try {
    const res = await api.get('/api/tasks', {
      params: {
        status: statusFilter.value === 'all' ? undefined : statusFilter.value,
        q: search.value.trim() || undefined,
        urgency: urgencyFilter.value === 'all' ? undefined : urgencyFilter.value,
        messageSource: sourceFilter.value === 'all' ? undefined : sourceFilter.value,
        page: page.value,
        size: pageSize.value,
        sortBy: sortBy.value,
        sortDir: sortDir.value
      }
    })
    const data = res.data
    tasks.value = data.items || []
    totalElements.value = data.totalElements ?? tasks.value.length
    totalPages.value = Math.max(data.totalPages ?? 1, 1)
    if (data.counts) {
      Object.keys(statusCounts).forEach(k => delete statusCounts[k])
      Object.assign(statusCounts, data.counts)
    }
    for (const key of Object.keys(taskDrafts)) {
      delete taskDrafts[key]
    }
    const taskIds = tasks.value
      .filter(t => DRAFT_STATUSES.has(t.status))
      .map(t => t.id)
    if (taskIds.length > 0) {
      const draftsRes = await api.get('/api/drafts/by-tasks', { params: { taskIds: taskIds.join(',') } })
      for (const [id, drafts] of Object.entries(draftsRes.data)) {
        taskDrafts[id] = drafts
      }
    }
    store.tasks = tasks.value
  } finally {
    loading.value = false
  }
}

function applySearch() {
  page.value = 0
  refresh()
}

function toggleSortDir() {
  sortDir.value = sortDir.value === 'desc' ? 'asc' : 'desc'
}

function clearFilters() {
  search.value = ''
  urgencyFilter.value = 'all'
  sourceFilter.value = 'all'
  sortBy.value = 'sourceReceivedAt'
  sortDir.value = 'desc'
  page.value = 0
  refresh()
}

function setFilter(id) {
  statusFilter.value = id
  page.value = 0
  clearSelection()
}

function truncate(text, max) {
  if (!text) return '—'
  return text.length > max ? `${text.slice(0, max)}…` : text
}

function isSelected(id) {
  return selectedIds.value.has(id)
}

function toggleSelect(id) {
  const next = new Set(selectedIds.value)
  if (next.has(id)) next.delete(id)
  else next.add(id)
  selectedIds.value = next
}

function toggleSelectAllPage() {
  const next = new Set(selectedIds.value)
  if (allPageSelected.value) {
    pageTaskIds.value.forEach(id => next.delete(id))
  } else {
    pageTaskIds.value.forEach(id => next.add(id))
  }
  selectedIds.value = next
}

function selectAllOnPage() {
  const next = new Set(selectedIds.value)
  pageTaskIds.value.forEach(id => next.add(id))
  selectedIds.value = next
}

function clearSelection() {
  selectedIds.value = new Set()
  expandedId.value = null
}

async function toggleExpand(id) {
  if (expandedId.value === id) {
    expandedId.value = null
    return
  }
  expandedId.value = id
  await loadTaskUpdates(id)
}

const ACTIVE_WORK_STATUSES = new Set(['APPROVED', 'SENT', 'DELIVERY_PENDING'])

function isActiveWork(task) {
  return ACTIVE_WORK_STATUSES.has(task.status)
}

function updateTypeLabel(type) {
  const map = {
    COMMENT: 'আপডেট',
    RESULT: 'ফলাফল',
    COMPLETED: 'সম্পন্ন',
    FOLLOW_UP: 'ফলো-আপ'
  }
  return map[type] || type
}

async function loadTaskUpdates(taskId) {
  try {
    const res = await api.get(`/api/tasks/${taskId}/updates`)
    taskUpdates[taskId] = res.data || []
  } catch {
    taskUpdates[taskId] = []
  }
}

async function saveTaskUpdate(task, updateType) {
  const content = (updateDrafts[task.id] || '').trim()
  if (!content) {
    alert('কিছু লিখুন — কী করলেন বা কী পেলেন।')
    return
  }
  savingUpdateId.value = task.id
  try {
    await api.post(`/api/tasks/${task.id}/updates`, { updateType, content })
    updateDrafts[task.id] = ''
    await loadTaskUpdates(task.id)
    if (updateType === 'RESULT') {
      task.outcomeSummary = content
    }
  } catch (e) {
    alert(e.response?.data?.message || e.message || 'সংরক্ষণ ব্যর্থ')
  } finally {
    savingUpdateId.value = null
  }
}

function openComplete(task) {
  completeModal.open = true
  completeModal.taskId = task.id
  completeModal.outcome = task.outcomeSummary || updateDrafts[task.id] || ''
}

function closeComplete() {
  completeModal.open = false
  completeModal.taskId = null
  completeModal.outcome = ''
}

async function submitComplete() {
  if (!completeModal.taskId) return
  completing.value = true
  try {
    const outcome = completeModal.outcome.trim()
    await api.post(`/api/tasks/${completeModal.taskId}/complete`, outcome ? { outcome } : {})
    closeComplete()
    await refresh()
    await store.loadTasks()
  } catch (e) {
    alert(e.response?.data?.message || e.message || 'সম্পন্ন করা যায়নি')
  } finally {
    completing.value = false
  }
}

function openFollowUp(task) {
  followUpModal.open = true
  followUpModal.taskId = task.id
  followUpModal.title = ''
  followUpModal.content = updateDrafts[task.id] || ''
  followUpModal.urgency = task.urgency || 'MEDIUM'
}

function closeFollowUp() {
  followUpModal.open = false
  followUpModal.taskId = null
  followUpModal.title = ''
  followUpModal.content = ''
  followUpModal.urgency = 'MEDIUM'
}

async function submitFollowUp() {
  const content = followUpModal.content.trim()
  if (!content) {
    alert('নতুন টাস্কের বিবরণ লিখুন।')
    return
  }
  creatingFollowUp.value = true
  try {
    const res = await api.post(`/api/tasks/${followUpModal.taskId}/follow-up`, {
      title: followUpModal.title.trim() || undefined,
      content,
      urgency: followUpModal.urgency
    })
    await loadTaskUpdates(followUpModal.taskId)
    closeFollowUp()
    alert(`নতুন ফলো-আপ টাস্ক #${res.data.id} তৈরি হয়েছে — অপেক্ষমাণ তালিকায় দেখুন।`)
    await refresh()
    await store.loadTasks()
  } catch (e) {
    alert(e.response?.data?.message || e.message || 'টাস্ক তৈরি ব্যর্থ')
  } finally {
    creatingFollowUp.value = false
  }
}

async function bulkDismiss() {
  const ids = [...selectedIds.value]
  if (!ids.length) return
  if (!confirm(`${ids.length} টি টাস্ক বাতিল করবেন?`)) return
  const res = await api.post('/api/tasks/bulk/dismiss', { taskIds: ids })
  const data = res.data
  alert(`${data.succeeded} টি বাতিল হয়েছে${data.failed ? `, ${data.failed} টি ব্যর্থ` : ''}।`)
  clearSelection()
  await refresh()
  await store.loadTasks()
}

async function bulkComplete() {
  const ids = [...selectedIds.value]
  if (!ids.length) return
  if (!confirm(`${ids.length} টি টাস্ক সম্পন্ন চিহ্নিত করবেন?`)) return
  const res = await api.post('/api/tasks/bulk/complete', { taskIds: ids })
  const data = res.data
  alert(`${data.succeeded} টি সম্পন্ন হয়েছে${data.failed ? `, ${data.failed} টি ব্যর্থ` : ''}।`)
  clearSelection()
  await refresh()
  await store.loadTasks()
}

function messageLink(task) {
  if (!task?.messageRecordId) return null
  if (task.messageSource === 'JIRA') return null
  const prefix = task.messageSource === 'WHATSAPP' ? 'wa' : 'email'
  return { name: 'inbox', query: { message: `${prefix}-${task.messageRecordId}` } }
}

function jiraLink(task) {
  if (!task?.jiraIssueKey) return null
  const site = store.jira.siteUrl?.replace(/\/$/, '')
  if (site) return `${site}/browse/${task.jiraIssueKey}`
  const match = task.actionDetail?.match(/https?:\/\/[^\s]+/)
  return match ? match[0] : null
}

function sourceIcon(source) {
  if (source === 'WHATSAPP') return 'ti ti-brand-whatsapp'
  if (source === 'JIRA') return 'ti ti-brand-jira'
  return 'ti ti-mail'
}

function actionOptionsFor(task) {
  const rec = new Set(recommendedActions(task.suggestedAction))
  return ACTION_OPTIONS.map(opt => ({ ...opt, recommended: rec.has(opt.id) }))
}

function openConvertWithAction(task, actionType) {
  convertTask.value = task
  convertActionType.value = actionType
  convertOpen.value = true
}

function closeConvert() {
  convertOpen.value = false
  convertActionType.value = null
}

async function onConverted(result) {
  const messages = {
    DO_NOW: 'আমার কাজ তৈরি হয়েছে — ক্যালেন্ডারে দেখুন এবং নির্ধারিত সময়ে নোটিফিকেশন পাবেন।',
    MEETING: 'আমার কাজ তৈরি হয়েছে — মিটিং ক্যালেন্ডারে যোগ হয়েছে।',
    CALL: 'আমার কাজ তৈরি হয়েছে — কল ক্যালেন্ডারে শিডিউল হয়েছে।',
    ASK: 'আমার কাজ তৈরি হয়েছে — ক্যালেন্ডারে সময় দেখুন এবং বার্তা ড্রাফট প্রস্তুত।',
    EMAIL: 'আমার কাজ তৈরি হয়েছে — ক্যালেন্ডারে সময় দেখুন এবং ইমেইল ড্রাফট সংরক্ষিত।'
  }
  const type = result?.task?.actionType
  if (type && messages[type]) alert(messages[type])
  if (result?.drafts?.length && result?.task?.id) {
    taskDrafts[result.task.id] = result.drafts
  }
  await refresh()
  await store.loadTasks()
}

function actionTypeLabel(type) {
  return ACTION_TYPE_LABELS_BN[type] || type?.replace(/_/g, ' ')
}

function actionIcon(type) {
  const map = {
    DO_NOW: 'ti-bolt',
    MEETING: 'ti-calendar-event',
    CALL: 'ti-phone',
    ASK: 'ti-message-circle',
    EMAIL: 'ti-mail'
  }
  return map[type] || 'ti-checkbox'
}

function myActionWhen(task) {
  if (task.reminderAt) return formatTime(task.reminderAt)
  return null
}

function sourceChannelBn(source) {
  return SOURCE_CHANNEL_BN[source] || source || 'বার্তা'
}

function sourceDate(task) {
  return task.sourceReceivedAt || task.createdAt
}

function copyDraft(draft) {
  navigator.clipboard.writeText(draft.body || '')
  alert('ড্রাফট কপি হয়েছে — ইমেইল ক্লায়েন্টে পেস্ট করুন।')
}

async function sendDelegation(taskId, draftId) {
  if (!confirm('এই বার্তা ম্যানুয়ালি পাঠাবেন?')) return
  await api.post(`/api/tasks/${taskId}/send-delegation/${draftId}`)
  await refresh()
}

async function dismiss(id) {
  const task = tasks.value.find(t => t.id === id)
  pendingAction.value = { type: 'dismiss', id }
  feedbackTitle.value = 'টাস্ক বাতিল — কেন?'
  feedbackUrgency.value = task?.urgency
  feedbackOpen.value = true
}

async function onFeedbackConfirm(feedback) {
  feedbackOpen.value = false
  const action = pendingAction.value
  if (!action) return
  if (action.type === 'dismiss') {
    await store.dismissTask(action.id, feedback)
  }
  pendingAction.value = null
  await refresh()
  await store.loadTasks()
}

async function onFeedbackSkip() {
  feedbackOpen.value = false
  const action = pendingAction.value
  if (!action) return
  if (action.type === 'dismiss') {
    await store.dismissTask(action.id)
  }
  pendingAction.value = null
  await refresh()
  await store.loadTasks()
}

function formatTime(iso) {
  return formatDateTime(iso)
}

async function repairAttribution() {
  repairing.value = true
  try {
    const res = await api.post('/api/tasks/repair-attribution')
    alert(`Fixed ${res.data.tasksFixed} tasks and ${res.data.messagesFixed} message summaries.`)
    await refresh()
    await store.loadTasks()
  } finally {
    repairing.value = false
  }
}

async function cleanupApiErrors() {
  if (!confirm('Remove junk tasks created from Claude API rate-limit or error responses?')) return
  cleaningJunk.value = true
  try {
    const res = await api.post('/api/tasks/cleanup-api-errors')
    const n = res.data.dismissed || 0
    const cleared = (res.data.taskSummariesCleared || 0)
      + (res.data.emailSummariesCleared || 0)
      + (res.data.whatsappSummariesCleared || 0)
    alert(
      cleared || n
        ? `Cleaned ${cleared} junk summary field(s) and dismissed ${n} bad task(s).`
        : 'No junk API error data found.'
    )
    await refresh()
    await store.loadTasks()
  } catch (e) {
    alert(e.response?.data?.message || e.message || 'Cleanup failed')
  } finally {
    cleaningJunk.value = false
  }
}

async function repairDates() {
  repairingDates.value = true
  try {
    let page = 0
    let totalFixed = 0
    let totalTasks = 0
    let exchangeSkipped = false
    let hasMore = true
    while (hasMore) {
      const res = await api.post(`/api/messages/repair-dates?page=${page}&size=50`)
      totalFixed += res.data.emailsFixed || 0
      totalTasks = Math.max(totalTasks, res.data.tasksFixed || 0)
      exchangeSkipped = exchangeSkipped || res.data.exchangeSkipped === true
      hasMore = res.data.hasMore === true
      page = res.data.nextPage ?? page + 1
    }
    const msg = exchangeSkipped
      ? `Synced ${totalTasks} task dates from stored messages. Enable Exchange to fix email dates from server.`
      : `Fixed ${totalFixed} email dates and ${totalTasks} task dates from original message times.`
    alert(msg)
    await refresh()
    await store.loadTasks()
  } catch (e) {
    alert(e.response?.data?.message || e.message || 'Date repair failed')
  } finally {
    repairingDates.value = false
  }
}
</script>

<style scoped>
.tasks-view { max-width: 1200px; }
.bulk-bar {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  flex-wrap: wrap;
  padding: 0.65rem 0.85rem;
  margin-bottom: 0.75rem;
  border: 1px solid var(--accent);
  border-radius: 8px;
  background: #eff6ff;
}
.bulk-count { font-size: 0.88rem; margin-right: 0.25rem; }
.task-table-wrap { overflow-x: auto; border: 1px solid var(--border); border-radius: 10px; background: var(--surface); }
.task-table { width: 100%; border-collapse: collapse; font-size: 0.84rem; }
.task-table th {
  text-align: left;
  padding: 0.6rem 0.65rem;
  font-size: 0.72rem;
  font-weight: 700;
  text-transform: uppercase;
  letter-spacing: 0.03em;
  color: var(--muted);
  border-bottom: 1px solid var(--border);
  background: var(--bg);
  white-space: nowrap;
}
.task-table td { padding: 0.55rem 0.65rem; border-bottom: 1px solid var(--border); vertical-align: middle; }
.task-row { cursor: pointer; }
.task-row:hover { background: var(--bg); }
.task-row.selected { background: #eff6ff; }
.task-row.expanded { background: #f8fafc; }
.col-check { width: 2.25rem; text-align: center; }
.col-date { white-space: nowrap; font-size: 0.8rem; color: var(--muted); }
.col-sender { min-width: 120px; max-width: 160px; }
.sender-cell { display: inline-flex; align-items: center; gap: 0.3rem; flex-wrap: wrap; }
.jira-key-badge {
  font-size: 0.72rem;
  font-weight: 600;
  color: var(--muted);
  background: var(--bg);
  padding: 0.1rem 0.35rem;
  border-radius: 4px;
}
.col-summary { max-width: 280px; }
.col-suggest { font-size: 0.78rem; color: var(--muted); white-space: nowrap; }
.col-actions { width: 7rem; white-space: nowrap; }
.btn-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 1.75rem;
  height: 1.75rem;
  border: 1px solid var(--border);
  border-radius: 6px;
  background: var(--surface);
  color: var(--text);
  cursor: pointer;
  text-decoration: none;
  margin-left: 0.2rem;
}
.btn-icon:hover { border-color: var(--accent); color: var(--accent); }
.urgency-tag {
  font-size: 0.68rem;
  font-weight: 700;
  padding: 0.12rem 0.45rem;
  border-radius: 999px;
  text-transform: uppercase;
}
.urgency-tag.u-high { background: #fee2e2; color: #991b1b; }
.urgency-tag.u-medium { background: #fef3c7; color: #92400e; }
.urgency-tag.u-low { background: #e5e7eb; color: #4b5563; }
.status-badge.pending { background: #fef3c7; color: #92400e; }
.status-badge.approved { background: #dcfce7; color: #166534; }
.status-badge.completed { background: #e5e7eb; color: #374151; }
.status-badge.dismissed { background: #fee2e2; color: #991b1b; }
.task-detail-row td { padding: 0; background: var(--bg); }
.task-detail-panel { padding: 0.85rem 1rem 1rem; }
.row-actions { display: flex; gap: 0.5rem; margin-top: 0.5rem; }
.toolbar { display: flex; align-items: center; gap: 1rem; flex-wrap: wrap; margin-bottom: 0.75rem; }
.intro { margin: 0; color: var(--muted); font-size: 0.9rem; flex: 1; min-width: 0; }
.filter-tabs { display: flex; gap: 0.35rem; flex-wrap: wrap; margin-bottom: 0.85rem; }
.filter-tab {
  display: inline-flex;
  align-items: center;
  gap: 0.35rem;
  padding: 0.35rem 0.75rem;
  border-radius: 999px;
  border: 1px solid var(--border);
  background: var(--surface);
  cursor: pointer;
  font-size: 0.8rem;
  font-family: inherit;
}
.filter-tab.active { background: var(--accent); color: #fff; border-color: var(--accent); }
.tab-count {
  min-width: 1.25rem;
  padding: 0.05rem 0.35rem;
  border-radius: 999px;
  background: rgba(0,0,0,0.08);
  font-size: 0.72rem;
  font-weight: 700;
  text-align: center;
}
.filter-tab.active .tab-count { background: rgba(255,255,255,0.25); }
.filters-bar { display: flex; flex-wrap: wrap; gap: 0.65rem; align-items: flex-end; margin-bottom: 0.35rem; }
.search-field {
  flex: 1;
  min-width: 200px;
  display: flex;
  align-items: center;
  gap: 0.4rem;
  padding: 0.45rem 0.65rem;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: var(--surface);
}
.search-field input { border: none; background: transparent; flex: 1; font-family: inherit; outline: none; }
.filter-field { display: flex; flex-direction: column; gap: 0.2rem; font-size: 0.75rem; color: var(--muted); }
.filter-field select {
  padding: 0.4rem 0.55rem;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: var(--surface);
  font-family: inherit;
}
.btn-clear, .btn-sort-toggle {
  padding: 0.4rem 0.65rem;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: var(--surface);
  cursor: pointer;
  font-family: inherit;
  font-size: 0.8rem;
}
.btn-sort-toggle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 2.25rem;
  height: 2.1rem;
  font-size: 1.1rem;
  color: var(--accent);
}
.btn-sort-toggle:hover { border-color: var(--accent); background: var(--bg); }
.filter-summary { margin: 0 0 1rem; font-size: 0.82rem; color: var(--muted); }
.task-section { margin-bottom: 0.85rem; padding-bottom: 0.85rem; border-bottom: 1px solid var(--border); }
.task-detail-panel .task-section:last-of-type { border-bottom: none; }
.section-label {
  margin: 0 0 0.4rem;
  font-size: 0.78rem;
  font-weight: 700;
  text-transform: uppercase;
  letter-spacing: 0.03em;
  color: var(--accent);
}
.section-body { margin: 0; font-size: 0.92rem; line-height: 1.55; color: var(--text); }
.bn-text { font-family: inherit; }
.source-link { display: block; text-decoration: none; color: inherit; border-radius: 8px; padding: 0.35rem; margin: -0.35rem; }
.source-link.clickable:hover { background: var(--bg); }
.source-row { display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem; font-size: 0.88rem; }
.source-channel { display: inline-flex; align-items: center; gap: 0.3rem; font-weight: 600; }
.source-name { font-weight: 600; }
.source-id { color: var(--muted); font-size: 0.82rem; }
.source-date { margin-top: 0.35rem; font-size: 0.82rem; color: var(--muted); display: flex; align-items: center; gap: 0.3rem; }
.open-source {
  display: inline-flex;
  align-items: center;
  gap: 0.25rem;
  margin-top: 0.35rem;
  font-size: 0.78rem;
  color: var(--accent);
  font-weight: 600;
}
.suggestion-tag {
  display: inline-block;
  margin-bottom: 0.4rem;
  padding: 0.2rem 0.55rem;
  border-radius: 999px;
  background: #fef3c7;
  color: #92400e;
  font-size: 0.78rem;
  font-weight: 600;
}
.my-action-section { background: #f0fdf4; margin: 0 -0.25rem; padding: 0.75rem 0.85rem; border-radius: 8px; border-bottom: none; }
.my-action-card { display: flex; flex-direction: column; gap: 0.35rem; }
.my-action-type { display: inline-flex; align-items: center; gap: 0.35rem; font-weight: 700; font-size: 0.9rem; color: #166534; }
.my-action-what { margin: 0; font-size: 0.92rem; }
.my-action-when { margin: 0; font-size: 0.85rem; color: var(--muted); display: flex; align-items: center; gap: 0.3rem; }
.my-action-section .calendar-link {
  display: inline-flex;
  align-items: center;
  gap: 0.3rem;
  font-size: 0.82rem;
  font-weight: 600;
  color: var(--accent);
  text-decoration: none;
}
.action-options { display: grid; grid-template-columns: repeat(auto-fill, minmax(130px, 1fr)); gap: 0.45rem; }
.action-option {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 0.1rem;
  padding: 0.55rem 0.65rem;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: var(--bg);
  cursor: pointer;
  font-family: inherit;
  text-align: left;
  position: relative;
  z-index: 1;
}
.action-option:hover { border-color: var(--accent); }
.action-option.recommended { border-color: var(--accent); background: #eff6ff; }
.action-option i { color: var(--accent); font-size: 1rem; }
.opt-label { font-size: 0.82rem; font-weight: 600; }
.opt-hint { font-size: 0.72rem; color: var(--muted); }
.reminder { font-size: 0.8rem; color: var(--muted); display: flex; align-items: center; gap: 0.35rem; margin-bottom: 0.75rem; }
.action-type-badge { font-size: 0.7rem; font-weight: 600; padding: 0.15rem 0.5rem; border-radius: 999px; background: #dbeafe; color: #1d4ed8; }
.linked-item { display: flex; align-items: center; gap: 0.35rem; font-size: 0.85rem; margin-bottom: 0.5rem; }
.delegation-drafts { margin: 0.5rem 0; font-size: 0.85rem; }
.delegation-row { display: flex; justify-content: space-between; align-items: center; gap: 0.5rem; padding: 0.35rem 0; }
.btn-sm { font-size: 0.8rem; padding: 0.3rem 0.6rem; }
.actions { display: flex; gap: 0.5rem; margin-top: 0.5rem; }
.status-badge { font-size: 0.7rem; font-weight: 700; padding: 0.15rem 0.5rem; border-radius: 999px; background: var(--bg); }
.empty, .loading { padding: 2rem; text-align: center; color: var(--muted); }
.pagination-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 0.75rem;
  padding: 0.85rem 0 0;
  margin-top: 0.5rem;
  border-top: 1px solid var(--border);
}
.pagination-info { font-size: 0.85rem; color: var(--muted); }
.pagination-controls { display: flex; align-items: center; gap: 0.35rem; flex-wrap: wrap; }
.page-size { display: flex; align-items: center; gap: 0.35rem; font-size: 0.8rem; color: var(--muted); }
.page-size select { padding: 0.25rem 0.4rem; border: 1px solid var(--border); border-radius: 6px; font-family: inherit; }
.btn-page {
  min-width: 2rem;
  height: 2rem;
  border: 1px solid var(--border);
  border-radius: 6px;
  background: var(--surface);
  cursor: pointer;
  font-family: inherit;
  font-size: 0.82rem;
}
.btn-page:disabled { opacity: 0.4; cursor: not-allowed; }
.btn-page.active { background: var(--accent); color: #fff; border-color: var(--accent); }
.work-log-section { background: #fffbeb; margin: 0 -0.25rem; padding: 0.75rem 0.85rem; border-radius: 8px; }
.outcome-summary { margin: 0 0 0.65rem; font-size: 0.9rem; line-height: 1.5; }
.update-timeline { display: flex; flex-direction: column; gap: 0.55rem; margin-bottom: 0.75rem; max-height: 220px; overflow-y: auto; }
.update-item { border: 1px solid var(--border); border-radius: 8px; padding: 0.5rem 0.65rem; background: var(--surface); }
.update-meta { display: flex; justify-content: space-between; gap: 0.5rem; font-size: 0.75rem; color: var(--muted); margin-bottom: 0.25rem; }
.update-type { font-weight: 700; color: #92400e; }
.update-body { margin: 0; font-size: 0.88rem; line-height: 1.45; white-space: pre-wrap; }
.work-log-form textarea {
  width: 100%;
  padding: 0.55rem 0.65rem;
  border: 1px solid var(--border);
  border-radius: 8px;
  font-family: inherit;
  font-size: 0.88rem;
  resize: vertical;
  margin-bottom: 0.45rem;
}
.work-log-actions { display: flex; gap: 0.45rem; flex-wrap: wrap; }
.row-actions { display: flex; gap: 0.45rem; flex-wrap: wrap; margin-top: 0.65rem; }
.modal-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.45);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 1200;
  padding: 1rem;
}
.modal-card {
  width: min(520px, 96vw);
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 1rem 1.1rem;
  box-shadow: 0 12px 40px rgba(0, 0, 0, 0.15);
}
.modal-card h3 { margin: 0 0 0.35rem; font-size: 1.05rem; }
.modal-hint { margin: 0 0 0.75rem; font-size: 0.84rem; color: var(--muted); line-height: 1.45; }
.modal-card label { display: flex; flex-direction: column; gap: 0.3rem; margin-bottom: 0.65rem; font-size: 0.82rem; font-weight: 600; }
.modal-card input,
.modal-card textarea,
.modal-card select {
  padding: 0.5rem 0.65rem;
  border: 1px solid var(--border);
  border-radius: 8px;
  font-family: inherit;
  font-weight: 400;
}
.modal-actions { display: flex; justify-content: flex-end; gap: 0.5rem; margin-top: 0.75rem; }
</style>
