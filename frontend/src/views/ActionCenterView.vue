<template>
  <div class="action-center">
    <div class="toolbar">
      <p class="intro">
        Your daily command view — decisions, team follow-ups, reminders, and this week's meetings in one place.
      </p>
      <div class="toolbar-actions">
        <button class="btn-sync" :disabled="syncing || loading" @click="syncAllChannels">
          <i class="ti ti-cloud-download"></i>
          {{ syncing ? 'Syncing…' : 'Sync all channels' }}
        </button>
        <button class="btn-refresh" :disabled="loading || syncing" @click="refreshAll">
          <i class="ti ti-refresh"></i> Refresh
        </button>
      </div>
    </div>

    <section v-if="syncReport" class="sync-report" :class="{ ok: syncReport.allSucceeded, partial: !syncReport.allSucceeded }">
      <div class="sync-report-head">
        <h3>
          <i class="ti ti-report-analytics"></i>
          Sync report
          <span class="sync-time">{{ formatTime(syncReport.syncedAt) }}</span>
        </h3>
        <button type="button" class="sync-dismiss" title="Dismiss" @click="syncReport = null">×</button>
      </div>
      <p class="sync-summary">
        Completed in {{ (syncReport.totalDurationMs / 1000).toFixed(1) }}s —
        {{ syncReport.allSucceeded ? 'all channels OK' : 'some channels need attention' }}
      </p>
      <div class="sync-totals">
        <span v-if="syncReport.totals?.emails != null">{{ syncReport.totals.emails }} emails</span>
        <span v-if="syncReport.totals?.whatsappMessages != null">{{ syncReport.totals.whatsappMessages }} WhatsApp</span>
        <span v-if="syncReport.totals?.calendarEvents != null">{{ syncReport.totals.calendarEvents }} calendar</span>
        <span v-if="syncReport.totals?.jiraIssues != null">{{ syncReport.totals.jiraIssues }} Jira</span>
      </div>
      <ul class="sync-channels">
        <li v-for="ch in syncReport.channels" :key="ch.channel" :class="ch.status.toLowerCase()">
          <div class="ch-row">
            <strong>{{ channelLabel(ch.channel) }}</strong>
            <span class="ch-status">{{ ch.status }}</span>
            <span class="ch-duration">{{ ch.durationMs }}ms</span>
          </div>
          <p class="ch-message">{{ ch.message }}</p>
        </li>
      </ul>
    </section>

    <div v-if="loading" class="loading">Loading action center…</div>

    <template v-else>
      <nav class="section-jump" aria-label="Jump to sections">
        <span class="jump-label">Jump:</span>
        <a href="#open-followups">Follow-ups</a>
        <a href="#actionable-grid">Actionable today</a>
        <a href="#manage-followups">Add new</a>
      </nav>

      <section id="open-followups" class="panel open-followups wide">
        <div class="panel-head">
          <h2><i class="ti ti-list-check"></i> Open follow-ups</h2>
          <span class="count-pill">{{ openFollowUpCount }}</span>
        </div>
        <p class="panel-hint">
          Your manual checklist — sorted by remind date. Items from the August report (Burhan, Lara, Hasib, etc.) must be
          <strong>added here</strong> unless they appear in the panels below.
        </p>

        <div v-if="undoDone" class="undo-banner">
          <span>Marked <strong>{{ undoDone.title }}</strong> as done.</span>
          <button type="button" class="btn-sm undo-btn" :disabled="saving" @click="reopenItem(undoDone)">
            Undo
          </button>
        </div>

        <div class="tab-row">
          <button
            type="button"
            class="tab-btn"
            :class="{ active: openFilter === 'ALL' }"
            @click="openFilter = 'ALL'"
          >All</button>
          <button
            type="button"
            class="tab-btn"
            :class="{ active: openFilter === 'MY_TEAM' }"
            @click="openFilter = 'MY_TEAM'"
          >My team</button>
          <button
            type="button"
            class="tab-btn"
            :class="{ active: openFilter === 'CROSS_TEAM' }"
            @click="openFilter = 'CROSS_TEAM'"
          >Cross-team</button>
        </div>

        <div class="follow-item" v-for="item in openItemsFiltered" :key="'open-' + item.id">
          <div class="follow-main">
            <div class="item-top">
              <span class="group-chip">{{ groupLabel(item.groupType) }}</span>
              <span class="action-chip">{{ followUpActionLabel(item.actionType) }}</span>
              <span class="person-tag">{{ item.contactName || ('#' + item.contactId) }}</span>
              <span v-if="item.dueAt" class="time-tag" :class="{ overdue: isOverdue(item.dueAt) }">
                Remind {{ formatTime(item.dueAt) }}
              </span>
            </div>
            <div class="item-title">{{ item.title }}</div>
            <div v-if="item.detail" class="item-sub">{{ item.detail }}</div>
          </div>
          <div class="follow-actions">
            <button type="button" class="btn-sm" :disabled="saving" @click="markDone(item)">Done</button>
            <button type="button" class="btn-sm danger" :disabled="saving" @click="deleteItem(item)">Delete</button>
          </div>
        </div>
        <div v-if="!openItemsFiltered.length" class="empty">
          No open follow-ups{{ openFilter !== 'ALL' ? ' in this group' : '' }}.
          Add one in <a href="#manage-followups">Add &amp; manage follow-ups</a> below.
        </div>

        <details v-if="recentlyDone.length" class="recently-done">
          <summary>Recently completed ({{ recentlyDone.length }}) — reopen if marked by mistake</summary>
          <div class="follow-item done" v-for="item in recentlyDone" :key="'done-' + item.id">
            <div class="follow-main">
              <div class="item-top">
                <span class="group-chip muted-chip">{{ groupLabel(item.groupType) }}</span>
                <span class="person-tag">{{ item.contactName || ('#' + item.contactId) }}</span>
                <span v-if="item.updatedAt" class="time-tag">Done {{ formatTime(item.updatedAt) }}</span>
              </div>
              <div class="item-title">{{ item.title }}</div>
            </div>
            <div class="follow-actions">
              <button type="button" class="btn-sm reopen-btn" :disabled="saving" @click="reopenItem(item)">
                Reopen
              </button>
            </div>
          </div>
        </details>
      </section>

      <div id="actionable-grid" class="actionable-heading">
        <h2><i class="ti ti-target"></i> Your actionable items</h2>
        <p class="panel-hint">
          Decisions, overdue reminders, team Jira, and this week's meetings — scroll here if you only see the follow-up list above.
        </p>
      </div>

      <div class="grid">
        <section class="panel decision">
          <div class="panel-head">
            <h2><i class="ti ti-gavel"></i> Needs decision today</h2>
            <span class="count-pill">{{ data.counts?.needsDecisionToday || 0 }}</span>
          </div>
          <div class="item-list">
            <button
              v-for="item in data.needsDecisionToday"
              :key="`${item.type}-${item.id}`"
              class="item-card"
              @click="go(item)"
            >
              <div class="item-top">
                <span class="type-tag">{{ typeLabel(item.type) }}</span>
                <span v-if="item.urgency" class="urgency-tag" :class="`u-${item.urgency.toLowerCase()}`">
                  {{ item.urgency }}
                </span>
              </div>
              <div class="item-title">{{ item.title }}</div>
              <div v-if="item.subtitle" class="item-sub">{{ item.subtitle }}</div>
            </button>
            <div v-if="!data.needsDecisionToday?.length" class="empty">Nothing needs your decision right now.</div>
          </div>
        </section>

        <section class="panel waiting">
          <div class="panel-head">
            <h2><i class="ti ti-hourglass"></i> Waiting on others</h2>
            <span class="count-pill">{{ data.counts?.waitingOnOthers || 0 }}</span>
          </div>
          <div class="item-list">
            <button
              v-for="item in data.waitingOnOthers"
              :key="`wait-${item.id}`"
              class="item-card"
              @click="go(item)"
            >
              <div class="item-top">
                <span class="type-tag">Delegated</span>
                <span class="status-tag">{{ item.status }}</span>
              </div>
              <div class="item-title">{{ item.title }}</div>
              <div v-if="item.subtitle" class="item-sub">{{ item.subtitle }}</div>
            </button>
            <div v-if="!data.waitingOnOthers?.length" class="empty">No open delegations waiting.</div>
          </div>
        </section>

        <section class="panel reminders">
          <div class="panel-head">
            <h2><i class="ti ti-bell"></i> Due reminders</h2>
            <span class="count-pill warn">{{ data.counts?.dueReminders || 0 }}</span>
          </div>
          <div class="item-list">
            <button
              v-for="item in data.dueReminders"
              :key="`rem-${item.type}-${item.id}`"
              class="item-card"
              @click="go(item)"
            >
              <div class="item-top">
                <span class="type-tag">{{ item.type === 'TEAM_FOLLOW_UP_REMINDER' ? 'Follow-up' : 'Reminder' }}</span>
                <span class="time-tag" :class="{ overdue: isOverdue(item.timestamp) }">{{ formatTime(item.timestamp) }}</span>
              </div>
              <div class="item-title">{{ item.title }}</div>
              <div v-if="item.subtitle" class="item-sub">{{ item.subtitle }}</div>
            </button>
            <div v-if="!data.dueReminders?.length" class="empty">No overdue reminders.</div>
          </div>
        </section>

        <section class="panel jira">
          <div class="panel-head">
            <h2><i class="ti ti-brand-jira"></i> Team Jira follow-ups</h2>
            <span class="count-pill warn">{{ data.counts?.teamJiraFollowUps || 0 }}</span>
          </div>
          <div class="item-list">
            <button
              v-for="item in data.teamJiraFollowUps"
              :key="`jira-${item.id}`"
              class="item-card"
              @click="go(item)"
            >
              <div class="item-top">
                <span class="type-tag">Jira</span>
                <span v-if="item.urgency" class="urgency-tag" :class="`u-${item.urgency.toLowerCase()}`">
                  {{ item.urgency }}
                </span>
              </div>
              <div class="item-title">{{ item.title }}</div>
              <div v-if="item.subtitle" class="item-sub">{{ item.subtitle }}</div>
            </button>
            <div v-if="!data.teamJiraFollowUps?.length" class="empty">No stale or due team Jira issues.</div>
          </div>
        </section>

        <section class="panel meetings">
          <div class="panel-head">
            <h2><i class="ti ti-calendar-event"></i> This week's meetings</h2>
            <span class="count-pill">{{ data.counts?.weekMeetings || 0 }}</span>
          </div>
          <div class="item-list">
            <button
              v-for="item in data.weekMeetings"
              :key="`cal-${item.id}`"
              class="item-card"
              @click="go(item)"
            >
              <div class="item-top">
                <span class="type-tag">Meeting</span>
                <span class="time-tag">{{ formatTime(item.timestamp) }}</span>
              </div>
              <div class="item-title">{{ item.title }}</div>
              <div v-if="item.subtitle" class="item-sub">{{ item.subtitle }}</div>
            </button>
            <div v-if="!data.weekMeetings?.length" class="empty">No meetings scheduled this week.</div>
          </div>
        </section>
      </div>

      <details id="manage-followups" class="panel followups wide manage-collapsible">
        <summary class="manage-summary">
          <h2><i class="ti ti-users-group"></i> Add &amp; manage follow-ups</h2>
        </summary>
        <p class="panel-hint">
          Configure roster and add new follow-ups. Cross-team tab for Hasib and others.
        </p>

        <div class="tab-row">
          <button
            type="button"
            class="tab-btn"
            :class="{ active: followTab === 'MY_TEAM' }"
            @click="followTab = 'MY_TEAM'"
          >My team</button>
          <button
            type="button"
            class="tab-btn"
            :class="{ active: followTab === 'CROSS_TEAM' }"
            @click="followTab = 'CROSS_TEAM'"
          >Cross-team</button>
        </div>

        <div class="roster-block">
          <div class="roster-head">
            <strong>Members</strong>
            <span class="muted">{{ rosterForTab.length }} configured</span>
          </div>
          <div class="roster-chips">
            <span v-for="m in rosterForTab" :key="m.id" class="roster-chip">
              <span>{{ m.contactName || ('#' + m.contactId) }}</span>
              <span v-if="m.contactRole" class="chip-role">{{ m.contactRole }}</span>
              <button type="button" class="chip-x" title="Remove" @click="removeMember(m)">×</button>
            </span>
            <span v-if="!rosterForTab.length" class="muted">No members yet — add someone below.</span>
          </div>
          <div class="add-member-row">
            <ContactSearchSelect
              v-model="addMemberContactId"
              :contacts="store.contacts"
              placeholder="Search contact to add…"
              :allow-none="true"
              none-label="Clear"
            />
            <button type="button" class="btn-primary" :disabled="!addMemberContactId || saving" @click="addMember">
              Add member
            </button>
          </div>
        </div>

        <div class="items-block">
          <form class="add-item-form" @submit.prevent="createItem">
            <div class="form-row">
              <label>
                <span>Person</span>
                <select v-model="newItem.contactId" required>
                  <option value="" disabled>Select member…</option>
                  <option v-for="m in rosterForTab" :key="m.contactId" :value="String(m.contactId)">
                    {{ m.contactName }}{{ m.contactRole ? ` (${m.contactRole})` : '' }}
                  </option>
                </select>
              </label>
              <label>
                <span>Action</span>
                <select v-model="newItem.actionType">
                  <option v-for="opt in FOLLOW_UP_ACTION_OPTIONS" :key="opt.value" :value="opt.value">
                    {{ opt.label }}
                  </option>
                </select>
              </label>
            </div>
            <label>
              <span>What to follow up</span>
              <input
                ref="titleInput"
                v-model="newItem.title"
                type="text"
                required
                placeholder="e.g. Get update on MC Lite hours sheet"
              />
            </label>
            <label>
              <span>Detail (optional)</span>
              <textarea v-model="newItem.detail" rows="2" placeholder="Context, questions, expected outcome…"></textarea>
            </label>
            <label>
              <span>Remind me at (optional)</span>
              <input v-model="newItem.dueAtLocal" type="datetime-local" />
            </label>
            <p v-if="followOk" class="follow-msg ok">{{ followOk }}</p>
            <p v-if="followError" class="follow-msg error">{{ followError }}</p>
            <button type="submit" class="btn-primary" :disabled="saving || !rosterForTab.length">
              {{ saving ? 'Saving…' : 'Add follow-up' }}
            </button>
            <p class="form-hint">Person stays selected so you can add multiple follow-ups quickly.</p>
          </form>
        </div>
      </details>
    </template>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, nextTick } from 'vue'
