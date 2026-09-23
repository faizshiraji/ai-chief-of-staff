<template>
  <Teleport to="body">
  <div v-if="open" class="modal-backdrop" @click.self="$emit('close')">
    <div class="modal convert-modal" @click.stop>
      <h2>আমার কাজে রূপান্তর</h2>
      <p class="subtitle bn-text">{{ task?.summaryBn || task?.title }}</p>

      <div v-if="step === 'pick'" class="action-grid">
        <button
          v-for="opt in actionOptions"
          :key="opt.id"
          type="button"
          class="action-card"
          @click="pickAction(opt.id)"
        >
          <i :class="`ti ${opt.icon}`"></i>
          <strong>{{ opt.label }}</strong>
          <span>{{ opt.hint }}</span>
        </button>
      </div>

      <form v-else @submit.prevent="submit">
        <button type="button" class="back-link" @click="step = 'pick'">
          <i class="ti ti-arrow-left"></i> অন্য অ্যাকশন বেছে নিন
        </button>

        <template v-if="actionType === 'DO_NOW'">
          <label>
            <span>আপনি কী করবেন? *</span>
            <input v-model="form.reminderLabel" required placeholder="প্রপোজাল রিভিউ, কলব্যাক, ডকুমেন্ট সাইন…" />
          </label>
          <label>
            <span>রিমাইন্ডার সময় *</span>
            <input v-model="form.reminderAt" type="datetime-local" required />
          </label>
          <p class="hint">ক্যালেন্ডারে আপনার কাজ দেখা যাবে এবং নির্ধারিত সময়ে নোটিফিকেশন পাবেন।</p>
        </template>

        <template v-else-if="actionType === 'MEETING'">
          <label><span>Meeting title *</span><input v-model="form.calendarTitle" required /></label>
          <label><span>Start *</span><input v-model="form.startAt" type="datetime-local" required /></label>
          <label><span>End</span><input v-model="form.endAt" type="datetime-local" /></label>
          <label><span>Location</span><input v-model="form.location" placeholder="Office / Zoom link" /></label>
          <AttendeePicker v-model="form.attendees" :contacts="contacts" />
          <label><span>Reminder (minutes before)</span><input v-model.number="form.reminderMinutes" type="number" min="0" /></label>
          <label><span>Notes</span><textarea v-model="form.description" rows="3" /></label>
        </template>

        <template v-else-if="actionType === 'CALL'">
          <label><span>Call about *</span><input v-model="form.calendarTitle" required /></label>
          <label><span>Call time *</span><input v-model="form.startAt" type="datetime-local" required /></label>
          <label><span>Duration (end time)</span><input v-model="form.endAt" type="datetime-local" /></label>
          <ContactSearchSelect
            v-model="form.callContactId"
            :contacts="sortedContacts"
            label="Who to call"
            placeholder="Search name, role, email, phone…"
            :show-all-on-focus="true"
          />
          <label><span>Reminder (minutes before)</span><input v-model.number="form.reminderMinutes" type="number" min="0" /></label>
          <label><span>Call notes</span><textarea v-model="form.description" rows="3" /></label>
        </template>

        <template v-else-if="actionType === 'ASK'">
          <ContactSearchSelect
            v-model="form.delegateContactId"
            :contacts="sortedContacts"
            label="কাকে জিজ্ঞাসা করবেন? *"
            placeholder="নাম, ভূমিকা, ইমেইল দিয়ে খুঁজুন…"
            :allow-none="false"
            :required="true"
            :show-all-on-focus="true"
          />
          <label>
            <span>বিষয় / বার্তা *</span>
            <textarea v-model="form.delegateMessage" rows="5" required placeholder="তাদের জিজ্ঞাসা করুন…" />
          </label>
          <label>
            <span>কখন পাঠাবেন / ফলোআপ করবেন? *</span>
            <input v-model="form.startAt" type="datetime-local" required />
          </label>
          <label><span>রিমাইন্ডার (মিনিট আগে)</span><input v-model.number="form.reminderMinutes" type="number" min="0" /></label>
          <p class="hint">ক্যালেন্ডারে আপনার কাজ দেখা যাবে এবং বার্তা ড্রাফট প্রস্তুত হবে — ম্যানুয়ালি পাঠাতে হবে।</p>
        </template>

        <template v-else-if="actionType === 'EMAIL'">
          <label><span>প্রাপক</span><input :value="recipientLabel" readonly /></label>
          <label><span>বিষয়</span><input v-model="form.draftSubject" placeholder="Re: …" /></label>
          <label>
            <span>ইমেইল বডি *</span>
            <textarea v-model="form.draftBody" rows="7" required />
          </label>
          <label>
            <span>কখন ইমেইল পাঠাবেন? *</span>
            <input v-model="form.startAt" type="datetime-local" required />
          </label>
          <label><span>রিমাইন্ডার (মিনিট আগে)</span><input v-model.number="form.reminderMinutes" type="number" min="0" /></label>
          <p class="hint">ক্যালেন্ডারে আপনার কাজ দেখা যাবে এবং ইমেইল ড্রাফট সংরক্ষিত হবে।</p>
        </template>

        <p v-if="error" class="save-error">{{ error }}</p>

        <div class="modal-actions">
          <button type="button" class="btn-outline" @click="$emit('close')">বাতিল</button>
          <button type="submit" class="btn-primary" :disabled="saving">
            {{ saving ? 'Saving…' : submitLabel }}
          </button>
        </div>
      </form>
    </div>
  </div>
  </Teleport>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import api from '@/api/client'
