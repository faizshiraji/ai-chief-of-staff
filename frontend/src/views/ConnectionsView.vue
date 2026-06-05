<template>
  <div class="connections-view">
    <div v-if="store.loading" class="loading">Connecting to backend…</div>
    <div v-else-if="store.error" class="error-banner">{{ store.error }}</div>

    <div class="card exchange-card">
      <div class="card-header">
        <i class="ti ti-mail"></i>
        <h2>Microsoft Exchange</h2>
        <span class="pill" :class="store.exchange.connected ? 'ok' : 'warn'">
          {{ store.exchange.connected ? 'Configured' : 'Not configured' }}
        </span>
      </div>
      <p class="card-desc">
        Same settings as macOS Mail → Accounts → Microsoft Exchange. Authentication: Username and Password.
      </p>

      <form class="exchange-form" @submit.prevent="saveSettings">
        <h3 class="section-title">Personal information</h3>
        <div class="form-row">
          <label class="full-width">
            <span>Email address</span>
            <input v-model="form.email" type="email" placeholder="faiz.shiraji@cg-bd.com" required />
          </label>
        </div>

        <h3 class="section-title">Authentication</h3>
        <div class="form-row">
          <label class="full-width">
            <span>Method</span>
            <select v-model="form.connectionType">
              <option value="EWS">Microsoft Exchange (EWS) — like macOS Mail</option>
              <option value="IMAP">IMAP (alternative)</option>
            </select>
          </label>
        </div>
        <div class="form-row">
          <label>
            <span>Username</span>
            <input v-model="form.username" type="text" placeholder="faiz.shiraji@cg-bd.com" required />
          </label>
          <label>
            <span>Domain <small>(optional — e.g. CG-BD)</small></span>
            <input v-model="form.domain" type="text" placeholder="CG-BD" />
          </label>
        </div>
        <div class="form-row">
          <label class="full-width">
            <span>Password</span>
            <input
              v-model="form.password"
              type="password"
              :placeholder="store.exchange.passwordSet ? '•••••••• (leave blank to keep)' : 'Your mailbox password'"
              :required="!store.exchange.passwordSet"
            />
          </label>
        </div>

        <template v-if="form.connectionType === 'EWS'">
          <h3 class="section-title">Server information</h3>
          <div class="form-row">
            <label class="full-width">
              <span>Exchange server <small>(optional — autodiscover if blank)</small></span>
              <input v-model="form.exchangeServer" type="text" placeholder="mail.cg-bd.com" />
            </label>
          </div>
        </template>

        <template v-else>
          <h3 class="section-title">IMAP server</h3>
          <div class="form-row">
            <label>
              <span>Server</span>
              <input v-model="form.imapHost" type="text" placeholder="mail.cg-bd.com" />
            </label>
            <label>
              <span>Port</span>
              <input v-model.number="form.imapPort" type="number" min="1" max="65535" />
            </label>
          </div>
          <div class="form-row">
            <label class="checkbox-label">
              <input v-model="form.useSsl" type="checkbox" />
              <span>Use SSL/TLS</span>
            </label>
          </div>
        </template>

        <label class="checkbox-label enable-row">
          <input v-model="form.enabled" type="checkbox" />
          <span>Enable mailbox polling (every 60 seconds)</span>
        </label>

        <p v-if="saveSuccess" class="test-result ok">
          <i class="ti ti-check"></i> Settings saved successfully
        </p>
        <p v-if="saveError" class="error-msg">
          <i class="ti ti-alert-circle"></i> {{ saveError }}
        </p>
        <p v-if="store.exchange.lastError && !testResult?.success && !saveSuccess" class="error-msg">
          <i class="ti ti-alert-circle"></i> Last poll error: {{ store.exchange.lastError }}
        </p>
        <p v-if="testResult" class="test-result" :class="testResult.success ? 'ok' : 'err'">
          {{ testResult.message }}
        </p>

        <div class="form-actions">
          <button type="button" class="btn-outline" :disabled="saving || testing" @click="testConnection">
            <i class="ti ti-plug-connected"></i> Test connection
          </button>
          <button type="submit" class="btn-primary" :disabled="saving || testing">
            <i class="ti ti-device-floppy"></i> {{ saving ? 'Saving…' : 'Save settings' }}
          </button>
        </div>
      </form>
    </div>

    <div class="card exchange-card">
      <div class="card-header">
        <i class="ti ti-brain"></i>
        <h2>Claude API</h2>
        <span class="pill" :class="store.claude.configured ? 'ok' : 'warn'">
          {{ store.claude.configured ? 'Configured' : 'Missing key' }}
        </span>
      </div>
      <p class="card-desc">Anthropic API for message analysis. Key is stored in the database (never shown after save).</p>
      <form class="exchange-form" @submit.prevent="saveClaude">
        <div class="form-row">
          <label class="full-width">
            <span>API key</span>
            <input
              v-model="claudeForm.apiKey"
              type="password"
              :placeholder="store.claude.apiKeySet ? '•••••••• (leave blank to keep)' : 'sk-ant-api03-...'"
            />
          </label>
        </div>
        <div class="form-row">
          <label class="full-width">
            <span>API URL</span>
            <input v-model="claudeForm.apiUrl" type="url" />
          </label>
        </div>
        <div class="form-row">
          <label>
            <span>Haiku model (P2/P3)</span>
            <input v-model="claudeForm.haikuModel" type="text" />
          </label>
          <label>
            <span>Sonnet model (P1)</span>
            <input v-model="claudeForm.sonnetModel" type="text" />
          </label>
        </div>
        <div class="form-row">
          <label>
            <span>Sonnet priority threshold</span>
            <input v-model.number="claudeForm.sonnetPriorityThreshold" type="number" min="1" max="4" />
          </label>
          <label>
            <span>API version</span>
            <input v-model="claudeForm.apiVersion" type="text" />
          </label>
        </div>
        <label class="checkbox-label enable-row">
          <input v-model="claudeForm.enabled" type="checkbox" />
          <span>Enable Claude analysis</span>
        </label>
        <p v-if="claudeTestResult" class="test-result" :class="claudeTestResult.success ? 'ok' : 'err'">
          {{ claudeTestResult.message }}
        </p>
        <div class="form-actions">
          <button type="button" class="btn-outline" :disabled="claudeSaving || claudeTesting" @click="testClaude">
            <i class="ti ti-plug-connected"></i> Test API
          </button>
          <button type="submit" class="btn-primary" :disabled="claudeSaving || claudeTesting">
            <i class="ti ti-device-floppy"></i> {{ claudeSaving ? 'Saving…' : 'Save' }}
          </button>
        </div>
      </form>
    </div>

    <div class="card exchange-card">
      <div class="card-header">
        <i class="ti ti-bell-ringing"></i>
        <h2>FCM push</h2>
        <span class="pill" :class="store.fcm.available ? 'ok' : 'warn'">
          {{ store.fcm.available ? 'Ready' : 'Not configured' }}
        </span>
      </div>
      <p class="card-desc">
        Firebase Cloud Messaging for browser alerts (reminders, HIGH urgency). Paste service account JSON from Firebase Console.
      </p>
      <form class="exchange-form" @submit.prevent="saveFcm">
        <label class="checkbox-label enable-row">
          <input v-model="fcmForm.enabled" type="checkbox" />
          <span>Enable FCM push notifications</span>
        </label>
        <div class="form-row">
          <label class="full-width">
            <span>Service account JSON (backend)</span>
            <textarea
              v-model="fcmForm.serviceAccountJson"
              rows="5"
              :placeholder="store.fcm.serviceAccountSet
                ? '•••••••• already saved — paste new JSON to replace'
                : 'Paste contents of firebase-service-account.json'"
            />
          </label>
        </div>
        <h3 class="section-title">Web client (browser)</h3>
        <div class="form-row">
          <label>
            <span>Web API key</span>
            <input v-model="fcmForm.webApiKey" type="text" placeholder="AIza..." />
          </label>
          <label>
            <span>Project ID</span>
            <input v-model="fcmForm.projectId" type="text" />
          </label>
        </div>
        <div class="form-row">
          <label>
            <span>Messaging sender ID</span>
            <input v-model="fcmForm.messagingSenderId" type="text" />
          </label>
          <label>
            <span>App ID</span>
            <input v-model="fcmForm.appId" type="text" />
          </label>
        </div>
        <div class="form-row">
          <label class="full-width">
            <span>VAPID public key (Web Push certificate)</span>
            <input v-model="fcmForm.vapidPublicKey" type="text" />
          </label>
        </div>
        <p class="hint">Registered devices: {{ store.fcm.registeredDevices }}</p>
        <p v-if="fcmTestResult" class="test-result" :class="fcmTestResult.success ? 'ok' : 'err'">
          {{ fcmTestResult.message }}
        </p>
        <div class="form-actions">
          <button type="button" class="btn-outline" :disabled="fcmSaving || fcmTesting" @click="testFcm">
            <i class="ti ti-bell"></i> Test push
          </button>
          <button type="submit" class="btn-primary" :disabled="fcmSaving || fcmTesting">
            <i class="ti ti-device-floppy"></i> {{ fcmSaving ? 'Saving…' : 'Save' }}
          </button>
        </div>
      </form>
    </div>

    <div class="card exchange-card">
      <div class="card-header">
        <i class="ti ti-coin"></i>
        <h2>AI cost limits</h2>
        <span class="pill" :class="costLimitClass">
          {{ costLimitLabel }}
        </span>
      </div>
      <p class="card-desc">Set daily/monthly USD caps. FCM alert fires when threshold is crossed.</p>
      <form class="exchange-form" @submit.prevent="saveCost">
        <div class="form-row">
          <label>
            <span>Daily limit (USD)</span>
            <input v-model.number="costForm.dailyLimitUsd" type="number" min="0" step="0.01" placeholder="e.g. 2.00" />
          </label>
          <label>
            <span>Monthly limit (USD)</span>
            <input v-model.number="costForm.monthlyLimitUsd" type="number" min="0" step="0.01" placeholder="e.g. 50.00" />
          </label>
        </div>
        <div class="form-row">
          <label>
            <span>Alert at % of limit</span>
            <input v-model.number="costForm.alertThresholdPct" type="number" min="50" max="100" />
          </label>
          <label>
            <span>When limit hit</span>
            <select v-model="costForm.enforceMode">
              <option value="WARN">Warn only (still analyze)</option>
              <option value="BLOCK">Block API calls</option>
              <option value="DEFER">Defer to batch queue</option>
            </select>
          </label>
        </div>
        <label class="checkbox-row">
          <input v-model="costForm.alertEnabled" type="checkbox" />
          <span>Send FCM alert when crossing limit threshold</span>
        </label>
        <label class="checkbox-row">
          <input v-model="costForm.realtimeStarredOverride" type="checkbox" />
          <span>Starred contacts bypass batch deferral (real-time analysis)</span>
        </label>
        <label class="checkbox-row">
          <input v-model="costForm.smartExtractEnabled" type="checkbox" />
          <span>Smart email extract (subject + first paragraph, trim signature)</span>
        </label>
        <p v-if="store.costStats.todayCostUsd != null" class="hint">
          Today: ${{ formatCost(store.costStats.todayCostUsd) }}
          <span v-if="store.costStats.dailyPct != null"> ({{ store.costStats.dailyPct }}% of daily)</span>
          · Month: ${{ formatCost(store.costStats.monthCostUsd) }}
        </p>
        <div class="form-actions">
          <button type="submit" class="btn-primary" :disabled="costSaving">
            <i class="ti ti-device-floppy"></i> {{ costSaving ? 'Saving…' : 'Save limits' }}
          </button>
        </div>
      </form>
    </div>

    <div class="card exchange-card">
      <div class="card-header">
        <i class="ti ti-shield-check"></i>
        <h2>Reliability & fail-safe</h2>
      </div>
      <p class="card-desc">Pause AI, queue on API failure, Exchange stale alerts, WhatsApp delivery retry.</p>
      <form class="exchange-form" @submit.prevent="saveReliability">
        <label class="checkbox-row">
          <input v-model="reliabilityForm.pauseAi" type="checkbox" />
          <span>Pause AI analysis (fallback only)</span>
        </label>
        <label class="checkbox-row">
          <input v-model="reliabilityForm.queueOnApiFailure" type="checkbox" />
          <span>Queue messages when Claude API fails</span>
        </label>
        <label class="checkbox-row">
          <input v-model="reliabilityForm.exchangeAlertEnabled" type="checkbox" />
          <span>Alert when Exchange polling goes stale</span>
        </label>
        <div class="form-row">
          <label>
            <span>Exchange stale after (minutes)</span>
            <input v-model.number="reliabilityForm.exchangeStaleMinutes" type="number" min="2" max="60" />
          </label>
        </div>
        <label class="checkbox-row">
          <input v-model="reliabilityForm.whatsappRetryEnabled" type="checkbox" />
          <span>Auto-retry failed WhatsApp deliveries</span>
        </label>
        <div class="form-actions">
          <button type="submit" class="btn-primary" :disabled="reliabilitySaving">
            <i class="ti ti-device-floppy"></i> {{ reliabilitySaving ? 'Saving…' : 'Save' }}
          </button>
        </div>
      </form>
    </div>

    <div class="card-grid">
      <div class="card">
        <div class="card-header"><i class="ti ti-heartbeat"></i><h2>System</h2></div>
        <dl class="detail-list">
          <dt>Status</dt><dd><span class="pill ok">{{ store.health.status }}</span></dd>
          <dt>WebSocket</dt>
          <dd><span class="pill" :class="store.wsConnected ? 'ok' : 'warn'">{{ store.wsConnected ? 'Live' : 'Offline' }}</span></dd>
          <dt>Claude API</dt>
          <dd><span class="pill" :class="store.health.claudeConfigured ? 'ok' : 'warn'">{{ store.health.claudeConfigured ? 'Configured' : 'Missing key' }}</span></dd>
          <dt>WhatsApp bridge</dt>
          <dd><span class="pill" :class="store.health.whatsappBridgeConnected ? 'ok' : 'warn'">{{ store.health.whatsappBridgeConnected ? 'Connected' : 'Offline' }}</span></dd>
          <dt>FCM push</dt>
          <dd><span class="pill" :class="store.health.fcmAvailable ? 'ok' : 'warn'">{{ store.health.fcmAvailable ? 'Ready' : 'Not configured' }}</span></dd>
          <dt>Dedup backend</dt>
          <dd><span class="pill" :class="store.health.dedupBackend === 'redis' ? 'ok' : 'warn'">{{ store.health.dedupBackend || 'in-memory' }}</span></dd>
        </dl>
        <button class="btn-outline" @click="refresh"><i class="ti ti-refresh"></i> Refresh</button>
      </div>
      <div class="card">
        <div class="card-header">
          <i class="ti ti-brand-whatsapp"></i>
          <h2>WhatsApp</h2>
          <span class="pill" :class="store.health.whatsappBridgeConnected ? 'ok' : 'warn'">
            {{ store.health.whatsappBridgeConnected ? 'Connected' : 'Not connected' }}
          </span>
        </div>
        <p class="hint">
          <strong>Docker:</strong> <code>docker compose up -d whatsapp-bridge</code>
          → <a :href="whatsappUrl" target="_blank">{{ whatsappHost }}</a> (scan QR on first run)
        </p>
        <p class="hint subtle">
          <strong>Local dev:</strong> <code>node index.js</code> in <code>whatsapp-bridge/</code>
          → <a href="http://localhost:3000" target="_blank">localhost:3000</a>
        </p>
      </div>
    </div>

    <div class="card troubleshooting">
      <div class="card-header"><i class="ti ti-help"></i><h2>Exchange troubleshooting</h2></div>
      <ul class="tips-list">
        <li><strong>401 Unauthorized</strong> — wrong password, disabled EWS, or account policy blocks API access. Try the working service account first (e.g. devops@cg-bd.com).</li>
        <li><strong>IMAP connection refused</strong> — use EWS only; port 993 may be blocked on your network.</li>
        <li><strong>Test connection</strong> returns separate <code>ewsError</code> and <code>imapError</code> — read both before saving.</li>
        <li><strong>Domain field</strong> — only needed if your org uses DOMAIN\username format; leave blank for UPN (email@domain).</li>
        <li>After saving, polling runs every 60 seconds — check <code>lastError</code> above if mail stops syncing.</li>
      </ul>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted, watch, computed } from 'vue'