import { useRouter } from 'vue-router'
import api from '@/api/client'
import { formatDateTime } from '@/utils/datetime'
import { useAssistantStore } from '@/stores/assistantStore'
import ContactSearchSelect from '@/components/ContactSearchSelect.vue'
import { FOLLOW_UP_ACTION_OPTIONS, followUpActionLabel } from '@/utils/followUpLabels'

const router = useRouter()
const store = useAssistantStore()
const loading = ref(false)
const syncing = ref(false)
const syncReport = ref(null)
const saving = ref(false)
const followTab = ref('MY_TEAM')
const openFilter = ref('ALL')
const roster = ref([])
const items = ref([])
const recentlyDone = ref([])
const undoDone = ref(null)
let undoTimer = null
const addMemberContactId = ref(null)
const followError = ref('')
const followOk = ref('')
const titleInput = ref(null)
const newItem = reactive({
  contactId: '',
  actionType: 'DISCUSSION',
  title: '',
  detail: '',
  dueAtLocal: ''
})

const data = reactive({
  needsDecisionToday: [],
  waitingOnOthers: [],
  dueReminders: [],
  weekMeetings: [],
  teamJiraFollowUps: [],
  teamFollowUps: [],
  counts: {}
})

const rosterForTab = computed(() =>
  roster.value.filter(m => m.groupType === followTab.value && m.active !== false)
)