import AttendeePicker from '@/components/AttendeePicker.vue'
import ContactSearchSelect from '@/components/ContactSearchSelect.vue'
import { ACTION_OPTIONS } from '@/utils/taskLabels'

const props = defineProps({
  open: Boolean,
  task: Object,
  contacts: { type: Array, default: () => [] },
  initialActionType: { type: String, default: null }
})

const emit = defineEmits(['close', 'converted'])

const step = ref('pick')
const actionType = ref(null)
const saving = ref(false)
const error = ref('')

const actionOptions = ACTION_OPTIONS.map(opt => ({
  id: opt.id,
  icon: opt.icon,
  label: opt.labelBn,
  hint: opt.hintBn
}))

const form = reactive({
  reminderLabel: '',
  reminderAt: '',
  calendarTitle: '',
  description: '',
  location: '',
  startAt: '',
  endAt: '',
  attendees: [],
  reminderMinutes: 30,
  callContactId: null,
  delegateContactId: null,
  delegateMessage: '',
  draftSubject: '',
  draftBody: ''
})

const sortedContacts = computed(() =>
  [...props.contacts].sort((a, b) => (a.name || '').localeCompare(b.name || ''))
)

const recipientLabel = computed(() => {
  const task = props.task
  if (!task) return '—'
  if (task.sourceSenderName) return task.sourceSenderName
  if (task.sourceContactId) {
    const c = props.contacts.find(x => x.id === task.sourceContactId)
    return c?.name || 'Contact'
  }
  return 'Original sender'
})

const submitLabel = computed(() => {
  const map = {
    DO_NOW: 'আমার কাজ তৈরি করুন',
    MEETING: 'আমার কাজ তৈরি করুন',
    CALL: 'আমার কাজ তৈরি করুন',
    ASK: 'আমার কাজ তৈরি করুন',
    EMAIL: 'আমার কাজ তৈরি করুন'
  }
  return map[actionType.value] || 'আমার কাজ তৈরি করুন'
})

watch(
  () => [props.open, props.initialActionType, props.task?.id],
  ([isOpen, initialType]) => {
    if (!isOpen) {
      step.value = 'pick'
      actionType.value = null
      error.value = ''
      return
    }
    error.value = ''
    resetForm()
    if (initialType) {
      actionType.value = initialType
      step.value = 'form'
    } else {
      step.value = 'pick'
      actionType.value = null
    }
  }
)

function resetForm() {
  const task = props.task
  const now = new Date()
  const inOneHour = new Date(now.getTime() + 60 * 60 * 1000)
  const tomorrow10 = new Date(now)
  tomorrow10.setDate(tomorrow10.getDate() + 1)
  tomorrow10.setHours(10, 0, 0, 0)
  const tomorrow11 = new Date(tomorrow10.getTime() + 60 * 60 * 1000)

  form.reminderLabel = task?.reminderLabel || task?.summaryBn || task?.title || ''
  form.reminderAt = toLocalInput(inOneHour)
  form.calendarTitle = task?.summaryBn || task?.title || ''
  form.description = task?.actionDetailBn || task?.actionDetail || ''
  form.location = ''
  form.startAt = toLocalInput(tomorrow10)
  form.endAt = toLocalInput(tomorrow11)
  form.attendees = task?.sourceContactId
    ? [{ contactId: task.sourceContactId, priority: 3 }]
    : []
  form.reminderMinutes = 30
  form.callContactId = task?.sourceContactId || task?.delegateContactId || null
  form.delegateContactId = task?.delegateContactId || task?.sourceContactId || null
  form.delegateMessage = task?.delegateMessage || (task?.title ? `Could you help with: ${task.title}` : '')
  form.draftSubject = ''
  form.draftBody = task?.actionDetailBn || task?.actionDetail || ''
}