import { useAssistantStore } from '@/stores/assistantStore'

const store = useAssistantStore()

const whatsappHost = computed(() =>
  window.location.port === '5173' ? 'localhost:3000' : 'localhost:3001'
)
const whatsappUrl = computed(() => `http://${whatsappHost.value}`)

const form = reactive({
  email: 'faiz.shiraji@cg-bd.com',
  username: 'faiz.shiraji@cg-bd.com',
  password: '',
  domain: '',
  connectionType: 'EWS',
  exchangeServer: 'mail.cg-bd.com',
  imapHost: 'mail.cg-bd.com',
  imapPort: 993,
  useSsl: true,
  enabled: true
})

const saving = ref(false)
const testing = ref(false)
const testResult = ref(null)
const saveError = ref(null)
const saveSuccess = ref(false)

const claudeForm = reactive({
  apiKey: '',
  apiUrl: 'https://api.anthropic.com/v1/messages',
  apiVersion: '2023-06-01',
  haikuModel: 'claude-haiku-4-5',
  sonnetModel: 'claude-sonnet-4-6',
  sonnetPriorityThreshold: 1,
  enabled: true
})
const claudeSaving = ref(false)
const claudeTesting = ref(false)
const claudeTestResult = ref(null)

const fcmForm = reactive({
  enabled: false,
  serviceAccountJson: '',
  webApiKey: '',
  projectId: '',
  messagingSenderId: '',
  appId: '',
  vapidPublicKey: ''
})
const fcmSaving = ref(false)
const fcmTesting = ref(false)
const fcmTestResult = ref(null)

