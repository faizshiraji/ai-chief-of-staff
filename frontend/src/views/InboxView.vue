<template>
  <div class="inbox-view">
    <!-- Toolbar -->
    <div class="toolbar">
      <div class="filter-tabs">
        <button
          v-for="tab in filterTabs"
          :key="tab.id"
          class="filter-tab"
          :class="{ active: store.sourceFilter === tab.id }"
          @click="store.sourceFilter = tab.id"
        >
          <i :class="tab.icon"></i>
          {{ tab.label }}
          <span class="tab-count">{{ tab.count }}</span>
        </button>
      </div>
      <button class="btn-refresh" :disabled="store.refreshing" @click="store.loadStoredMessages()">
        <i class="ti" :class="store.refreshing ? 'ti-loader animate-spin' : 'ti-refresh'"></i>
        Refresh
      </button>
    </div>

    <!-- Header stats -->
    <div class="stats-row">
      <div class="stat-card">
        <span class="stat-label">Stored messages</span>
        <span class="stat-val">{{ store.messageStats.totalCount }}</span>
      </div>
      <div class="stat-card">
        <span class="stat-label">Email / WhatsApp</span>
        <span class="stat-val">{{ store.messageStats.emailCount }} / {{ store.messageStats.whatsappCount }}</span>
      </div>
      <div class="stat-card">
        <span class="stat-label">Pending review</span>
        <span class="stat-val">{{ store.pendingCount }}</span>
      </div>
      <div class="stat-card">
        <span class="stat-label">AI cost (total)</span>
        <span class="stat-val">${{ store.apiStats.todayCostUsd.toFixed(4) }}</span>
      </div>
    </div>

    <!-- Loading -->
    <div v-if="store.loading" class="loading-state">
      <i class="ti ti-loader animate-spin"></i> Loading from database…
    </div>

    <!-- Message list -->
    <div v-else class="message-list">
      <div
        v-for="msg in store.sortedMessages"
        :key="msg.id"
        class="msg-card"
        :class="[`urgency-${(msg.urgency || 'medium').toLowerCase()}`, msg.status, { selected: selectedId === msg.id }]"
        :data-message-id="msg.id"
        @click="selectedId = selectedId === msg.id ? null : msg.id"
      >
        <div class="msg-header">
          <div class="avatar" :class="avatarClass(msg)">
            {{ initials(msg.originalMessage?.senderName) }}
          </div>
          <div class="msg-meta">
            <div class="sender-name">
              {{ msg.originalMessage?.senderName || 'Unknown' }}
              <span class="source-badge">
                <i :class="sourceIcon(msg.originalMessage?.source)"></i>
                {{ msg.originalMessage?.source }}
              </span>
            </div>
            <div v-if="msg.originalMessage?.subject" class="msg-subject">{{ msg.originalMessage.subject }}</div>
            <div class="msg-time">{{ formatTime(msg.createdAt) }}</div>
          </div>
          <span class="urgency-tag" :class="`u-${(msg.urgency || 'medium').toLowerCase()}`">
            {{ msg.urgency || 'MEDIUM' }}
          </span>
          <span v-if="msg.routedTo === 'RULE_SKIP'" class="skip-badge" title="Skipped by rule">
            skipped by rule{{ msg.skipReason ? ': ' + msg.skipReason : '' }}
          </span>
          <span v-else-if="msg.routedTo === 'ML'" class="ml-badge" title="ML routed">ML</span>
        </div>

        <div class="msg-preview">{{ previewText(msg) }}</div>

        <Transition name="slide">
          <div v-if="selectedId === msg.id" class="ai-panel">
            <div class="ai-header">
              <i class="ti ti-brain"></i>
              <span>AI analysis</span>
              <span class="model-badge">{{ msg.modelUsed || 'pending' }}</span>
            </div>

            <div v-if="msg.summary" class="ai-summary">{{ msg.summary }}</div>
            <div v-else class="ai-summary muted">Analysis pending or not available.</div>

            <div v-if="msg.senderMatchReason || decisionSteps(msg).length" class="decision-trace">
              <div class="trace-label"><i class="ti ti-route"></i> Decision trace</div>
              <div v-if="msg.senderMatchReason" class="trace-meta">
                Sender match: {{ formatMatchReason(msg.senderMatchReason) }}
              </div>
              <ol v-if="decisionSteps(msg).length">
                <li v-for="(step, i) in decisionSteps(msg)" :key="i">{{ step }}</li>
              </ol>
            </div>

            <div v-if="msg.actionDetail" class="ai-action">
              <div class="ai-label">Suggested action</div>
              <div>{{ msg.suggestedAction }} — {{ msg.actionDetail }}</div>
            </div>

            <!-- Data-science metrics -->
            <div class="ds-metrics">
              <div class="ds-chip"><i class="ti ti-star"></i> P{{ msg.senderPriority || 3 }}</div>
              <div v-if="msg.inputTokens" class="ds-chip"><i class="ti ti-coin"></i> {{ msg.inputTokens }} in / {{ msg.outputTokens }} out tokens</div>
              <div v-if="msg.estimatedCostUsd" class="ds-chip"><i class="ti ti-currency-dollar"></i> ${{ Number(msg.estimatedCostUsd).toFixed(6) }}</div>
              <div v-if="msg.processingLatencyMs" class="ds-chip"><i class="ti ti-clock"></i> {{ msg.processingLatencyMs }}ms</div>
            </div>

            <div v-if="msg.delegateName" class="delegate-card">
              <div class="ai-label">Delegate to</div>
              <div class="delegate-info">
                <span class="delegate-avatar">{{ initials(msg.delegateName) }}</span>
                <div>
                  <div class="delegate-name">{{ msg.delegateName }}</div>
                  <div class="delegate-msg">"{{ msg.delegateMessage }}"</div>
                </div>
              </div>
            </div>

            <div v-if="replyDraft(msg)" class="draft-reply">
              <div class="ai-label">Draft reply <span class="draft-hint">(edit, then send manually)</span></div>
              <textarea
                v-model="draftEdits[replyDraft(msg).id]"
                class="draft-editor"
                rows="5"
                @click.stop
              />
              <div class="draft-meta">
                To: {{ replyDraft(msg).recipientName || replyDraft(msg).recipientPhone || replyDraft(msg).recipientEmail }}
                · {{ replyDraft(msg).channel }}
                · {{ replyDraft(msg).status }}
              </div>
              <div class="draft-actions">
                <button class="btn-outline" @click.stop="saveDraft(replyDraft(msg))">
                  <i class="ti ti-device-floppy"></i> Save draft
                </button>
                <button
                  v-if="replyDraft(msg).channel === 'WHATSAPP'"
                  class="btn-primary"
                  @click.stop="confirmSend(replyDraft(msg), 'reply')"
                >
                  <i class="ti ti-send"></i> Send WhatsApp
                </button>
                <button v-else class="btn-outline" @click.stop="copyEmailDraft(replyDraft(msg))">
                  <i class="ti ti-copy"></i> Copy for email
                </button>
              </div>
            </div>
            <div v-else-if="msg.draftReply" class="draft-reply">
              <div class="ai-label">Draft reply</div>
              <div class="draft-text">{{ msg.draftReply }}</div>
            </div>
            <div v-else class="draft-reply">
              <button class="btn-outline" :disabled="draftBusyId === msg.id" @click.stop="generateDraft(msg)">
                <i class="ti ti-pencil"></i>
                {{ draftBusyId === msg.id ? 'Generating…' : 'Draft reply' }}
              </button>
            </div>

            <div v-if="delegationDrafts(msg).length" class="delegate-drafts">
              <div class="ai-label">Delegation drafts <span class="draft-hint">(never sent automatically)</span></div>
              <div v-for="d in delegationDrafts(msg)" :key="d.id" class="delegate-draft-card">
                <div class="delegate-draft-head">
                  <strong>{{ d.recipientName }}</strong>
                  <span class="pill">{{ d.channel }} · {{ d.status }}</span>
                </div>
                <textarea v-model="draftEdits[d.id]" class="draft-editor" rows="6" @click.stop />
                <div class="draft-actions">
                  <button class="btn-outline" @click.stop="saveDraft(d)"><i class="ti ti-device-floppy"></i> Save</button>
                  <button
                    v-if="d.channel === 'WHATSAPP'"
                    class="btn-primary"
                    @click.stop="confirmSend(d, 'delegation', msg)"
                  >
                    <i class="ti ti-send"></i> Send WhatsApp
                  </button>
                  <button v-else class="btn-outline" @click.stop="copyEmailDraft(d)"><i class="ti ti-copy"></i> Copy</button>
                </div>
              </div>
            </div>

            <div v-if="msg.reminderLabel" class="reminder-row">
              <i class="ti ti-bell"></i>
              <span>{{ msg.reminderLabel }} · {{ msg.reminderMinutes }} min</span>
            </div>

            <div class="quick-actions">
              <button
                v-if="msg.routedTo === 'RULE_SKIP'"
                class="btn-primary"
                :disabled="forceBusyId === msg.id"
                @click.stop="forceAnalyze(msg)"
              >
                <i class="ti ti-brain"></i>
                {{ forceBusyId === msg.id ? 'Analyzing…' : 'Send to full analysis' }}
              </button>
              <button class="btn-outline" @click.stop="openNoteModal(msg)">
                <i class="ti ti-note"></i> Add note
              </button>
              <button
                v-if="isMeetingAction(msg)"
                class="btn-outline"
                @click.stop="openCalendarModal(msg)"
              >
                <i class="ti ti-calendar-plus"></i> Add to calendar
              </button>
            </div>

            <div v-if="msg.status === 'pending'" class="action-row">
              <button class="btn-primary" @click.stop="prepareTask(msg)">
                <i class="ti ti-check"></i> Prepare task & delegation drafts
              </button>
              <button class="btn-outline" @click.stop="copyReply(draftEdits[replyDraft(msg)?.id] || msg.draftReply)">
                <i class="ti ti-copy"></i> Copy reply
              </button>
              <button class="btn-dismiss" @click.stop="store.dismissMessage(msg.id)">
                <i class="ti ti-x"></i> Dismiss
              </button>
            </div>
            <div v-else class="status-approved">
              <i class="ti ti-circle-check"></i> {{ msg.status }}
            </div>
          </div>
        </Transition>
      </div>

      <div v-if="store.sortedMessages.length === 0" class="empty-state">
        <i class="ti ti-inbox"></i>
        <p>No messages in database yet.</p>
        <p class="empty-hint">Connect Exchange or WhatsApp — scanned messages are stored in MySQL and shown here.</p>
      </div>
    </div>

    <div v-if="noteModal.open" class="modal-backdrop" @click.self="noteModal.open = false">
      <div class="modal">
        <h2>Add note from message</h2>
        <form @submit.prevent="saveNote">
          <ContactSearchSelect
            v-model="noteModal.form.contactId"
            :contacts="sortedContacts"
            label="Attach to contact (optional)"
            placeholder="Search name, role, email, phone…"
            :show-all-on-focus="true"
          />
          <label><span>Title (optional)</span><input v-model="noteModal.form.title" placeholder="Meeting follow-up…" /></label>
          <label>
            <span>Instructions / discussion *</span>
            <textarea v-model="noteModal.form.content" rows="7" required placeholder="Capture next steps from this message…"></textarea>
          </label>
          <div class="modal-actions">
            <button type="button" class="btn-outline" @click="noteModal.open = false">Cancel</button>
            <button type="submit" class="btn-primary">Save note</button>
          </div>
        </form>
      </div>
    </div>

    <div v-if="calendarModal.open" class="modal-backdrop" @click.self="calendarModal.open = false">
      <div class="modal">
        <h2>Add meeting to calendar</h2>
        <form @submit.prevent="saveCalendarEvent">
          <label><span>Title *</span><input v-model="calendarModal.form.title" required /></label>
          <label><span>Start *</span><input v-model="calendarModal.form.startAt" type="datetime-local" required /></label>
          <label><span>End</span><input v-model="calendarModal.form.endAt" type="datetime-local" /></label>
          <label><span>Location</span><input v-model="calendarModal.form.location" placeholder="Office / Zoom" /></label>
          <AttendeePicker v-model="calendarModal.form.attendees" :contacts="store.contacts" />
          <p v-if="calendarModal.error" class="save-error">{{ calendarModal.error }}</p>
          <label><span>Reminder (minutes before)</span><input v-model.number="calendarModal.form.reminderMinutes" type="number" min="0" /></label>
          <label><span>Description</span><textarea v-model="calendarModal.form.description" rows="4" /></label>
          <div class="modal-actions">
            <button type="button" class="btn-outline" @click="calendarModal.open = false">Cancel</button>
            <button type="submit" class="btn-primary">Save event</button>
          </div>
        </form>
      </div>
    </div>

    <div v-if="sendConfirm.open" class="modal-backdrop" @click.self="sendConfirm.open = false">
      <div class="modal confirm-modal">
        <h2>Confirm manual send</h2>
        <p class="confirm-warn">Nothing is sent automatically. You are about to send this message yourself.</p>
        <p><strong>To:</strong> {{ sendConfirm.draft?.recipientName }}</p>
        <pre class="confirm-preview">{{ draftEdits[sendConfirm.draft?.id] || sendConfirm.draft?.body }}</pre>
        <div class="modal-actions">
          <button type="button" class="btn-outline" @click="sendConfirm.open = false">Cancel</button>
          <button type="button" class="btn-primary" @click="executeSend">Yes, send now</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, reactive, onMounted, watch, nextTick } from 'vue'
