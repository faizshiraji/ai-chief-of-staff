<template>
  <div v-if="open" class="capture-backdrop" @click.self="close">
    <div class="capture-panel">
      <div class="capture-head">
        <h2><i class="ti ti-bolt"></i> Quick capture</h2>
        <button class="btn-icon" @click="close"><i class="ti ti-x"></i></button>
      </div>
      <p class="hint">Say or type something like: "Met client X, follow up pricing Friday"</p>

      <div class="capture-input-row">
        <textarea
          v-model="text"
          rows="3"
          placeholder="Met Nazrul about AMC pricing — follow up Friday 10am…"
          :disabled="parsing || applying"
        />
        <button
          type="button"
          class="btn-voice"
          :class="{ listening }"
          :disabled="!voiceSupported || parsing || applying"
          :title="voiceSupported ? 'Voice input' : 'Voice not supported in this browser'"
          @click="toggleVoice"
        >
          <i :class="listening ? 'ti ti-microphone-off' : 'ti ti-microphone'"></i>
        </button>
      </div>

      <div class="capture-actions">
        <button class="btn-primary" :disabled="!text.trim() || parsing" @click="parseText">
          <i class="ti ti-sparkles"></i> {{ parsing ? 'Parsing…' : 'Parse' }}
        </button>
      </div>

      <p v-if="parseMessage" class="parse-msg">{{ parseMessage }}</p>

      <div v-if="parsed" class="preview">
        <label v-if="parsed.note" class="preview-block">
          <input v-model="flags.note" type="checkbox" />
          <div>
            <strong>Note</strong>
            <input v-model="parsed.note.title" class="inline-input" placeholder="Title" />
            <textarea v-model="parsed.note.content" rows="2" />
          </div>
        </label>

        <label v-if="parsed.task" class="preview-block">
          <input v-model="flags.task" type="checkbox" />
          <div>
            <strong>Task</strong>
            <input v-model="parsed.task.title" class="inline-input" placeholder="Task title" />
            <textarea v-model="parsed.task.actionDetail" rows="2" placeholder="Details" />
          </div>
        </label>

        <label v-if="parsed.calendar" class="preview-block">
          <input v-model="flags.calendar" type="checkbox" />
          <div>
            <strong>Calendar</strong>
            <input v-model="parsed.calendar.title" class="inline-input" placeholder="Event title" />
            <div class="row-2">
              <input v-model="calendarStart" type="datetime-local" />
              <input v-model="parsed.calendar.location" placeholder="Location" />
            </div>
          </div>
        </label>

        <p v-if="parsed.matchedContactName" class="matched">
          <i class="ti ti-user-check"></i> Matched contact: {{ parsed.matchedContactName }}
        </p>

        <button class="btn-primary" :disabled="applying || !hasSelection" @click="apply">
          <i class="ti ti-device-floppy"></i> {{ applying ? 'Saving…' : 'Create selected' }}
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch, onUnmounted } from 'vue'
import api from '@/api/client'

const props = defineProps({ open: Boolean })
const emit = defineEmits(['close', 'created'])

const text = ref('')
const parsing = ref(false)
const applying = ref(false)
const parsed = ref(null)
const parseMessage = ref('')
const listening = ref(false)
const flags = ref({ note: true, task: true, calendar: true })

const voiceSupported = typeof window !== 'undefined'
  && ('SpeechRecognition' in window || 'webkitSpeechRecognition' in window)

let recognition = null

const calendarStart = computed({
  get() {
    const raw = parsed.value?.calendar?.startAt
    if (!raw) return ''
    return String(raw).replace(' ', 'T').slice(0, 16)
  },
  set(val) {
    if (!parsed.value?.calendar) return
    parsed.value.calendar.startAt = val ? `${val}:00` : null
  }
})

const hasSelection = computed(() => {
  if (!parsed.value) return false
  return (flags.value.note && parsed.value.note)
    || (flags.value.task && parsed.value.task)
    || (flags.value.calendar && parsed.value.calendar)
})