const openItemsFiltered = computed(() => {
  const open = items.value.filter(i => i.status === 'OPEN')
  const filtered = openFilter.value === 'ALL' ? open : open.filter(i => i.groupType === openFilter.value)
  return [...filtered].sort((a, b) => {
    const aDue = a.dueAt ? new Date(a.dueAt).getTime() : Number.MAX_SAFE_INTEGER
    const bDue = b.dueAt ? new Date(b.dueAt).getTime() : Number.MAX_SAFE_INTEGER
    return aDue - bDue
  })
})

const openFollowUpCount = computed(() =>
  items.value.filter(i => i.status === 'OPEN').length
)

onMounted(refreshAll)

async function refreshAll() {
  loading.value = true
  followError.value = ''
  followOk.value = ''
  try {
    await Promise.all([loadActionCenter(), loadFollowUps(), store.loadContacts()])
  } finally {
    loading.value = false
  }
}

async function syncAllChannels() {
  syncing.value = true
  syncReport.value = null
  followError.value = ''
  try {
    const res = await api.post('/api/sync/all')
    syncReport.value = res.data
    await refreshAll()
  } catch (err) {
    followError.value = err.response?.data?.message || err.message || 'Sync failed'
  } finally {
    syncing.value = false
  }
}

function channelLabel(code) {
  const map = {
    WHATSAPP: 'WhatsApp',
    EXCHANGE_MAIL: 'Exchange mail',
    EXCHANGE_CALENDAR: 'Exchange calendar',
    JIRA: 'Jira',
    UNKNOWN_SENDERS: 'Unknown senders'
  }
  return map[code] || code
}

