/**
 * Browser push notifications via FCM.
 * Requires VITE_FIREBASE_* env vars and firebase-service-account on backend.
 * Gracefully no-ops when Firebase is not configured.
 */

let messaging = null

async function resolveFirebaseConfig() {
  try {
    const api = (await import('@/api/client')).default
    const res = await api.get('/api/settings/fcm/web-config')
    if (res.data?.enabled && res.data.apiKey && res.data.projectId && res.data.vapidKey) {
      return {
        apiKey: res.data.apiKey,
        projectId: res.data.projectId,
        messagingSenderId: res.data.messagingSenderId,
        appId: res.data.appId,
        vapidKey: res.data.vapidKey
      }
    }
  } catch {
    // fall through to build-time env
  }
  const apiKey = import.meta.env.VITE_FIREBASE_API_KEY
  const projectId = import.meta.env.VITE_FIREBASE_PROJECT_ID
  const vapidKey = import.meta.env.VITE_FIREBASE_VAPID_KEY
  if (!apiKey || !projectId || !vapidKey) return null
  return {
    apiKey,
    projectId,
    messagingSenderId: import.meta.env.VITE_FIREBASE_MESSAGING_SENDER_ID,
    appId: import.meta.env.VITE_FIREBASE_APP_ID,
    vapidKey
  }
}

export async function initPushNotifications() {
  const config = await resolveFirebaseConfig()
  if (!config) {
    console.info('[Push] FCM not configured — set up in Connections page')
    return
  }

  if (!('Notification' in window)) return

  try {
    const { initializeApp } = await import('firebase/app')
    const { getMessaging, getToken, onMessage } = await import('firebase/messaging')
    const api = (await import('@/api/client')).default

    const app = initializeApp({
      apiKey: config.apiKey,
      projectId: config.projectId,
      messagingSenderId: config.messagingSenderId,
      appId: config.appId
    })

    messaging = getMessaging(app)

    const permission = await Notification.requestPermission()
    if (permission !== 'granted') return

    const token = await getToken(messaging, { vapidKey: config.vapidKey })
    if (token) {
      await api.post('/api/notifications/register-token', {
        token,
        userAgent: navigator.userAgent
      })
      console.info('[Push] FCM token registered')
    }

    onMessage(messaging, (payload) => {
      const title = payload.notification?.title || 'Chief of Staff'
      const body = payload.notification?.body || ''
      if (Notification.permission === 'granted') {
        new Notification(title, { body })
      }
    })
  } catch (e) {
    console.warn('[Push] FCM init failed:', e.message)
  }
}