import { useRoute } from 'vue-router'
import api from '@/api/client'
import { useAssistantStore } from '@/stores/assistantStore'
import AttendeePicker from '@/components/AttendeePicker.vue'
import ContactSearchSelect from '@/components/ContactSearchSelect.vue'
import { formatDateTime } from '@/utils/datetime'

const store = useAssistantStore()
const route = useRoute()
const selectedId = ref(null)
const forceBusyId = ref(null)
const draftBusyId = ref(null)
const messageDrafts = reactive({})
const draftEdits = reactive({})
const sendConfirm = reactive({ open: false, draft: null, kind: null, msg: null })

async function forceAnalyze(msg) {
  if (!msg?.recordId) return
  const source = msg.originalMessage?.source === 'whatsapp' ? 'WA' : 'EMAIL'
  forceBusyId.value = msg.id
  try {
    await api.post('/api/admin/force-analyze', null, {
      params: { source, id: msg.recordId },
      timeout: 3 * 60 * 1000
    })
    await store.loadStoredMessages()
  } catch (e) {
    window.alert(e.response?.data?.message || e.message || 'Force analyze failed')
  } finally {
    forceBusyId.value = null
  }
}

async function generateDraft(msg) {
  if (!msg?.recordId) return
  const source = msg.originalMessage?.source === 'whatsapp' ? 'WA' : 'EMAIL'
  draftBusyId.value = msg.id
  try {
    await api.post('/api/drafts/generate', null, { params: { source, id: msg.recordId } })
    await store.loadStoredMessages()
    await loadDraftsForMessage(msg)
  } catch (e) {
    window.alert(e.response?.data?.message || e.message || 'Draft generation failed')
  } finally {
    draftBusyId.value = null
  }
}

