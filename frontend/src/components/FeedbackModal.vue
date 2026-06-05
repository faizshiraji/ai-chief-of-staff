<template>
  <div v-if="open" class="modal-backdrop" @click.self="$emit('skip')">
    <div class="modal">
      <h3>{{ title }}</h3>
      <p class="hint">Optional — helps tune AI over time</p>
      <label>
        <span>Reason</span>
        <select v-model="form.feedbackType">
          <option value="">Skip feedback</option>
          <option value="WRONG_URGENCY">Wrong urgency</option>
          <option value="WRONG_DELEGATE">Wrong delegate</option>
          <option value="WRONG_ACTION">Wrong suggested action</option>
          <option value="OTHER">Other</option>
        </select>
      </label>
      <label v-if="form.feedbackType === 'WRONG_URGENCY'">
        <span>Correct urgency</span>
        <select v-model="form.correctedUrgency">
          <option value="HIGH">HIGH</option>
          <option value="MEDIUM">MEDIUM</option>
          <option value="LOW">LOW</option>
        </select>
      </label>
      <label>
        <span>Notes</span>
        <textarea v-model="form.feedbackReason" rows="3" placeholder="What was wrong?" />
      </label>
      <div class="actions">
        <button type="button" class="btn-dismiss" @click="$emit('skip')">Skip</button>
        <button type="button" class="btn-primary" @click="submit">Confirm</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, watch } from 'vue'

const props = defineProps({
  open: Boolean,
  title: { type: String, default: 'Feedback' },
  originalUrgency: String
})
const emit = defineEmits(['confirm', 'skip'])

const form = reactive({
  feedbackType: '',
  feedbackReason: '',
  correctedUrgency: ''
})

watch(() => props.open, (v) => {
  if (v) {
    form.feedbackType = ''
    form.feedbackReason = ''
    form.correctedUrgency = props.originalUrgency || 'MEDIUM'
  }
})

function submit() {
  emit('confirm', {
    feedbackType: form.feedbackType || undefined,
    feedbackReason: form.feedbackReason || undefined,
    originalUrgency: props.originalUrgency,
    correctedUrgency: form.feedbackType === 'WRONG_URGENCY' ? form.correctedUrgency : undefined
  })
}
</script>

<style scoped>
.modal-backdrop {
  position: fixed; inset: 0; background: rgba(15,23,42,0.45);
  z-index: 200; display: flex; align-items: center; justify-content: center; padding: 1rem;
}
.modal {
  background: var(--surface); border-radius: 12px; border: 1px solid var(--border);
  padding: 1.25rem; width: min(420px, 100%);
}
.modal h3 { margin: 0 0 0.25rem; }
.hint { color: var(--muted); font-size: 0.85rem; margin: 0 0 1rem; }
label { display: block; margin-bottom: 0.75rem; }
label span { display: block; font-size: 0.8rem; color: var(--muted); margin-bottom: 0.25rem; }
select, textarea {
  width: 100%; border: 1px solid var(--border); border-radius: 8px;
  padding: 0.5rem; font-family: inherit;
}
.actions { display: flex; justify-content: flex-end; gap: 0.5rem; margin-top: 0.5rem; }
</style>
