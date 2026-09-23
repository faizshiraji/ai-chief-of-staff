import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { Client } from '@stomp/stompjs'
import api from '@/api/client'

export const useAssistantStore = defineStore('assistant', () => {
  const messages = ref([])
  const wsConnected = ref(false)
  const health = ref({ status: '', exchangeConnected: false, exchangeAccount: '' })
  const pipelineHealth = ref(null)
  const claude = ref({
    apiKeySet: false,
    configured: false,
    apiUrl: 'https://api.anthropic.com/v1/messages',
    apiVersion: '2023-06-01',
    haikuModel: 'claude-haiku-4-5',
    sonnetModel: 'claude-sonnet-4-6',
    sonnetPriorityThreshold: 1,
    enabled: true
  })
  const fcm = ref({
    enabled: false,
    serviceAccountSet: false,
    configured: false,
    available: false,
    registeredDevices: 0,
    webApiKey: '',
    projectId: '',
    messagingSenderId: '',
    appId: '',
    vapidPublicKey: ''
  })
  const exchange = ref({
    email: '',
    username: '',
    domain: '',
    connectionType: 'EWS',
    exchangeServer: '',
    imapHost: '',
    imapPort: 993,
    useSsl: true,
    enabled: false,
    passwordSet: false,
    connected: false,
    lastError: null,
    calendarLastSyncAt: null,
    calendarLastError: null
  })
  const jira = ref({
    siteUrl: '',
    accountEmail: '',
    projectKeys: '',
    myAccountEmail: '',
    staleDays: 3,
    enabled: false,
    apiTokenSet: false,
    connected: false,
    lastSyncAt: null,
    lastError: null
  })
  const apiStats = ref({ todayCalls: 0, todayCostUsd: 0, monthlyEstUsd: 0 })
  const costSettings = ref({
    dailyLimitUsd: null,
    monthlyLimitUsd: null,
    alertEnabled: true,
    alertThresholdPct: 80,
    enforceMode: 'WARN',
    realtimeStarredOverride: true,
    smartExtractEnabled: true
  })
  const costStats = ref({})
  const reliability = ref({
    pauseAi: false,
    queueOnApiFailure: true,
    exchangeAlertEnabled: true,
    exchangeStaleMinutes: 5,
    whatsappRetryEnabled: true
  })
  const messageStats = ref({ emailCount: 0, whatsappCount: 0, totalCount: 0 })
  const analytics = ref(null)
  const contacts = ref([])
  const tasks = ref([])
  const loading = ref(false)
  const refreshing = ref(false)
  const error = ref(null)
  const sourceFilter = ref('all') // all | exchange | whatsapp

  let stompClient = null

  async function bootstrap() {
    loading.value = true
    error.value = null
    try {
      await Promise.all([loadHealth(), loadExchangeSettings(), loadStoredMessages(), loadTasks()])
      connectWebSocket()
    } catch (e) {
      error.value = e.response?.data?.message || e.message || 'Failed to connect to backend'
    } finally {
      loading.value = false
    }
  }

  function mapEmailRecord(r) {
    return {
      id: `email-${r.id}`,
      recordId: r.id,
      urgency: r.urgency || 'MEDIUM',
      suggestedAction: r.suggestedAction,
      summary: r.summary,
      actionDetail: r.actionDetail,
      draftReply: r.draftReply,
      delegateName: r.delegateName,
      delegateMessage: r.delegateMessage,
      reminderMinutes: r.reminderMinutes,
      reminderLabel: r.reminderLabel,
      modelUsed: r.modelUsed,
      inputTokens: r.inputTokens,
      outputTokens: r.outputTokens,
      estimatedCostUsd: r.estimatedCostUsd,
      processingLatencyMs: r.processingLatencyMs,
      senderPriority: r.senderPriority,
      contactId: r.contactId,
      senderMatchReason: r.senderMatchReason,
      decisionRationale: r.decisionRationale,
      delegateContactId: r.delegateContactId,
      routedTo: r.routedTo,
      skipReason: r.skipReason,
      mlUrgency: r.mlUrgency,
      mlAction: r.mlAction,
      mlConfidence: r.mlConfidence,
      status: 'pending',
      createdAt: r.analyzedAt || r.ingestedAt,
      originalMessage: {
        source: 'exchange',
        senderEmail: r.senderEmail,
        senderName: r.senderName,
        subject: r.subject,
        content: r.bodyText,
        receivedAt: r.receivedAt
      }
    }
  }

  function mapWhatsAppRecord(r) {
    return {
      id: `wa-${r.id}`,
      recordId: r.id,
      urgency: r.urgency || 'MEDIUM',
      suggestedAction: r.suggestedAction,
      summary: r.summary,
      actionDetail: r.actionDetail,
      draftReply: r.draftReply,
      delegateName: r.delegateName,
      delegateMessage: r.delegateMessage,
      reminderMinutes: r.reminderMinutes,
      reminderLabel: r.reminderLabel,
      modelUsed: r.modelUsed,
      inputTokens: r.inputTokens,
      outputTokens: r.outputTokens,
      estimatedCostUsd: r.estimatedCostUsd,
      processingLatencyMs: r.processingLatencyMs,
      senderPriority: r.senderPriority,
      contactId: r.contactId,
      senderMatchReason: r.senderMatchReason,
      decisionRationale: r.decisionRationale,
      delegateContactId: r.delegateContactId,
      routedTo: r.routedTo,
      skipReason: r.skipReason,
      mlUrgency: r.mlUrgency,
      mlAction: r.mlAction,
      mlConfidence: r.mlConfidence,
      status: 'pending',
      createdAt: r.receivedAt || r.analyzedAt || r.ingestedAt,
      originalMessage: {
        source: 'whatsapp',
        senderPhone: r.senderPhone,
        senderName: r.senderName,
        content: r.bodyText,
        hasMedia: r.hasMedia,
        receivedAt: r.receivedAt
      }
    }
  }

  async function loadStoredMessages() {
    refreshing.value = true
    try {
      const [emailRes, waRes, statsRes, analyticsRes] = await Promise.all([
        api.get('/api/messages/email'),
        api.get('/api/messages/whatsapp'),
        api.get('/api/messages/stats'),
        api.get('/api/messages/analytics').catch(() => ({ data: null }))
      ])

      messageStats.value = statsRes.data

      const stored = [
        ...emailRes.data.map(mapEmailRecord),
        ...waRes.data.map(mapWhatsAppRecord)
      ].sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt))

      messages.value = stored
      analytics.value = analyticsRes.data

      if (analyticsRes.data?.costMetrics) {
        const cost = analyticsRes.data.costMetrics
        apiStats.value.todayCalls = analyticsRes.data.totalCount || stored.length
        apiStats.value.todayCostUsd = parseFloat(cost.totalCostUsd) || 0
        apiStats.value.monthlyEstUsd = +((parseFloat(cost.totalCostUsd) || 0) * 30).toFixed(2)
      }
    } finally {
      refreshing.value = false
    }
  }

  async function loadHealth() {
    const res = await api.get('/api/health')
    health.value = res.data
    if (res.data.costStats) {
      costStats.value = res.data.costStats
      apiStats.value.todayCalls = res.data.costStats.todayCalls ?? apiStats.value.todayCalls
      apiStats.value.todayCostUsd = parseFloat(res.data.costStats.todayCostUsd ?? 0)
      apiStats.value.monthlyEstUsd = parseFloat(res.data.costStats.monthlyEstUsd ?? 0)
    }
  }

  async function loadPipelineHealth() {
    const res = await api.get('/api/admin/pipeline-health')
    pipelineHealth.value = res.data
    return res.data
  }

  async function loadCostSettings() {
    const [settingsRes, statsRes] = await Promise.all([
      api.get('/api/settings/cost'),
      api.get('/api/cost/stats')
    ])
    costSettings.value = settingsRes.data
    costStats.value = statsRes.data
    apiStats.value.todayCalls = statsRes.data.todayCalls ?? 0
    apiStats.value.todayCostUsd = parseFloat(statsRes.data.todayCostUsd ?? 0)
    apiStats.value.monthlyEstUsd = parseFloat(statsRes.data.monthlyEstUsd ?? 0)
  }

  async function saveCostSettings(payload) {
    const res = await api.put('/api/settings/cost', payload)
    costSettings.value = res.data
    await loadCostSettings()
    return res.data
  }

  async function loadReliabilitySettings() {
    const res = await api.get('/api/settings/reliability')
    reliability.value = res.data
  }

  async function saveReliabilitySettings(payload) {
    const res = await api.put('/api/settings/reliability', payload)
    reliability.value = res.data
    return res.data
  }

  async function loadExchangeSettings() {
    const res = await api.get('/api/settings/exchange')
    exchange.value = { ...exchange.value, ...res.data }
  }

  async function saveExchangeSettings(settings) {
    const payload = { ...settings }
    if (!payload.password) delete payload.password
    try {
      const res = await api.put('/api/settings/exchange', payload)
      exchange.value = { ...exchange.value, ...res.data }
      await loadHealth()
      return { success: true }
    } catch (e) {
      const msg = e.response?.data?.message || e.response?.statusText || e.message || 'Failed to save settings'
      throw new Error(msg)
    }
  }

  async function testExchangeConnection(settings) {
    const payload = { ...settings }
    if (!payload.password) delete payload.password
    const res = await api.post('/api/settings/exchange/test', payload)
    return res.data
  }

  async function loadClaudeSettings() {
    const res = await api.get('/api/settings/claude')
    claude.value = { ...claude.value, ...res.data }
  }

  async function saveClaudeSettings(settings) {
    const payload = { ...settings }
    if (!payload.apiKey) delete payload.apiKey
    const res = await api.put('/api/settings/claude', payload)
    claude.value = { ...claude.value, ...res.data }
    await loadHealth()
  }

  async function testClaudeConnection(settings) {
    const payload = { ...settings }
    if (!payload.apiKey) delete payload.apiKey
    const res = await api.post('/api/settings/claude/test', payload)
    await loadClaudeSettings()
    await loadHealth()
    return res.data
  }

  async function loadFcmSettings() {
    const res = await api.get('/api/settings/fcm')
    fcm.value = { ...fcm.value, ...res.data }
  }

  async function saveFcmSettings(settings) {
    const payload = { ...settings }
    if (!payload.serviceAccountJson) delete payload.serviceAccountJson
    const res = await api.put('/api/settings/fcm', payload)
    fcm.value = { ...fcm.value, ...res.data }
    await loadHealth()
  }

  async function testFcmConnection(settings) {
    const payload = settings ? { ...settings } : {}
    if (!payload.serviceAccountJson) delete payload.serviceAccountJson
    const res = await api.post('/api/settings/fcm/test', payload)
    await loadFcmSettings()
    await loadHealth()
    return res.data
  }

  async function loadJiraSettings() {
    const res = await api.get('/api/settings/jira')
    jira.value = { ...jira.value, ...res.data }
  }

  async function saveJiraSettings(settings) {
    const payload = { ...settings }
    if (!payload.apiToken) delete payload.apiToken
    const res = await api.put('/api/settings/jira', payload)
    jira.value = { ...jira.value, ...res.data }
    await loadHealth()
  }

  async function testJiraConnection(settings) {
    const payload = { ...settings }
    if (!payload.apiToken) delete payload.apiToken
    const res = await api.post('/api/settings/jira/test', payload)
    await loadJiraSettings()
    await loadHealth()
    return res.data
  }

  async function syncJira() {
    const res = await api.post('/api/settings/jira/sync')
    await loadJiraSettings()
    await loadTasks()
    return res.data
  }

  function connectWebSocket() {
    if (stompClient?.active) return

    const wsUrl = import.meta.env.VITE_WS_URL || (() => {
      const proto = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
      return `${proto}//${window.location.host}/ws`
    })()
    stompClient = new Client({
      brokerURL: wsUrl,
      reconnectDelay: 5000,
      onConnect: () => {
        wsConnected.value = true
        stompClient.subscribe('/topic/new-analysis', (frame) => {
          addAnalysis(JSON.parse(frame.body))
        })
      },
      onDisconnect: () => { wsConnected.value = false },
      onStompError: () => { wsConnected.value = false }
    })
    stompClient.activate()
  }

  function disconnectWebSocket() {
    if (stompClient) {
      stompClient.deactivate()
      stompClient = null
    }
    wsConnected.value = false
  }

  function addAnalysis(analysis) {
    const id = analysis.recordId
      ? `${analysis.originalMessage?.source === 'whatsapp' ? 'wa' : 'email'}-${analysis.recordId}`
      : Date.now()

    const existing = messages.value.find(m => m.id === id)
    if (existing) {
      Object.assign(existing, analysis, { id, status: existing.status || 'pending' })
      return
    }

    messages.value.unshift({
      id,
      ...analysis,
      status: 'pending',
      createdAt: new Date()
    })

    const cost = analysis.estimatedCostUsd ?? (analysis.modelUsed?.includes('haiku') ? 0.001 : 0.010)
    apiStats.value.todayCalls++
    apiStats.value.todayCostUsd = +(apiStats.value.todayCostUsd + parseFloat(cost)).toFixed(4)
    apiStats.value.monthlyEstUsd = +(apiStats.value.todayCostUsd * 30).toFixed(2)
  }

  function dismissMessage(messageId) {
    const msg = messages.value.find(m => m.id === messageId)
    if (msg) msg.status = 'dismissed'
  }

  async function loadContacts() {
    const res = await api.get('/api/contacts')
    contacts.value = res.data
  }

  async function createContact(payload) {
    const res = await api.post('/api/contacts', payload)
    contacts.value.push(res.data)
    return res.data
  }

  async function updateContact(id, payload) {
    const res = await api.put(`/api/contacts/${id}`, payload)
    const idx = contacts.value.findIndex(c => c.id === id)
    if (idx >= 0) contacts.value[idx] = res.data
    return res.data
  }

  async function deleteContact(id) {
    const res = await api.delete(`/api/contacts/${id}`)
    contacts.value = contacts.value.filter(c => c.id !== id)
    return res.data
  }

  async function loadTasks() {
    const res = await api.get('/api/tasks', { params: { page: 0, size: 500 } })
    tasks.value = res.data.items || res.data
    syncTaskStatusToMessages()
  }

  function syncTaskStatusToMessages() {
    for (const task of tasks.value) {
      const prefix = task.messageSource === 'WHATSAPP' ? 'wa' : 'email'
      const msgId = `${prefix}-${task.messageRecordId}`
      const msg = messages.value.find(m => m.id === msgId)
      if (msg && task.status !== 'PENDING') {
        msg.status = task.status.toLowerCase()
        msg.taskId = task.id
      } else if (msg) {
        msg.taskId = task.id
      }
    }
  }

  async function approveTask(messageId) {
    const msg = messages.value.find(m => m.id === messageId)
    if (!msg) return

    let taskId = msg.taskId
    if (!taskId) {
      const source = msg.originalMessage?.source === 'whatsapp' ? 'WHATSAPP' : 'EMAIL'
      const res = await api.post('/api/tasks', {
        messageRecordId: msg.recordId,
        messageSource: source,
        summary: msg.summary,
        actionDetail: msg.actionDetail,
        urgency: msg.urgency,
        delegateContactId: msg.delegateContactId,
        delegateMessage: msg.delegateMessage,
        reminderLabel: msg.reminderLabel,
        reminderMinutes: msg.reminderMinutes
      })
      taskId = res.data.id
      msg.taskId = taskId
    }

    const approved = await api.post(`/api/tasks/${taskId}/approve`, {})
    msg.status = approved.data.status.toLowerCase()
    await loadTasks()
  }

  async function approveTaskById(taskId, feedback = null) {
    const body = feedback ? { ...feedback } : {}
    await api.post(`/api/tasks/${taskId}/approve`, body)
    await loadTasks()
  }

  async function dismissTask(taskId, feedback = null) {
    const body = feedback ? { ...feedback } : {}
    await api.post(`/api/tasks/${taskId}/dismiss`, body)
    await loadTasks()
  }

  async function completeTask(taskId, outcome = null) {
    const body = outcome && String(outcome).trim() ? { outcome: String(outcome).trim() } : {}
    await api.post(`/api/tasks/${taskId}/complete`, body)
    await loadTasks()
  }

  const filteredMessages = computed(() => {
    if (sourceFilter.value === 'all') return messages.value
    return messages.value.filter(m => m.originalMessage?.source === sourceFilter.value)
  })

  const sortedMessages = computed(() =>
    [...filteredMessages.value].sort((a, b) => {
      const aTime = a.originalMessage?.receivedAt || a.createdAt
      const bTime = b.originalMessage?.receivedAt || b.createdAt
      return new Date(bTime) - new Date(aTime)
    })
  )

  const pendingCount = computed(() =>
    messages.value.filter(m => m.status === 'pending').length
  )

  async function loadTeamFollowUpRoster(groupType) {
    const res = await api.get('/api/team-follow-ups/roster', {
      params: groupType ? { groupType } : {}
    })
    return res.data
  }

  async function addTeamRosterMember(contactId, groupType) {
    const res = await api.post('/api/team-follow-ups/roster', { contactId, groupType })
    return res.data
  }

  async function removeTeamRosterMember(id) {
    await api.delete(`/api/team-follow-ups/roster/${id}`)
  }

  async function loadTeamFollowUpItems(status = 'OPEN', groupType) {
    const res = await api.get('/api/team-follow-ups/items', {
      params: { status, ...(groupType ? { groupType } : {}) }
    })
    return res.data
  }

  async function createTeamFollowUpItem(payload) {
    const res = await api.post('/api/team-follow-ups/items', payload)
    return res.data
  }

  async function markTeamFollowUpDone(id) {
    const res = await api.post(`/api/team-follow-ups/items/${id}/done`)
    return res.data
  }

  async function deleteTeamFollowUpItem(id) {
    await api.delete(`/api/team-follow-ups/items/${id}`)
  }

  async function updateCalendarNotes(id, { agenda, minutes }) {
    const res = await api.patch(`/api/calendar/${id}/notes`, { agenda, minutes })
    return res.data
  }

  return {
    messages, wsConnected, health, pipelineHealth, exchange, jira, claude, fcm, costSettings, costStats, reliability,
    apiStats, messageStats, analytics,
    contacts, tasks,
    loading, refreshing, error, sourceFilter,
    sortedMessages, filteredMessages, pendingCount,
    bootstrap, loadHealth, loadPipelineHealth, loadExchangeSettings, loadClaudeSettings, saveClaudeSettings, testClaudeConnection,
    loadFcmSettings, saveFcmSettings, testFcmConnection,
    loadJiraSettings, saveJiraSettings, testJiraConnection, syncJira,
    loadCostSettings, saveCostSettings, loadReliabilitySettings, saveReliabilitySettings,
    loadStoredMessages, saveExchangeSettings, testExchangeConnection,
    loadContacts, createContact, updateContact, deleteContact,
    loadTasks, approveTaskById, dismissTask, completeTask,
    loadTeamFollowUpRoster, addTeamRosterMember, removeTeamRosterMember,
    loadTeamFollowUpItems, createTeamFollowUpItem, markTeamFollowUpDone, deleteTeamFollowUpItem,
    updateCalendarNotes,
    connectWebSocket, disconnectWebSocket,
    approveTask, dismissMessage
  }
})
