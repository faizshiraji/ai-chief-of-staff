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

        <p v-if="store.exchange.calendarLastSyncAt" class="calendar-sync-meta">
          <i class="ti ti-calendar"></i>
          Calendar last synced: {{ formatTime(store.exchange.calendarLastSyncAt) }}
        </p>
        <p v-if="store.exchange.calendarLastError" class="error-msg">
          <i class="ti ti-alert-circle"></i> Calendar sync: {{ store.exchange.calendarLastError }}
        </p>
        <p v-if="calendarSyncResult" class="test-result" :class="calendarSyncResult.success ? 'ok' : 'err'">
          {{ calendarSyncResult.message }}
        </p>

        <div class="form-actions">
          <button type="button" class="btn-outline" :disabled="saving || testing" @click="testConnection">
            <i class="ti ti-plug-connected"></i> Test connection
          </button>
          <button type="button" class="btn-outline" :disabled="calendarSyncing" @click="syncExchangeCalendar">
            <i class="ti ti-calendar"></i> {{ calendarSyncing ? 'Syncing calendar…' : 'Sync calendar' }}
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
        <p v-if="!claudeForm.enabled || store.reliability.pauseAi" class="field-hint warn-hint">
          Analysis is off
          <template v-if="store.reliability.pauseAi"> (Pause AI is on — no Claude API calls)</template>
          <template v-else> (Enable Claude is unchecked)</template>.
          Messages use fallback until you turn AI back on.
        </p>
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
        <i class="ti ti-brand-jira"></i>
        <h2>Jira Cloud</h2>
        <span class="pill" :class="store.jira.connected ? 'ok' : 'warn'">
          {{ store.jira.connected ? 'Configured' : 'Not configured' }}
        </span>
      </div>
      <p class="card-desc">
        Sync open Jira issues into Tasks and include team follow-ups in your daily briefing and Action Center.
      </p>
      <form class="exchange-form" @submit.prevent="saveJira">
        <div class="form-row">
          <label class="full-width">
            <span>Site URL</span>
            <input v-model="jiraForm.siteUrl" type="url" placeholder="https://yourteam.atlassian.net" required />
          </label>
        </div>
        <div class="form-row">
          <label>
            <span>Account email</span>
            <input v-model="jiraForm.accountEmail" type="email" placeholder="you@company.com" required />
          </label>
          <label>
            <span>API token</span>
            <input
              v-model="jiraForm.apiToken"
              type="password"
              :placeholder="store.jira.apiTokenSet ? '•••••••• (leave blank to keep)' : 'Atlassian API token'"
              :required="!store.jira.apiTokenSet"
            />
          </label>
        </div>
        <div class="form-row">
          <label class="full-width">
            <span>Project keys <small>(comma-separated, e.g. MC, ERP, KTBL)</small></span>
            <input v-model="jiraForm.projectKeys" type="text" placeholder="MC, ERP" />
          </label>
        </div>
        <div class="form-row">
          <label>
            <span>My Jira email</span>
            <input v-model="jiraForm.myAccountEmail" type="email" placeholder="Same as account email if blank" />
          </label>
          <label>
            <span>Stale days</span>
            <input v-model.number="jiraForm.staleDays" type="number" min="1" max="30" />
          </label>
        </div>
        <label class="checkbox-label enable-row">
          <input v-model="jiraForm.enabled" type="checkbox" />
          <span>Enable daily Jira sync (7:30 AM Dhaka)</span>
        </label>
        <p v-if="store.jira.lastSyncAt" class="calendar-sync-meta">
          <i class="ti ti-refresh"></i>
          Last synced: {{ formatTime(store.jira.lastSyncAt) }}
        </p>
        <p v-if="store.jira.lastError" class="error-msg">
          <i class="ti ti-alert-circle"></i> Last sync error: {{ store.jira.lastError }}
        </p>
        <p v-if="jiraSyncResult" class="test-result" :class="jiraSyncResult.success ? 'ok' : 'err'">
          {{ jiraSyncResult.message }}
        </p>
        <p v-if="jiraTestResult" class="test-result" :class="jiraTestResult.success ? 'ok' : 'err'">
          {{ jiraTestResult.message }}
        </p>
        <div class="form-actions">
          <button type="button" class="btn-outline" :disabled="jiraSaving || jiraTesting || jiraSyncing" @click="testJira">
            <i class="ti ti-plug-connected"></i> Test connection
          </button>
          <button type="button" class="btn-outline" :disabled="jiraSaving || jiraTesting || jiraSyncing" @click="syncJiraNow">
            <i class="ti ti-refresh"></i> {{ jiraSyncing ? 'Syncing…' : 'Sync now' }}
          </button>
          <button type="submit" class="btn-primary" :disabled="jiraSaving || jiraTesting || jiraSyncing">
            <i class="ti ti-device-floppy"></i> {{ jiraSaving ? 'Saving…' : 'Save' }}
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
          <span>Pause AI / stop Claude API calls</span>
        </label>
        <p class="field-hint">
          Use when Anthropic credits are empty to stop API errors. Turn off after topping up billing.
        </p>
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
          <dt>Jira</dt>
          <dd><span class="pill" :class="store.health.jiraConnected ? 'ok' : 'warn'">{{ store.health.jiraConnected ? 'Connected' : 'Not configured' }}</span></dd>
          <dt>Dedup backend</dt>
          <dd><span class="pill" :class="store.health.dedupBackend === 'redis' ? 'ok' : 'warn'">{{ store.health.dedupBackend || 'in-memory' }}</span></dd>
        </dl>
        <button class="btn-outline" @click="refresh"><i class="ti ti-refresh"></i> Refresh</button>
      </div>
      <div class="card">
        <div class="card-header">
          <i class="ti ti-activity-heartbeat"></i>
          <h2>Pipeline health</h2>
          <span
            v-if="store.pipelineHealth"
            class="pill"
            :class="store.pipelineHealth.overallOk ? 'ok' : 'warn'"
          >
            {{ store.pipelineHealth.overallOk ? 'OK' : 'Alert' }}
          </span>
        </div>
        <p class="hint subtle" v-if="store.pipelineHealth">
          Checked {{ formatDateTime(store.pipelineHealth.checkedAt) }}
          · monitor {{ store.pipelineHealth.enabled ? 'ON' : 'OFF' }}
        </p>
        <dl class="detail-list" v-if="store.pipelineHealth?.checks?.length">
          <template v-for="check in store.pipelineHealth.checks" :key="check.key">
            <dt>{{ check.label }}</dt>
            <dd>
              <span class="pill" :class="check.ok ? 'ok' : 'warn'">{{ check.ok ? 'OK' : 'Alert' }}</span>
              <span class="check-values">{{ formatCheckValues(check) }}</span>
            </dd>
          </template>
        </dl>
        <p class="hint" v-else>Loading pipeline checks…</p>
        <button class="btn-outline" @click="refreshPipeline"><i class="ti ti-refresh"></i> Refresh</button>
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
          Open <a :href="whatsappUrl" target="_blank" rel="noopener">{{ whatsappUrl }}</a>
          and scan the QR code (WhatsApp → Linked devices → Link a device).
        </p>
        <p class="hint subtle">
          <strong>Server SSH:</strong> <code>http://127.0.0.1:3001</code> on the host, or
          <code>docker compose -f docker-compose.prod.yml up -d whatsapp-bridge</code>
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
import api from '@/api/client'
import { useAssistantStore } from '@/stores/assistantStore'
import { formatDateTime } from '@/utils/datetime'