async function loadActionCenter() {
  const res = await api.get('/api/action-center')
  Object.assign(data, res.data)
}

async function loadFollowUps() {
  const [rosterRes, itemsRes, doneRes] = await Promise.all([
    api.get('/api/team-follow-ups/roster'),
    api.get('/api/team-follow-ups/items', { params: { status: 'OPEN' } }),
    api.get('/api/team-follow-ups/items/recently-done')
  ])
  roster.value = rosterRes.data || []
  items.value = itemsRes.data || []
  recentlyDone.value = doneRes.data || []
}

async function addMember() {
  if (!addMemberContactId.value) return
  saving.value = true
  followError.value = ''
  try {
    await api.post('/api/team-follow-ups/roster', {
      contactId: Number(addMemberContactId.value),
      groupType: followTab.value
    })
    addMemberContactId.value = null
    await loadFollowUps()
  } catch (err) {
    followError.value = err.response?.data?.message || err.message || 'Could not add member'
  } finally {
    saving.value = false
  }
}

async function removeMember(m) {
  saving.value = true
  followError.value = ''
  try {
    await api.delete(`/api/team-follow-ups/roster/${m.id}`)
    await loadFollowUps()
  } catch (err) {
    followError.value = err.response?.data?.message || err.message || 'Could not remove member'
  } finally {
    saving.value = false
  }
}