const costForm = reactive({
  dailyLimitUsd: null,
  monthlyLimitUsd: null,
  alertEnabled: true,
  alertThresholdPct: 80,
  enforceMode: 'WARN',
  realtimeStarredOverride: true,
  smartExtractEnabled: true
})
const costSaving = ref(false)

const reliabilityForm = reactive({
  pauseAi: false,
  queueOnApiFailure: true,
  exchangeAlertEnabled: true,
  exchangeStaleMinutes: 5,
  whatsappRetryEnabled: true
})
const reliabilitySaving = ref(false)

const costLimitClass = computed(() => {
  if (store.costStats.dailyLimitExceeded || store.costStats.monthlyLimitExceeded) return 'err'
  if ((store.costStats.dailyPct ?? 0) >= (store.costSettings.alertThresholdPct ?? 80)) return 'warn'
  return 'ok'
})
const costLimitLabel = computed(() => {
  if (store.costStats.dailyLimitExceeded) return 'Daily limit exceeded'
  if (store.costStats.monthlyLimitExceeded) return 'Monthly limit exceeded'
  return 'Within limits'
})

function formatCost(v) {
  return parseFloat(v ?? 0).toFixed(4)
}

watch(() => form.email, (val) => {
  if (!form.username || form.username === form.email) {
    form.username = val
  }
})

