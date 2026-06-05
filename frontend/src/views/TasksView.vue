<template>
  <div class="tasks-view">
    <div class="toolbar">
      <p class="intro">Tasks prepare delegation drafts only — you send manually from Outbox or Inbox.</p>
      <div class="filter-tabs">
        <button
          v-for="tab in tabs"
          :key="tab.id"
          class="filter-tab"
          :class="{ active: statusFilter === tab.id }"
          @click="setFilter(tab.id)"
        >
          {{ tab.label }}
        </button>
      </div>
      <button class="btn-refresh" :disabled="loading" @click="refresh">
        <i class="ti ti-refresh"></i> Refresh
      </button>
      <button class="btn-outline" :disabled="repairing" @click="repairAttribution">
        <i class="ti ti-user-check"></i> Fix sender labels
      </button>
    </div>

    <div v-if="loading" class="loading">Loading tasks…</div>

    <div v-else class="task-list">
      <div v-for="task in filteredTasks" :key="task.id" class="task-card" :class="task.status.toLowerCase()">
        <div class="task-header">
          <span class="urgency-tag" :class="`u-${(task.urgency || 'medium').toLowerCase()}`">
            {{ task.urgency || 'MEDIUM' }}
          </span>
          <span class="status-badge">{{ task.status }}</span>
        </div>
        <div v-if="task.sourceSenderName" class="sender-row">
          <i class="ti ti-user"></i>
          <span>{{ task.sourceSenderName }}</span>
          <span v-if="task.senderMatchReason" class="match-reason">{{ formatMatchReason(task.senderMatchReason) }}</span>
        </div>
        <h3>{{ task.title }}</h3>
        <p v-if="task.actionDetail" class="detail">{{ task.actionDetail }}</p>
        <div v-if="decisionSteps(task).length" class="decision-trace">
          <div class="trace-label"><i class="ti ti-route"></i> How this decision was made</div>
          <ol>
            <li v-for="(step, i) in decisionSteps(task)" :key="i">{{ step }}</li>
          </ol>
        </div>
        <div v-if="task.reminderAt" class="reminder">
          <i class="ti ti-bell"></i>
          {{ task.reminderLabel || 'Reminder' }} — {{ formatTime(task.reminderAt) }}
        </div>
        <div v-if="taskDrafts[task.id]?.length" class="delegation-drafts">
          <div v-for="d in taskDrafts[task.id]" :key="d.id" class="delegation-row">
            <span>{{ d.recipientName }} ({{ d.channel }}) — {{ d.status }}</span>
            <button
              v-if="d.channel === 'WHATSAPP' && d.status !== 'SENT'"
              class="btn-primary btn-sm"
              @click="sendDelegation(task.id, d.id)"
            >
              Send manually
            </button>
          </div>
        </div>
        <div class="actions" v-if="task.status === 'PENDING'">
          <button class="btn-primary" @click="approve(task.id)"><i class="ti ti-check"></i> Prepare drafts</button>
          <button class="btn-dismiss" @click="dismiss(task.id)"><i class="ti ti-x"></i> Dismiss</button>
        </div>
        <div class="actions" v-else-if="task.status === 'APPROVED' || task.status === 'SENT'">
          <button class="btn-outline" @click="complete(task.id)"><i class="ti ti-circle-check"></i> Complete</button>
        </div>
      </div>
      <div v-if="filteredTasks.length === 0" class="empty">No tasks in this filter.</div>
    </div>

    <FeedbackModal
      :open="feedbackOpen"
      :title="feedbackTitle"
      :original-urgency="feedbackUrgency"
      @confirm="onFeedbackConfirm"
      @skip="onFeedbackSkip"
    />
  </div>
</template>

<script setup>
import { ref, computed, onMounted, reactive } from 'vue'
import api from '@/api/client'
import { useAssistantStore } from '@/stores/assistantStore'
import FeedbackModal from '@/components/FeedbackModal.vue'

const store = useAssistantStore()
const loading = ref(false)
const repairing = ref(false)
const statusFilter = ref('all')
const taskDrafts = reactive({})

const tabs = [
  { id: 'all', label: 'All' },
  { id: 'PENDING', label: 'Pending' },
  { id: 'APPROVED', label: 'Approved' },
  { id: 'SENT', label: 'Sent' },
  { id: 'DELIVERY_PENDING', label: 'Delivery pending' },
  { id: 'COMPLETED', label: 'Completed' }
]

const feedbackOpen = ref(false)
const feedbackTitle = ref('')
const feedbackUrgency = ref('')
const pendingAction = ref(null)

const filteredTasks = computed(() => {
  if (statusFilter.value === 'all') return store.tasks
  return store.tasks.filter(t => t.status === statusFilter.value)
})

onMounted(refresh)

async function refresh() {
  loading.value = true
  await store.loadTasks()
  for (const task of store.tasks) {
    const res = await api.get(`/api/drafts/task/${task.id}`)
    taskDrafts[task.id] = res.data
  }
  loading.value = false
}

function setFilter(id) {
  statusFilter.value = id
}