const store = useAssistantStore()

const whatsappUrl = computed(() => {
  const { hostname, port, protocol } = window.location
  if (hostname === 'localhost' || hostname === '127.0.0.1') {
    return port === '5173' ? 'http://localhost:3000' : 'http://localhost:3001'
  }
  return `${protocol}//${hostname}/whatsapp`
})
const whatsappHost = computed(() => whatsappUrl.value.replace(/^https?:\/\//, ''))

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
const calendarSyncing = ref(false)
const calendarSyncResult = ref(null)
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

const jiraForm = reactive({
  siteUrl: '',
  accountEmail: '',
  apiToken: '',
  projectKeys: '',
  myAccountEmail: '',
  staleDays: 3,
  enabled: false
})
const jiraSaving = ref(false)
const jiraTesting = ref(false)
const jiraSyncing = ref(false)
const jiraTestResult = ref(null)
const jiraSyncResult = ref(null)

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

function formatTime(iso) {
  return formatDateTime(iso)
}

async function syncExchangeCalendar() {
  calendarSyncing.value = true
  calendarSyncResult.value = null
  try {
    const res = await api.post('/api/settings/exchange/sync-calendar')
    calendarSyncResult.value = {
      success: res.data.success,
      message: res.data.message || `Synced ${res.data.synced} event(s)`
    }
    await store.loadExchangeSettings()
  } catch (err) {
    calendarSyncResult.value = {
      success: false,
      message: err.response?.data?.message || err.message || 'Calendar sync failed'
    }
  } finally {
    calendarSyncing.value = false
  }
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

function applyJiraForm() {
  Object.assign(jiraForm, {
    siteUrl: store.jira.siteUrl || '',
    accountEmail: store.jira.accountEmail || '',
    apiToken: '',
    projectKeys: store.jira.projectKeys || '',
    myAccountEmail: store.jira.myAccountEmail || '',
    staleDays: store.jira.staleDays || 3,
    enabled: store.jira.enabled === true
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
    store.loadJiraSettings(),
    store.loadCostSettings(),
    store.loadReliabilitySettings(),
    store.loadPipelineHealth()
  ])
  applyCostForm()
  applyReliabilityForm()
  applyClaudeForm()
  applyFcmForm()
  applyJiraForm()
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

async function saveJira() {
  jiraSaving.value = true
  jiraTestResult.value = null
  jiraSyncResult.value = null
  try {
    await store.saveJiraSettings({ ...jiraForm })
    jiraForm.apiToken = ''
    applyJiraForm()
  } finally {
    jiraSaving.value = false
  }
}

async function testJira() {
  jiraTesting.value = true
  jiraTestResult.value = null
  try {
    jiraTestResult.value = await store.testJiraConnection({ ...jiraForm })
    jiraForm.apiToken = ''
    applyJiraForm()
  } finally {
    jiraTesting.value = false
  }
}

async function syncJiraNow() {
  jiraSyncing.value = true
  jiraSyncResult.value = null
  try {
    const result = await store.syncJira()
    jiraSyncResult.value = {
      success: true,
      message: `Synced ${result.synced} issue(s) — ${result.created} new, ${result.updated} updated, ${result.tasksLinked} tasks linked`
    }
  } catch (err) {
    jiraSyncResult.value = {
      success: false,
      message: err.response?.data?.message || err.message || 'Jira sync failed'
    }
  } finally {
    jiraSyncing.value = false
  }
}

async function refresh() {
  await Promise.all([
    store.loadHealth(),
    store.loadPipelineHealth(),
    store.loadExchangeSettings(),
    store.loadClaudeSettings(),
    store.loadFcmSettings(),
    store.loadJiraSettings()
  ])
  applyClaudeForm()
  applyFcmForm()
  applyJiraForm()
}

async function refreshPipeline() {
  await store.loadPipelineHealth()
}

function formatCheckValues(check) {
  const v = check?.values || {}
  if (check.key === 'wa_ingest_no_analyze') {
    return `ingested ${v.waIngested24h ?? 0} · analyzed ${v.waAnalyzedOk24h ?? 0}`
  }
  if (check.key === 'wa_ingest_stale' || check.key === 'email_ingest_stale') {
    const age = v.ageHours == null ? 'never' : `${v.ageHours}h ago`
    return age
  }
  if (check.key === 'circuit_breaker_open') {
    return String(v.state || 'UNKNOWN')
  }
  if (check.key === 'daily_spend_over_cap') {
    if (!v.capActive) return `spend $${Number(v.todaySpendUsd || 0).toFixed(2)} · no cap`
    return `spend $${Number(v.todaySpendUsd || 0).toFixed(2)} / $${Number(v.dailyBudgetUsd).toFixed(2)}`
  }
  return Object.entries(v).map(([k, val]) => `${k}=${val}`).join(' · ')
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
.calendar-sync-meta { margin: 0.5rem 0 0; font-size: 0.85rem; color: var(--muted); display: flex; align-items: center; gap: 0.35rem; }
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
.detail-list dd { margin: 0; display: flex; flex-wrap: wrap; align-items: center; gap: 0.4rem; }
.check-values { color: var(--muted); font-size: 0.8rem; }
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
.field-hint { color: var(--muted); font-size: 0.8rem; margin: -0.35rem 0 0.85rem; }
.field-hint.warn-hint { color: #b45309; background: #fffbeb; border-radius: 6px; padding: 0.45rem 0.65rem; }
.troubleshooting { margin-top: 1.5rem; max-width: 640px; }
.tips-list { margin: 0; padding-left: 1.25rem; font-size: 0.85rem; color: #374151; line-height: 1.6; }
.tips-list li { margin-bottom: 0.5rem; }
</style>