function applyClaudeForm() {
  Object.assign(claudeForm, {
    apiKey: '',
    apiUrl: store.claude.apiUrl || 'https://api.anthropic.com/v1/messages',
    apiVersion: store.claude.apiVersion || '2023-06-01',
    haikuModel: store.claude.haikuModel || 'claude-haiku-4-5',
    sonnetModel: store.claude.sonnetModel || 'claude-sonnet-4-6',
    sonnetPriorityThreshold: store.claude.sonnetPriorityThreshold ?? 1,
    enabled: store.claude.enabled !== false
  })
}

function applyFcmForm() {
  Object.assign(fcmForm, {
    enabled: store.fcm.enabled === true,
    serviceAccountJson: '',
    webApiKey: store.fcm.webApiKey || '',
    projectId: store.fcm.projectId || '',
    messagingSenderId: store.fcm.messagingSenderId || '',
    appId: store.fcm.appId || '',
    vapidPublicKey: store.fcm.vapidPublicKey || ''
  })
}

function applyCostForm() {
  Object.assign(costForm, store.costSettings)
}

function applyReliabilityForm() {
  Object.assign(reliabilityForm, store.reliability)
}

onMounted(async () => {
  await Promise.all([
    store.loadExchangeSettings(),
    store.loadClaudeSettings(),
    store.loadFcmSettings(),
    store.loadCostSettings(),
    store.loadReliabilitySettings()
  ])
  applyCostForm()
  applyReliabilityForm()
  applyClaudeForm()
  applyFcmForm()
  Object.assign(form, {
    email: store.exchange.email || 'faiz.shiraji@cg-bd.com',
    username: store.exchange.username || store.exchange.email || 'faiz.shiraji@cg-bd.com',
    password: '',
    domain: store.exchange.domain || '',
    connectionType: store.exchange.connectionType || 'EWS',
    exchangeServer: store.exchange.exchangeServer || 'mail.cg-bd.com',
    imapHost: store.exchange.imapHost || 'mail.cg-bd.com',
    imapPort: store.exchange.imapPort || 993,
    useSsl: store.exchange.useSsl !== false,
    enabled: store.exchange.enabled !== false
  })
})