const noteModal = reactive({
  open: false,
  message: null,
  form: { contactId: null, title: '', content: '' }
})

const calendarModal = reactive({
  open: false,
  message: null,
  error: '',
  form: {
    title: '',
    description: '',
    location: '',
    startAt: '',
    endAt: '',
    attendees: [],
    reminderMinutes: 30
  }
})

const sortedContacts = computed(() =>
  [...store.contacts].sort((a, b) => (a.name || '').localeCompare(b.name || ''))
)

watch(selectedId, async (id) => {
  if (!id) return
  const msg = store.sortedMessages.find(m => m.id === id)
  if (msg?.recordId) await loadDraftsForMessage(msg)
})

async function applyMessageFromQuery() {
  const messageId = route.query.message
  if (!messageId || typeof messageId !== 'string') return
  const msg = store.sortedMessages.find(m => m.id === messageId)
  if (!msg) return
  selectedId.value = messageId
  if (msg.recordId) await loadDraftsForMessage(msg)
  await nextTick()
  const el = document.querySelector(`[data-message-id="${messageId}"]`)
  el?.scrollIntoView({ behavior: 'smooth', block: 'center' })
}

watch(() => route.query.message, async () => {
  await applyMessageFromQuery()
})

onMounted(async () => {
  if (!store.contacts.length) store.loadContacts()
  if (!store.messages.length) await store.loadStoredMessages()
  await applyMessageFromQuery()
})

