import { initializeApp } from 'firebase/app'
import { getMessaging, onBackgroundMessage } from 'firebase/messaging/sw'

const firebaseConfig = {
  apiKey: self.__FIREBASE_API_KEY__,
  projectId: self.__FIREBASE_PROJECT_ID__,
  messagingSenderId: self.__FIREBASE_MESSAGING_SENDER_ID__,
  appId: self.__FIREBASE_APP_ID__
}

if (firebaseConfig.apiKey && firebaseConfig.apiKey !== 'undefined') {
  const app = initializeApp(firebaseConfig)
  const messaging = getMessaging(app)
  onBackgroundMessage(messaging, (payload) => {
    const title = payload.notification?.title || 'Chief of Staff'
    const body = payload.notification?.body || ''
    self.registration.showNotification(title, { body })
  })
}