watch(() => props.open, (isOpen) => {
  if (!isOpen) reset()
})

onUnmounted(stopVoice)

function reset() {
  text.value = ''
  parsed.value = null
  parseMessage.value = ''
  flags.value = { note: true, task: true, calendar: true }
  stopVoice()
}

function close() {
  emit('close')
}

async function parseText() {
  parsing.value = true
  parseMessage.value = ''
  try {
    const res = await api.post('/api/capture/parse', { text: text.value.trim() })
    parsed.value = res.data
    parseMessage.value = res.data.message || res.data.parseStatus
  } catch (e) {
    parseMessage.value = e.response?.data?.message || e.message || 'Parse failed'
  } finally {
    parsing.value = false
  }
}

async function apply() {
  applying.value = true
  try {
    const body = {
      createNote: flags.value.note,
      createTask: flags.value.task,
      createCalendar: flags.value.calendar,
      note: parsed.value?.note,
      task: parsed.value?.task,
      calendar: parsed.value?.calendar
    }
    const res = await api.post('/api/capture/apply', body)
    emit('created', res.data)
    close()
  } catch (e) {
    parseMessage.value = e.response?.data?.message || e.message || 'Save failed'
  } finally {
    applying.value = false
  }
}

function toggleVoice() {
  if (!voiceSupported) return
  if (listening.value) {
    stopVoice()
    return
  }
  const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition
  recognition = new SpeechRecognition()
  recognition.lang = 'en-US'
  recognition.interimResults = true
  recognition.onresult = (event) => {
    let transcript = ''
    for (let i = event.resultIndex; i < event.results.length; i++) {
      transcript += event.results[i][0].transcript
    }
    text.value = transcript.trim()
  }
  recognition.onerror = () => stopVoice()
  recognition.onend = () => { listening.value = false }
  recognition.start()
  listening.value = true
}

function stopVoice() {
  if (recognition) {
    recognition.stop()
    recognition = null
  }
  listening.value = false
}
</script>

<style scoped>
.capture-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.45);
  z-index: 100;
  display: flex;
  align-items: flex-start;
  justify-content: center;
  padding: 4rem 1rem 1rem;
}
.capture-panel {
  width: min(640px, 100%);
  background: var(--surface);
  border-radius: 12px;
  border: 1px solid var(--border);
  padding: 1.25rem;
  box-shadow: 0 20px 40px rgba(0,0,0,0.15);
}
.capture-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 0.5rem;
}
.capture-head h2 { margin: 0; font-size: 1.1rem; display: flex; align-items: center; gap: 0.4rem; }
.hint { color: var(--muted); font-size: 0.85rem; margin: 0 0 0.75rem; }
.capture-input-row { display: flex; gap: 0.5rem; }
textarea, .inline-input, input[type="datetime-local"], input[placeholder] {
  width: 100%;
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 0.55rem 0.65rem;
  font-family: inherit;
  font-size: 0.9rem;
}
.btn-voice {
  flex-shrink: 0;
  width: 44px;
  background: var(--bg);
  border: 1px solid var(--border);
  border-radius: 8px;
  color: var(--text);
}
.btn-voice.listening { background: #fee2e2; color: #991b1b; border-color: #fecaca; }
.capture-actions { margin-top: 0.75rem; }
.parse-msg { font-size: 0.8rem; color: var(--muted); margin: 0.5rem 0 0; }
.preview { margin-top: 1rem; display: flex; flex-direction: column; gap: 0.75rem; }
.preview-block {
  display: flex;
  gap: 0.6rem;
  align-items: flex-start;
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 0.65rem;
  background: var(--bg);
}
.preview-block strong { display: block; margin-bottom: 0.35rem; font-size: 0.8rem; }
.row-2 { display: grid; grid-template-columns: 1fr 1fr; gap: 0.5rem; margin-top: 0.35rem; }
.matched { font-size: 0.8rem; color: #166534; margin: 0; }
.btn-icon {
  background: transparent;
  border: none;
  color: var(--muted);
  padding: 0.25rem;
  font-size: 1.1rem;
}
</style>