async function approve(id) {
  const task = store.tasks.find(t => t.id === id)
  pendingAction.value = { type: 'approve', id }
  feedbackTitle.value = 'Approve task — feedback'
  feedbackUrgency.value = task?.urgency
  feedbackOpen.value = true
}

async function sendDelegation(taskId, draftId) {
  if (!confirm('Send this delegation message manually?')) return
  await api.post(`/api/tasks/${taskId}/send-delegation/${draftId}`)
  await refresh()
}

async function dismiss(id) {
  const task = store.tasks.find(t => t.id === id)
  pendingAction.value = { type: 'dismiss', id }
  feedbackTitle.value = 'Dismiss task — why?'
  feedbackUrgency.value = task?.urgency
  feedbackOpen.value = true
}

async function onFeedbackConfirm(feedback) {
  feedbackOpen.value = false
  const action = pendingAction.value
  if (!action) return
  if (action.type === 'approve') {
    await store.approveTaskById(action.id, feedback)
  } else {
    await store.dismissTask(action.id, feedback)
  }
  pendingAction.value = null
  await refresh()
}

async function onFeedbackSkip() {
  feedbackOpen.value = false
  const action = pendingAction.value
  if (!action) return
  if (action.type === 'approve') {
    await store.approveTaskById(action.id)
  } else {
    await store.dismissTask(action.id)
  }
  pendingAction.value = null
  await refresh()
}

async function complete(id) {
  await store.completeTask(id)
}

function formatTime(iso) {
  if (!iso) return ''
  return new Date(iso).toLocaleString()
}

function formatMatchReason(reason) {
  const map = {
    exact_match: 'Exact contact match',
    display_name_match: 'Name matched contact',
    unknown_sender: 'Unknown sender',
    internal_unknown_p3: 'Internal email, unclassified',
    no_match: 'No contact match'
  }
  return map[reason] || reason?.replace(/_/g, ' ') || ''
}

function decisionSteps(task) {
  if (!task.decisionRationale) return []
  try {
    const parsed = JSON.parse(task.decisionRationale)
    return parsed.steps || []
  } catch {
    return []
  }
}

async function repairAttribution() {
  repairing.value = true
  try {
    const res = await api.post('/api/tasks/repair-attribution')
    alert(`Fixed ${res.data.tasksFixed} tasks and ${res.data.messagesFixed} message summaries.`)
    await refresh()
  } finally {
    repairing.value = false
  }
}
</script>

<style scoped>
.tasks-view { max-width: 720px; }
.toolbar { display: flex; align-items: center; gap: 1rem; flex-wrap: wrap; margin-bottom: 1.25rem; }
.intro { margin: 0; color: var(--muted); font-size: 0.9rem; flex: 1; }
.filter-tabs { display: flex; gap: 0.35rem; }
.filter-tab { padding: 0.35rem 0.75rem; border-radius: 999px; border: 1px solid var(--border); background: var(--surface); cursor: pointer; font-size: 0.8rem; font-family: inherit; }
.filter-tab.active { background: var(--accent); color: #fff; border-color: var(--accent); }
.task-list { display: flex; flex-direction: column; gap: 0.75rem; }
.task-card { background: var(--surface); border: 1px solid var(--border); border-radius: 10px; padding: 1rem 1.25rem; }
.task-header { display: flex; gap: 0.5rem; margin-bottom: 0.5rem; }
.task-card h3 { margin: 0 0 0.35rem; font-size: 1rem; }
.detail { color: var(--muted); font-size: 0.875rem; margin: 0 0 0.5rem; }
.sender-row { display: flex; align-items: center; gap: 0.4rem; font-size: 0.82rem; color: var(--muted); margin-bottom: 0.35rem; flex-wrap: wrap; }
.match-reason { font-size: 0.72rem; padding: 0.1rem 0.45rem; border-radius: 999px; background: var(--bg); border: 1px solid var(--border); }
.decision-trace { margin: 0.5rem 0 0.75rem; padding: 0.65rem 0.85rem; background: var(--bg); border-radius: 8px; font-size: 0.82rem; }
.trace-label { font-weight: 600; margin-bottom: 0.35rem; display: flex; align-items: center; gap: 0.35rem; }
.decision-trace ol { margin: 0; padding-left: 1.2rem; color: var(--muted); }
.decision-trace li { margin-bottom: 0.25rem; }
.reminder { font-size: 0.8rem; color: var(--muted); display: flex; align-items: center; gap: 0.35rem; margin-bottom: 0.75rem; }
.delegation-drafts { margin: 0.5rem 0; font-size: 0.85rem; }
.delegation-row { display: flex; justify-content: space-between; align-items: center; gap: 0.5rem; padding: 0.35rem 0; }
.btn-sm { font-size: 0.8rem; padding: 0.3rem 0.6rem; }
.actions { display: flex; gap: 0.5rem; }
.status-badge { font-size: 0.7rem; font-weight: 700; padding: 0.15rem 0.5rem; border-radius: 999px; background: var(--bg); }
.empty, .loading { padding: 2rem; text-align: center; color: var(--muted); }
</style>