function dueAtToIso(localValue) {
  if (!localValue) return null
  // datetime-local is wall clock; send as LocalDateTime without Z
  return localValue.length === 16 ? `${localValue}:00` : localValue
}

async function createItem() {
  followError.value = ''
  followOk.value = ''
  if (!newItem.contactId || !newItem.title.trim()) {
    followError.value = 'Select a person and enter what to follow up.'
    return
  }
  saving.value = true
  try {
    await api.post('/api/team-follow-ups/items', {
      contactId: Number(newItem.contactId),
      groupType: followTab.value,
      title: newItem.title.trim(),
      detail: newItem.detail?.trim() || null,
      actionType: newItem.actionType,
      dueAt: dueAtToIso(newItem.dueAtLocal)
    })
    // Keep person + action for rapid multiple adds
    newItem.title = ''
    newItem.detail = ''
    newItem.dueAtLocal = ''
    followOk.value = 'Follow-up added. Add another for the same person, or change person.'
    await Promise.all([loadFollowUps(), loadActionCenter()])
    await nextTick()
    titleInput.value?.focus()
  } catch (err) {
    followError.value = err.response?.data?.message || err.message || 'Could not add follow-up'
  } finally {
    saving.value = false
  }
}

async function markDone(item) {
  saving.value = true
  followError.value = ''
  clearUndoTimer()
  try {
    await api.post(`/api/team-follow-ups/items/${item.id}/done`)
    undoDone.value = { id: item.id, title: item.title }
    undoTimer = setTimeout(() => {
      undoDone.value = null
      undoTimer = null
    }, 10000)
    await Promise.all([loadFollowUps(), loadActionCenter()])
  } catch (err) {
    followError.value = err.response?.data?.message || err.message || 'Could not mark done'
  } finally {
    saving.value = false
  }
}

async function reopenItem(item) {
  saving.value = true
  followError.value = ''
  clearUndoTimer()
  try {
    await api.post(`/api/team-follow-ups/items/${item.id}/reopen`)
    followOk.value = `Reopened "${item.title}".`
    await Promise.all([loadFollowUps(), loadActionCenter()])
  } catch (err) {
    followError.value = err.response?.data?.message || err.message || 'Could not reopen'
  } finally {
    saving.value = false
  }
}

