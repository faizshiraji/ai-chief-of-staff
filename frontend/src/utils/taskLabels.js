export const SUGGESTED_ACTION_BN = {
  TASK: 'কাজ করুন',
  DELEGATE_AND_REPLY: 'কাউকে জিজ্ঞাসা করুন + উত্তর দিন',
  REPLY: 'উত্তর দিন',
  MEETING: 'মিটিং শিডিউল করুন',
  IGNORE: 'উপেক্ষা করুন'
}

export const ACTION_OPTIONS = [
  { id: 'DO_NOW', icon: 'ti-bolt', labelBn: 'এখনই করুন', hintBn: 'ক্যালেন্ডারে আমার কাজ + রিমাইন্ডার' },
  { id: 'MEETING', icon: 'ti-calendar-event', labelBn: 'মিটিং', hintBn: 'ক্যালেন্ডারে মিটিং শিডিউল' },
  { id: 'CALL', icon: 'ti-phone', labelBn: 'ফোন কল', hintBn: 'ক্যালেন্ডারে কল শিডিউল' },
  { id: 'ASK', icon: 'ti-message-circle', labelBn: 'কাউকে জিজ্ঞাসা', hintBn: 'ক্যালেন্ডার + বার্তা ড্রাফট' },
  { id: 'EMAIL', icon: 'ti-mail', labelBn: 'ইমেইল', hintBn: 'ক্যালেন্ডার + ইমেইল ড্রাফট' }
]

export const SOURCE_CHANNEL_BN = {
  EMAIL: 'ইমেইল',
  WHATSAPP: 'হোয়াটসঅ্যাপ',
  JIRA: 'Jira'
}

export function suggestedActionBn(action) {
  if (!action) return 'পর্যালোচনা করুন'
  const key = action.toUpperCase()
  return SUGGESTED_ACTION_BN[key] || action.replace(/_/g, ' ')
}

export function recommendedActions(suggestedAction) {
  const action = (suggestedAction || '').toUpperCase()
  if (action.includes('MEETING')) return ['MEETING', 'DO_NOW', 'CALL']
  if (action.includes('DELEGATE')) return ['ASK', 'EMAIL', 'DO_NOW']
  if (action === 'REPLY') return ['EMAIL', 'DO_NOW']
  if (action === 'TASK') return ['DO_NOW', 'ASK', 'EMAIL']
  if (action === 'IGNORE') return ['DO_NOW']
  return ['DO_NOW', 'MEETING', 'CALL', 'ASK', 'EMAIL']
}