async function saveSettings() {
  saving.value = true
  testResult.value = null
  saveError.value = null
  try {
    await store.saveExchangeSettings({ ...form })
    form.password = ''
    store.exchange.lastError = null
    saveSuccess.value = true
    setTimeout(() => { saveSuccess.value = false }, 3000)
  } catch (e) {
    saveError.value = e.message
  } finally {
    saving.value = false
  }
}

async function testConnection() {
  testing.value = true
  testResult.value = null
  try {
    testResult.value = await store.testExchangeConnection({ ...form })
    if (testResult.value.success) {
      store.exchange.lastError = null
      await store.loadExchangeSettings()
    }
  } finally {
    testing.value = false
  }
}

async function saveClaude() {
  claudeSaving.value = true
  claudeTestResult.value = null
  try {
    await store.saveClaudeSettings({ ...claudeForm })
    claudeForm.apiKey = ''
    applyClaudeForm()
  } finally {
    claudeSaving.value = false
  }
}

async function testClaude() {
  claudeTesting.value = true
  claudeTestResult.value = null
  try {
    claudeTestResult.value = await store.testClaudeConnection({ ...claudeForm })
    claudeForm.apiKey = ''
  } finally {
    claudeTesting.value = false
  }
}

async function saveCost() {
  costSaving.value = true
  try {
    await store.saveCostSettings({ ...costForm })
    applyCostForm()
  } finally {
    costSaving.value = false
  }
}