function clearUndoTimer() {
  if (undoTimer) {
    clearTimeout(undoTimer)
    undoTimer = null
  }
  undoDone.value = null
}

function groupLabel(groupType) {
  if (groupType === 'MY_TEAM') return 'My team'
  if (groupType === 'CROSS_TEAM') return 'Cross-team'
  return groupType || ''
}

async function deleteItem(item) {
  saving.value = true
  followError.value = ''
  try {
    await api.delete(`/api/team-follow-ups/items/${item.id}`)
    await Promise.all([loadFollowUps(), loadActionCenter()])
  } catch (err) {
    followError.value = err.response?.data?.message || err.message || 'Could not delete'
  } finally {
    saving.value = false
  }
}

function go(item) {
  if (item.route) router.push(item.route)
}

function typeLabel(type) {
  const map = {
    TASK: 'Task',
    MESSAGE_EMAIL: 'Email',
    MESSAGE_WHATSAPP: 'WhatsApp',
    JIRA: 'Jira',
    TEAM_FOLLOW_UP: 'Follow-up',
    TEAM_FOLLOW_UP_REMINDER: 'Follow-up',
    CALENDAR: 'Calendar',
    REMINDER: 'Reminder'
  }
  return map[type] || type
}

function formatTime(iso) {
  if (!iso) return ''
  return formatDateTime(iso, { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' })
}

function isOverdue(iso) {
  if (!iso) return false
  return new Date(iso).getTime() <= Date.now()
}
</script>

<style scoped>
.action-center .intro { color: var(--muted); margin: 0; flex: 1; }
.toolbar { display: flex; align-items: center; gap: 1rem; margin-bottom: 1.25rem; flex-wrap: wrap; }
.toolbar-actions { display: flex; gap: 0.5rem; flex-shrink: 0; }
.btn-sync {
  background: #1e40af;
  color: #fff;
  border: none;
  padding: 0.45rem 0.85rem;
  border-radius: 8px;
  cursor: pointer;
  font: inherit;
  display: inline-flex;
  align-items: center;
  gap: 0.35rem;
}
.btn-sync:disabled { opacity: 0.6; cursor: not-allowed; }
.btn-refresh {
  background: transparent;
  border: 1px solid var(--border);
  color: var(--text);
  padding: 0.45rem 0.85rem;
  border-radius: 8px;
  cursor: pointer;
  font: inherit;
}
.sync-report {
  border: 1px solid var(--border);
  border-radius: 10px;
  padding: 0.85rem 1rem;
  margin-bottom: 1.25rem;
  background: var(--surface);
}
.sync-report.ok { border-color: #86efac; background: #f0fdf4; }
.sync-report.partial { border-color: #fcd34d; background: #fffbeb; }
.sync-report-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 0.5rem;
}
.sync-report-head h3 {
  margin: 0;
  font-size: 1rem;
  display: flex;
  align-items: center;
  gap: 0.4rem;
  flex-wrap: wrap;
}
.sync-time { font-weight: 400; font-size: 0.8rem; color: var(--muted); }
.sync-dismiss {
  border: none;
  background: transparent;
  font-size: 1.25rem;
  line-height: 1;
  cursor: pointer;
  color: var(--muted);
  padding: 0 0.25rem;
}
.sync-summary { margin: 0.35rem 0 0.5rem; font-size: 0.85rem; color: var(--muted); }
.sync-totals {
  display: flex;
  flex-wrap: wrap;
  gap: 0.65rem;
  font-size: 0.8rem;
  margin-bottom: 0.65rem;
}
.sync-totals span {
  background: var(--bg);
  border: 1px solid var(--border);
  border-radius: 999px;
  padding: 0.15rem 0.55rem;
}
.sync-channels {
  list-style: none;
  margin: 0;
  padding: 0;
  display: grid;
  gap: 0.45rem;
}
.sync-channels li {
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 0.5rem 0.65rem;
  background: var(--bg);
}
.sync-channels li.success { border-left: 3px solid #16a34a; }
.sync-channels li.skipped { border-left: 3px solid #ca8a04; }
.sync-channels li.error { border-left: 3px solid #dc2626; }
.ch-row {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  flex-wrap: wrap;
}
.ch-status {
  font-size: 0.68rem;
  font-weight: 700;
  text-transform: uppercase;
  padding: 0.1rem 0.35rem;
  border-radius: 4px;
  background: #e5e7eb;
}
.sync-channels li.success .ch-status { background: #bbf7d0; color: #166534; }
.sync-channels li.skipped .ch-status { background: #fef08a; color: #854d0e; }
.sync-channels li.error .ch-status { background: #fecaca; color: #991b1b; }
.ch-duration { margin-left: auto; font-size: 0.75rem; color: var(--muted); }
.ch-message { margin: 0.25rem 0 0; font-size: 0.82rem; color: var(--text); }
.panel.open-followups {
  border-color: #c7d2fe;
  background: linear-gradient(180deg, #f8fafc 0%, var(--surface) 100%);
}
.group-chip {
  font-size: 0.68rem;
  font-weight: 700;
  background: #eef2ff;
  color: #4338ca;
  padding: 0.1rem 0.4rem;
  border-radius: 4px;
}
.group-chip.muted-chip { background: #f3f4f6; color: #6b7280; }
.undo-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  flex-wrap: wrap;
  background: #ecfdf5;
  border: 1px solid #86efac;
  border-radius: 8px;
  padding: 0.55rem 0.75rem;
  margin-bottom: 0.75rem;
  font-size: 0.85rem;
}
.undo-btn, .reopen-btn {
  color: #166534;
  border-color: #86efac;
  font-weight: 600;
}
.time-tag.overdue { color: #b91c1c; font-weight: 700; }
.section-jump {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.5rem 0.75rem;
  margin-bottom: 1rem;
  padding: 0.55rem 0.75rem;
  background: #f8fafc;
  border: 1px solid var(--border);
  border-radius: 8px;
  font-size: 0.82rem;
}
.jump-label { color: var(--muted); font-weight: 600; }
.section-jump a {
  color: #4338ca;
  font-weight: 600;
  text-decoration: none;
}
.section-jump a:hover { text-decoration: underline; }
.actionable-heading {
  margin: 0.25rem 0 0.75rem;
}
.actionable-heading h2 {
  margin: 0 0 0.35rem;
  font-size: 1.05rem;
  display: flex;
  align-items: center;
  gap: 0.4rem;
}
.manage-collapsible { margin-top: 1rem; }
.manage-collapsible .manage-summary {
  cursor: pointer;
  list-style: none;
  margin: -0.25rem 0 0.5rem;
}
.manage-collapsible .manage-summary::-webkit-details-marker { display: none; }
.manage-collapsible .manage-summary h2 {
  margin: 0;
  font-size: 1rem;
  display: flex;
  align-items: center;
  gap: 0.4rem;
}
.manage-collapsible[open] .manage-summary { margin-bottom: 0.75rem; }
.recently-done {
  margin-top: 0.85rem;
  border-top: 1px dashed var(--border);
  padding-top: 0.65rem;
}
.recently-done summary {
  cursor: pointer;
  font-size: 0.82rem;
  color: var(--muted);
  margin-bottom: 0.5rem;
}
.follow-item.done { opacity: 0.85; background: #f9fafb; }
.grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 1rem;
}
.panel {
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 1rem;
  min-height: 280px;
  display: flex;
  flex-direction: column;
}
.panel.wide {
  margin-bottom: 1rem;
  min-height: auto;
}
.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 0.75rem;
}
.panel-head h2 {
  margin: 0;
  font-size: 1rem;
  display: flex;
  align-items: center;
  gap: 0.4rem;
}
.panel-hint {
  margin: 0 0 0.85rem;
  font-size: 0.82rem;
  color: var(--muted);
}
.count-pill {
  background: #e0e7ff;
  color: #3730a3;
  font-size: 0.75rem;
  font-weight: 700;
  padding: 0.15rem 0.55rem;
  border-radius: 999px;
}
.count-pill.warn { background: #fef3c7; color: #92400e; }
.item-list { display: flex; flex-direction: column; gap: 0.5rem; flex: 1; }
.item-card {
  text-align: left;
  width: 100%;
  background: var(--bg);
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 0.65rem 0.75rem;
  cursor: pointer;
}
.item-card:hover { border-color: #c7d2fe; background: #f8fafc; }
.item-top { display: flex; gap: 0.4rem; align-items: center; margin-bottom: 0.25rem; flex-wrap: wrap; }
.type-tag, .status-tag, .time-tag, .person-tag {
  font-size: 0.68rem;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.03em;
  color: var(--muted);
}
.item-title { font-weight: 600; font-size: 0.9rem; }
.item-sub { font-size: 0.8rem; color: var(--muted); margin-top: 0.2rem; }
.urgency-tag {
  font-size: 0.68rem;
  font-weight: 700;
  padding: 0.1rem 0.4rem;
  border-radius: 4px;
}
.u-high { background: #fee2e2; color: #991b1b; }
.u-medium { background: #fef3c7; color: #92400e; }
.u-low { background: #e5e7eb; color: #374151; }
.empty, .loading, .muted { color: var(--muted); font-size: 0.85rem; }

.tab-row { display: flex; gap: 0.4rem; margin-bottom: 0.85rem; }
.tab-btn {
  border: 1px solid var(--border);
  background: var(--bg);
  color: var(--text);
  padding: 0.35rem 0.75rem;
  border-radius: 999px;
  font-size: 0.85rem;
}
.tab-btn.active { background: #312e81; color: #fff; border-color: #312e81; }

.roster-block, .items-block {
  border: 1px solid var(--border);
  border-radius: 10px;
  padding: 0.75rem;
  margin-bottom: 0.75rem;
  background: var(--bg);
}
.roster-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 0.55rem;
  font-size: 0.85rem;
}
.roster-chips { display: flex; flex-wrap: wrap; gap: 0.4rem; margin-bottom: 0.65rem; }
.roster-chip {
  display: inline-flex;
  align-items: center;
  gap: 0.35rem;
  background: #eef2ff;
  color: #312e81;
  border-radius: 999px;
  padding: 0.2rem 0.55rem;
  font-size: 0.8rem;
}
.chip-role { color: #6366f1; font-size: 0.72rem; }
.chip-x {
  border: none;
  background: transparent;
  cursor: pointer;
  color: #6366f1;
  font-size: 1rem;
  line-height: 1;
  padding: 0;
}
.add-member-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 0.5rem;
  align-items: end;
}
.follow-item {
  display: flex;
  gap: 0.75rem;
  justify-content: space-between;
  align-items: flex-start;
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 0.65rem 0.75rem;
  margin-bottom: 0.45rem;
  background: var(--surface);
}
.follow-main { flex: 1; min-width: 0; }
.follow-actions { display: flex; gap: 0.35rem; flex-shrink: 0; }
.action-chip {
  font-size: 0.68rem;
  font-weight: 700;
  background: #dbeafe;
  color: #1e40af;
  padding: 0.1rem 0.4rem;
  border-radius: 4px;
}
.add-item-form {
  margin-top: 0.75rem;
  display: grid;
  gap: 0.55rem;
  border-top: 1px dashed var(--border);
  padding-top: 0.75rem;
}
.add-item-form label { display: grid; gap: 0.25rem; font-size: 0.8rem; color: var(--muted); }
.add-item-form input,
.add-item-form select,
.add-item-form textarea {
  width: 100%;
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 0.45rem 0.55rem;
  background: var(--surface);
  color: var(--text);
  font: inherit;
}
.form-row {
  display: grid;
  grid-template-columns: 1.4fr 1fr;
  gap: 0.55rem;
}
.btn-primary {
  justify-self: start;
  background: #312e81;
  color: #fff;
  border: none;
  border-radius: 8px;
  padding: 0.45rem 0.85rem;
  cursor: pointer;
}
.btn-primary:disabled { opacity: 0.5; cursor: not-allowed; }
.btn-sm {
  border: 1px solid var(--border);
  background: var(--bg);
  border-radius: 6px;
  padding: 0.25rem 0.5rem;
  font-size: 0.75rem;
  cursor: pointer;
}
.btn-sm.danger { color: #b91c1c; border-color: #fecaca; }
.follow-msg { margin: 0; font-size: 0.8rem; }
.follow-msg.ok { color: #166534; }
.follow-msg.error { color: #b91c1c; }
.form-hint { margin: 0; font-size: 0.75rem; color: var(--muted); }
.time-tag.overdue { color: #b91c1c; font-weight: 700; }

@media (max-width: 900px) {
  .grid { grid-template-columns: 1fr; }
  .form-row, .add-member-row { grid-template-columns: 1fr; }
  .follow-item { flex-direction: column; }
}
</style>