function messageSourceParam(msg) {
  return msg.originalMessage?.source === 'whatsapp' ? 'WHATSAPP' : 'EMAIL'
}

async function loadDraftsForMessage(msg) {
  const key = msg.id
  const res = await api.get(`/api/drafts/message/${msg.recordId}`, {
    params: { source: messageSourceParam(msg) }
  })
  messageDrafts[key] = res.data
  for (const d of res.data) {
    if (draftEdits[d.id] === undefined) draftEdits[d.id] = d.body
  }
}

function draftsFor(msg) {
  return messageDrafts[msg.id] || []
}

function replyDraft(msg) {
  return draftsFor(msg).find(d => d.draftType === 'REPLY')
}

function delegationDrafts(msg) {
  return draftsFor(msg).filter(d => d.draftType === 'DELEGATION')
}

async function saveDraft(draft) {
  await api.put(`/api/drafts/${draft.id}`, { body: draftEdits[draft.id], subject: draft.subject })
  await loadDraftsForMessage(store.sortedMessages.find(m => selectedId.value === m.id))
}

function confirmSend(draft, kind, msg = null) {
  sendConfirm.draft = draft
  sendConfirm.kind = kind
  sendConfirm.msg = msg
  sendConfirm.open = true
}

async function executeSend() {
  const draft = sendConfirm.draft
  if (!draft) return
  await saveDraft(draft)
  if (sendConfirm.kind === 'delegation' && sendConfirm.msg?.taskId) {
    await api.post(`/api/tasks/${sendConfirm.msg.taskId}/send-delegation/${draft.id}`)
    await store.loadTasks()
  } else {
    await api.post(`/api/drafts/${draft.id}/send`)
  }
  sendConfirm.open = false
  const msg = store.sortedMessages.find(m => selectedId.value === m.id)
  if (msg) await loadDraftsForMessage(msg)
}