async function saveReliability() {
  reliabilitySaving.value = true
  try {
    await store.saveReliabilitySettings({ ...reliabilityForm })
    applyReliabilityForm()
  } finally {
    reliabilitySaving.value = false
  }
}

async function saveFcm() {
  fcmSaving.value = true
  fcmTestResult.value = null
  try {
    await store.saveFcmSettings({ ...fcmForm })
    fcmForm.serviceAccountJson = ''
    applyFcmForm()
  } finally {
    fcmSaving.value = false
  }
}

async function testFcm() {
  fcmTesting.value = true
  fcmTestResult.value = null
  try {
    fcmTestResult.value = await store.testFcmConnection(
      fcmForm.serviceAccountJson ? { ...fcmForm } : null
    )
    fcmForm.serviceAccountJson = ''
    applyFcmForm()
  } finally {
    fcmTesting.value = false
  }
}

async function refresh() {
  await Promise.all([
    store.loadHealth(),
    store.loadExchangeSettings(),
    store.loadClaudeSettings(),
    store.loadFcmSettings()
  ])
  applyClaudeForm()
  applyFcmForm()
}
</script>

<style scoped>
.connections-view { max-width: 720px; }
.exchange-form textarea {
  padding: 0.6rem 0.75rem;
  border: 1px solid var(--border);
  border-radius: 8px;
  font-size: 0.85rem;
  font-family: ui-monospace, monospace;
  resize: vertical;
  min-height: 100px;
}
.exchange-card { margin-bottom: 1.5rem; }
.card-header .pill { margin-left: auto; }
.section-title {
  font-size: 0.75rem;
  font-weight: 700;
  text-transform: uppercase;
  letter-spacing: 0.04em;
  color: var(--muted);
  margin: 1.25rem 0 0.75rem;
  padding-bottom: 0.35rem;
  border-bottom: 1px solid var(--border);
}
.section-title:first-of-type { margin-top: 0; }
.exchange-form { display: flex; flex-direction: column; gap: 0.25rem; }
.form-row {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
  gap: 1rem;
  margin-bottom: 0.75rem;
}
.full-width { grid-column: 1 / -1; }
.exchange-form label {
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
}
.exchange-form label span { font-size: 0.8rem; font-weight: 600; color: #374151; }
.exchange-form label small { font-weight: 400; color: var(--muted); }
.exchange-form input[type="text"],
.exchange-form input[type="email"],
.exchange-form input[type="password"],
.exchange-form input[type="number"],
.exchange-form select {
  padding: 0.6rem 0.75rem;
  border: 1px solid var(--border);
  border-radius: 8px;
  font-size: 0.9rem;
  font-family: inherit;
  background: #fff;
}
.exchange-form input:focus, .exchange-form select:focus {
  outline: none;
  border-color: var(--accent);
  box-shadow: 0 0 0 3px rgba(79, 70, 229, 0.12);
}
.checkbox-label {
  flex-direction: row !important;
  align-items: center;
  gap: 0.5rem !important;
}
.enable-row { margin-top: 0.75rem; }
.form-actions { display: flex; gap: 0.75rem; flex-wrap: wrap; margin-top: 1rem; }
.error-msg, .test-result {
  margin: 0.75rem 0 0;
  padding: 0.65rem 0.85rem;
  border-radius: 8px;
  font-size: 0.85rem;
  display: flex;
  align-items: center;
  gap: 0.4rem;
}
.error-msg { background: #fef2f2; color: #991b1b; }
.test-result.ok { background: #dcfce7; color: #166534; }
.test-result.err { background: #fef2f2; color: #991b1b; }
.card-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(220px, 1fr)); gap: 1rem; }
.card { background: var(--surface); border: 1px solid var(--border); border-radius: 12px; padding: 1.25rem; }
.card-header { display: flex; align-items: center; gap: 0.5rem; margin-bottom: 0.75rem; }
.card-header i { font-size: 1.25rem; color: var(--accent); }
.card-header h2 { font-size: 1rem; margin: 0; }
.detail-list { display: grid; grid-template-columns: auto 1fr; gap: 0.35rem 1rem; margin: 0 0 1rem; font-size: 0.9rem; }
.detail-list dt { color: var(--muted); }
.detail-list dd { margin: 0; }
.pill { display: inline-block; padding: 0.15rem 0.5rem; border-radius: 999px; font-size: 0.75rem; font-weight: 600; }
.pill.ok { background: #dcfce7; color: #166534; }
.pill.warn { background: #fef3c7; color: #92400e; }
.pill.err { background: #fee2e2; color: #991b1b; }
.hint { font-size: 0.8rem; color: var(--muted); margin: 0 0 0.35rem; }
.hint.subtle { opacity: 0.85; margin-bottom: 0; }
.loading, .error-banner { padding: 1rem; border-radius: 8px; margin-bottom: 1rem; }
.error-banner { background: #fef2f2; color: #991b1b; }
code { background: var(--bg); padding: 0.1rem 0.35rem; border-radius: 4px; font-size: 0.85em; }
.card-desc { color: var(--muted); font-size: 0.85rem; margin: 0 0 1rem; }
.troubleshooting { margin-top: 1.5rem; max-width: 640px; }
.tips-list { margin: 0; padding-left: 1.25rem; font-size: 0.85rem; color: #374151; line-height: 1.6; }
.tips-list li { margin-bottom: 0.5rem; }
</style>
