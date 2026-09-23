const APP_TIMEZONE = import.meta.env.VITE_APP_TIMEZONE || 'Asia/Dhaka'

export function getAppTimeZone() {
  return APP_TIMEZONE
}

export function formatDateTime(iso, options = {}) {
  if (!iso) return '—'
  try {
    return new Date(iso).toLocaleString('en-BD', {
      timeZone: APP_TIMEZONE,
      hour: '2-digit',
      minute: '2-digit',
      day: 'numeric',
      month: 'short',
      year: 'numeric',
      ...options
    })
  } catch {
    return iso
  }
}

export function formatDate(iso, options = {}) {
  if (!iso) return '—'
  try {
    return new Date(iso).toLocaleDateString('en-BD', {
      timeZone: APP_TIMEZONE,
      ...options
    })
  } catch {
    return iso
  }
}

export function formatTime(iso, options = {}) {
  if (!iso) return '—'
  try {
    return new Date(iso).toLocaleTimeString('en-BD', {
      timeZone: APP_TIMEZONE,
      hour: '2-digit',
      minute: '2-digit',
      ...options
    })
  } catch {
    return iso
  }
}