async function prepareTask(msg) {
  await store.approveTask(msg.id)
  await loadDraftsForMessage(msg)
}

function copyEmailDraft(draft) {
  const body = draftEdits[draft.id] || draft.body
  const subject = draft.subject ? `Subject: ${draft.subject}\n\n` : ''
  navigator.clipboard.writeText(subject + body)
}


const filterTabs = computed(() => [
  { id: 'all', label: 'All', icon: 'ti ti-inbox', count: store.messageStats.totalCount },
  { id: 'exchange', label: 'Email', icon: 'ti ti-mail', count: store.messageStats.emailCount },
  { id: 'whatsapp', label: 'WhatsApp', icon: 'ti ti-brand-whatsapp', count: store.messageStats.whatsappCount }
])

function initials(name) {
  if (!name) return '?'
  return name.split(' ').map(w => w[0]).join('').toUpperCase().slice(0, 2)
}

function avatarClass(msg) {
  const urgency = msg.urgency
  if (urgency === 'HIGH') return 'av-red'
  if (urgency === 'MEDIUM') return 'av-blue'
  return 'av-green'
}

function sourceIcon(source) {
  if (source === 'whatsapp') return 'ti ti-brand-whatsapp'
  if (source === 'exchange') return 'ti ti-mail'
  return 'ti ti-mail'
}

function previewText(msg) {
  const text = msg.originalMessage?.content || msg.summary || ''
  if (!text) return '(no content)'
  return text.length > 120 ? text.slice(0, 120) + '…' : text
}