function pickAction(id) {
  actionType.value = id
  step.value = 'form'
  error.value = ''
}

function toLocalInput(date) {
  const pad = n => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`
}

function toIso(local) {
  if (!local) return null
  return new Date(local).toISOString()
}

function buildPayload() {
  const base = { actionType: actionType.value }
  if (actionType.value === 'DO_NOW') {
    return {
      ...base,
      reminderLabel: form.reminderLabel,
      reminderAt: toIso(form.reminderAt)
    }
  }
  if (actionType.value === 'MEETING') {
    return {
      ...base,
      calendarTitle: form.calendarTitle,
      description: form.description,
      location: form.location,
      startAt: toIso(form.startAt),
      endAt: form.endAt ? toIso(form.endAt) : null,
      reminderMinutes: form.reminderMinutes,
      attendees: form.attendees
    }
  }
  if (actionType.value === 'CALL') {
    const attendees = form.callContactId
      ? [{ contactId: form.callContactId, priority: 3 }]
      : []
    return {
      ...base,
      calendarTitle: form.calendarTitle,
      description: form.description,
      location: 'Phone call',
      startAt: toIso(form.startAt),
      endAt: form.endAt ? toIso(form.endAt) : null,
      reminderMinutes: form.reminderMinutes,
      attendees
    }
  }
  if (actionType.value === 'ASK') {
    return {
      ...base,
      delegateContactId: form.delegateContactId,
      delegateMessage: form.delegateMessage,
      startAt: toIso(form.startAt),
      reminderMinutes: form.reminderMinutes
    }
  }
  if (actionType.value === 'EMAIL') {
    return {
      ...base,
      draftBody: form.draftBody,
      draftSubject: form.draftSubject || null,
      startAt: toIso(form.startAt),
      reminderMinutes: form.reminderMinutes
    }
  }
  return base
}

async function submit() {
  if (!props.task?.id) return
  saving.value = true
  error.value = ''
  try {
    const res = await api.post(`/api/tasks/${props.task.id}/convert`, buildPayload())
    emit('converted', res.data)
    emit('close')
  } catch (e) {
    error.value = e.response?.data?.message || e.message || 'Could not convert task'
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.modal-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.45);
  z-index: 200;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 1rem;
}
.modal {
  background: var(--surface);
  border-radius: 12px;
  border: 1px solid var(--border);
  padding: 1.25rem;
  max-height: 90vh;
  overflow-y: auto;
  box-shadow: 0 20px 40px rgba(0, 0, 0, 0.15);
}
.convert-modal { max-width: 520px; width: 100%; }
.convert-modal h2 { margin: 0 0 0.25rem; font-size: 1.15rem; }
.bn-text { line-height: 1.5; }
.subtitle { color: var(--muted); font-size: 0.9rem; margin: 0 0 1rem; }
.action-grid { display: grid; grid-template-columns: 1fr; gap: 0.5rem; }
.action-card {
  display: grid;
  grid-template-columns: auto 1fr;
  grid-template-rows: auto auto;
  gap: 0.15rem 0.75rem;
  text-align: left;
  padding: 0.85rem 1rem;
  border: 1px solid var(--border);
  border-radius: 10px;
  background: var(--surface);
  cursor: pointer;
  font-family: inherit;
}
.action-card:hover { border-color: var(--accent); background: var(--bg); }
.action-card i { grid-row: span 2; font-size: 1.25rem; color: var(--accent); align-self: center; }
.action-card strong { font-size: 0.95rem; }
.action-card span { grid-column: 2; color: var(--muted); font-size: 0.8rem; }
.back-link {
  background: none;
  border: none;
  color: var(--accent);
  cursor: pointer;
  padding: 0;
  margin-bottom: 1rem;
  font-family: inherit;
  font-size: 0.85rem;
}
.hint { color: var(--muted); font-size: 0.8rem; margin: 0.5rem 0 0; }
.save-error { color: #b91c1c; font-size: 0.85rem; }
label { display: block; margin-bottom: 0.75rem; }
label span { display: block; font-size: 0.8rem; color: var(--muted); margin-bottom: 0.25rem; }
input, select, textarea {
  width: 100%;
  padding: 0.5rem 0.65rem;
  border: 1px solid var(--border);
  border-radius: 8px;
  font-family: inherit;
  background: var(--bg);
}
.modal-actions { display: flex; justify-content: flex-end; gap: 0.5rem; margin-top: 1rem; }
</style>