function formatTime(date) {
  if (!date) return ''
  return formatDateTime(date, { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' })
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

function decisionSteps(msg) {
  if (!msg.decisionRationale) return []
  try {
    const parsed = JSON.parse(msg.decisionRationale)
    return parsed.steps || []
  } catch {
    return []
  }
}

function copyReply(text) {
  if (text) navigator.clipboard.writeText(text)
}

function isMeetingAction(msg) {
  const action = (msg.suggestedAction || '').toUpperCase()
  return action.includes('MEETING')
}

function toDateKey(date) {
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

function defaultStartAt(msg) {
  const base = new Date()
  base.setDate(base.getDate() + 1)
  base.setHours(9, 0, 0, 0)
  const pad = n => String(n).padStart(2, '0')
  return `${toDateKey(base)}T${pad(base.getHours())}:${pad(base.getMinutes())}`
}

function defaultEndAt(startAt) {
  if (!startAt) return ''
  const d = new Date(startAt.length === 16 ? `${startAt}:00` : startAt)
  d.setHours(d.getHours() + 1)
  const pad = n => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`
}

function messageSource(msg) {
  return msg.originalMessage?.source === 'whatsapp' ? 'WHATSAPP' : 'EMAIL'
}

function openNoteModal(msg) {
  noteModal.message = msg
  const subject = msg.originalMessage?.subject
  const preview = msg.originalMessage?.content || msg.summary || ''
  noteModal.form.contactId = msg.contactId || null
  noteModal.form.title = subject || (msg.summary ? msg.summary.slice(0, 80) : '')
  noteModal.form.content = [
    msg.summary ? `Summary: ${msg.summary}` : '',
    msg.actionDetail ? `Action: ${msg.actionDetail}` : '',
    preview ? `Message:\n${preview.slice(0, 1200)}` : ''
  ].filter(Boolean).join('\n\n')
  noteModal.open = true
}

function openCalendarModal(msg) {
  calendarModal.message = msg
  const startAt = defaultStartAt(msg)
  calendarModal.form.title = msg.originalMessage?.subject
    || msg.summary
    || `Meeting with ${msg.originalMessage?.senderName || 'contact'}`
  calendarModal.form.description = [
    msg.summary,
    msg.actionDetail,
    msg.originalMessage?.content?.slice(0, 800)
  ].filter(Boolean).join('\n\n')
  calendarModal.form.location = ''
  calendarModal.form.startAt = startAt
  calendarModal.form.endAt = defaultEndAt(startAt)
  const linked = store.contacts.find(c => c.id === msg.contactId)
  calendarModal.form.attendees = msg.contactId
    ? [{ contactId: msg.contactId, priority: linked?.priority || 3 }]
    : []
  calendarModal.form.reminderMinutes = msg.reminderMinutes || 30
  calendarModal.error = ''
  calendarModal.open = true
}

async function saveNote() {
  const msg = noteModal.message
  const payload = {
    contactId: noteModal.form.contactId,
    title: noteModal.form.title || null,
    content: noteModal.form.content,
    messageSource: msg ? messageSource(msg) : null,
    messageRecordId: msg?.recordId || null
  }
  await api.post('/api/notes', payload)
  noteModal.open = false
}

async function saveCalendarEvent() {
  calendarModal.error = ''
  const startAt = calendarModal.form.startAt.length === 16
    ? `${calendarModal.form.startAt}:00`
    : calendarModal.form.startAt
  const endAt = calendarModal.form.endAt
    ? (calendarModal.form.endAt.length === 16 ? `${calendarModal.form.endAt}:00` : calendarModal.form.endAt)
    : null

  try {
    await api.post('/api/calendar', {
      title: calendarModal.form.title,
      description: calendarModal.form.description || null,
      location: calendarModal.form.location || null,
      startAt,
      endAt,
      allDay: false,
      eventType: 'MEETING',
      attendees: calendarModal.form.attendees.map(a => ({
        contactId: Number(a.contactId),
        priority: Number(a.priority)
      })),
      reminderMinutes: calendarModal.form.reminderMinutes ?? null
    })
    calendarModal.open = false
  } catch (err) {
    calendarModal.error = err.response?.data?.message || err.message || 'Could not save calendar event.'
  }
}
</script>

<style scoped>
.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  margin-bottom: 1rem;
  flex-wrap: wrap;
}
.filter-tabs { display: flex; gap: 0.5rem; flex-wrap: wrap; }
.filter-tab {
  display: flex; align-items: center; gap: 0.35rem;
  padding: 0.45rem 0.85rem; border-radius: 8px;
  border: 1px solid var(--border); background: var(--surface);
  font-size: 0.85rem; cursor: pointer; font-family: inherit;
}
.filter-tab.active { background: var(--accent); color: #fff; border-color: var(--accent); }
.tab-count {
  font-size: 0.75rem; padding: 0.1rem 0.4rem; border-radius: 999px;
  background: rgba(0,0,0,0.08);
}
.filter-tab.active .tab-count { background: rgba(255,255,255,0.25); }
.btn-refresh {
  display: flex; align-items: center; gap: 0.35rem;
  padding: 0.45rem 0.85rem; border-radius: 8px;
  border: 1px solid var(--border); background: var(--surface);
  cursor: pointer; font-family: inherit; font-size: 0.85rem;
}
.btn-refresh:disabled { opacity: 0.6; cursor: not-allowed; }

.stats-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 1rem;
  margin-bottom: 1.5rem;
}
@media (max-width: 900px) { .stats-row { grid-template-columns: repeat(2, 1fr); } }
.stat-card {
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: 10px;
  padding: 1rem 1.25rem;
}
.stat-label { display: block; font-size: 0.8rem; color: var(--muted); margin-bottom: 0.25rem; }
.stat-val { font-size: 1.35rem; font-weight: 700; }

.loading-state {
  text-align: center; padding: 3rem; color: var(--muted);
  display: flex; align-items: center; justify-content: center; gap: 0.5rem;
}

.message-list { display: flex; flex-direction: column; gap: 0.75rem; }
.msg-card {
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: 10px;
  padding: 1rem;
  cursor: pointer;
  transition: box-shadow 0.15s;
}
.msg-card:hover { box-shadow: 0 2px 8px rgba(0,0,0,0.06); }
.msg-card.selected { border-color: var(--accent); box-shadow: 0 0 0 1px var(--accent); }
.msg-card.dismissed { opacity: 0.55; }
.msg-card.approved { border-left: 3px solid #22c55e; }

.msg-header { display: flex; align-items: center; gap: 0.75rem; }
.avatar {
  width: 40px; height: 40px; border-radius: 50%;
  display: flex; align-items: center; justify-content: center;
  font-size: 0.75rem; font-weight: 700; color: #fff; flex-shrink: 0;
}
.av-red { background: #ef4444; }
.av-blue { background: #3b82f6; }
.av-green { background: #22c55e; }
.msg-meta { flex: 1; min-width: 0; }
.sender-name { font-weight: 600; font-size: 0.95rem; }
.msg-subject { font-size: 0.85rem; color: var(--text); margin-top: 0.15rem; }
.source-badge {
  font-size: 0.75rem; color: var(--muted); font-weight: 400; margin-left: 0.5rem;
}
.msg-time { font-size: 0.8rem; color: var(--muted); }
.urgency-tag {
  font-size: 0.7rem;
  font-weight: 700;
  padding: 0.15rem 0.45rem;
  border-radius: 6px;
  text-transform: uppercase;
}
.skip-badge {
  font-size: 0.65rem;
  font-weight: 600;
  padding: 0.15rem 0.4rem;
  border-radius: 6px;
  background: #fef3c7;
  color: #92400e;
  margin-left: 0.35rem;
}
.ml-badge {
  font-size: 0.65rem;
  font-weight: 700;
  padding: 0.15rem 0.4rem;
  border-radius: 6px;
  background: #e0e7ff;
  color: #3730a3;
  margin-left: 0.35rem;
}
.u-high { background: #fef2f2; color: #dc2626; }
.u-medium { background: #eff6ff; color: #2563eb; }
.u-low { background: #f0fdf4; color: #16a34a; }

.msg-preview { margin-top: 0.5rem; font-size: 0.875rem; color: var(--muted); }

.ai-panel {
  margin-top: 1rem; padding-top: 1rem;
  border-top: 1px solid var(--border);
}
.ai-header { display: flex; align-items: center; gap: 0.5rem; font-weight: 600; margin-bottom: 0.75rem; }
.model-badge {
  margin-left: auto; font-size: 0.7rem; background: var(--bg);
  padding: 0.15rem 0.5rem; border-radius: 4px; color: var(--muted); font-weight: 400;
}
.ai-summary { font-size: 0.95rem; line-height: 1.5; margin-bottom: 0.75rem; }
.ai-summary.muted { color: var(--muted); font-style: italic; }
.decision-trace { margin-bottom: 0.75rem; padding: 0.65rem 0.85rem; background: var(--bg); border-radius: 8px; font-size: 0.82rem; }
.trace-label { font-weight: 600; margin-bottom: 0.35rem; display: flex; align-items: center; gap: 0.35rem; }
.trace-meta { color: var(--muted); margin-bottom: 0.35rem; }
.decision-trace ol { margin: 0; padding-left: 1.2rem; color: var(--muted); }
.decision-trace li { margin-bottom: 0.25rem; }
.ai-label { font-size: 0.75rem; color: var(--muted); text-transform: uppercase; letter-spacing: 0.03em; margin-bottom: 0.25rem; }
.ai-action { margin-bottom: 0.75rem; font-size: 0.9rem; }

.ds-metrics { display: flex; flex-wrap: wrap; gap: 0.4rem; margin-bottom: 0.75rem; }
.ds-chip {
  font-size: 0.75rem; padding: 0.25rem 0.55rem; border-radius: 999px;
  background: var(--bg); border: 1px solid var(--border);
  display: flex; align-items: center; gap: 0.25rem;
}

.delegate-card, .draft-reply {
  background: var(--bg); border-radius: 8px; padding: 0.75rem; margin-bottom: 0.75rem;
}
.delegate-info { display: flex; gap: 0.75rem; align-items: flex-start; }
.delegate-avatar {
  width: 32px; height: 32px; border-radius: 50%; background: var(--accent);
  color: #fff; display: flex; align-items: center; justify-content: center;
  font-size: 0.7rem; font-weight: 700; flex-shrink: 0;
}
.delegate-name { font-weight: 600; font-size: 0.9rem; }
.delegate-msg { font-size: 0.85rem; color: var(--muted); font-style: italic; }
.draft-text { font-size: 0.9rem; line-height: 1.5; white-space: pre-wrap; }
.draft-hint { font-weight: 400; color: var(--muted); font-size: 0.75rem; text-transform: none; }
.draft-editor {
  width: 100%; padding: 0.55rem 0.65rem; border: 1px solid var(--border);
  border-radius: 8px; font-family: inherit; font-size: 0.9rem; line-height: 1.45; resize: vertical;
}
.draft-meta, .draft-actions { margin-top: 0.5rem; font-size: 0.8rem; color: var(--muted); }
.draft-actions { display: flex; gap: 0.5rem; flex-wrap: wrap; }
.delegate-drafts { margin-bottom: 0.75rem; }
.delegate-draft-card { background: var(--bg); border-radius: 8px; padding: 0.75rem; margin-top: 0.5rem; }
.delegate-draft-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 0.4rem; }
.pill { font-size: 0.7rem; padding: 0.15rem 0.45rem; border-radius: 999px; border: 1px solid var(--border); color: var(--muted); }
.confirm-warn { color: #b45309; font-size: 0.9rem; }
.confirm-preview { background: var(--bg); padding: 0.75rem; border-radius: 8px; white-space: pre-wrap; font-size: 0.85rem; max-height: 200px; overflow-y: auto; }
.confirm-modal { width: min(560px, 92vw); }

.reminder-row { display: flex; align-items: center; gap: 0.4rem; font-size: 0.85rem; color: var(--muted); margin-bottom: 0.75rem; }

.quick-actions { display: flex; gap: 0.5rem; flex-wrap: wrap; margin-bottom: 0.75rem; }
.action-row { display: flex; gap: 0.5rem; flex-wrap: wrap; }

.modal-backdrop { position: fixed; inset: 0; background: rgba(0,0,0,0.4); display: flex; align-items: center; justify-content: center; z-index: 100; }
.modal { background: #fff; border-radius: 12px; padding: 1.5rem; width: min(520px, 92vw); max-height: 90vh; overflow-y: auto; }
.modal h2 { margin: 0 0 1rem; font-size: 1.1rem; }
.modal label { display: flex; flex-direction: column; gap: 0.3rem; margin-bottom: 0.75rem; font-size: 0.85rem; }
.modal input, .modal select, .modal textarea { padding: 0.5rem 0.65rem; border: 1px solid var(--border); border-radius: 8px; font-family: inherit; }
.modal textarea { resize: vertical; }
.modal-actions { display: flex; gap: 0.5rem; justify-content: flex-end; margin-top: 1rem; }
.save-error { margin: 0 0 0.75rem; color: #dc2626; font-size: 0.85rem; }
.status-approved { color: #16a34a; font-size: 0.9rem; display: flex; align-items: center; gap: 0.35rem; }

.empty-state {
  text-align: center; padding: 3rem 1rem; color: var(--muted);
}
.empty-state i { font-size: 2.5rem; display: block; margin-bottom: 0.75rem; opacity: 0.4; }
.empty-hint { font-size: 0.85rem; margin-top: 0.5rem; }

.slide-enter-active, .slide-leave-active { transition: all 0.2s ease; }
.slide-enter-from, .slide-leave-to { opacity: 0; transform: translateY(-8px); }

@keyframes spin { to { transform: rotate(360deg); } }
.animate-spin { animation: spin 1s linear infinite; display: inline-block; }
</style>
