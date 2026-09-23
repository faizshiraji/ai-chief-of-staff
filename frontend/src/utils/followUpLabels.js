export const FOLLOW_UP_ACTION_OPTIONS = [
  { value: 'EMAIL', label: 'Email reply' },
  { value: 'DISCUSSION', label: 'Discussion / sit-down' },
  { value: 'CALL', label: 'Call' },
  { value: 'ASK', label: 'Ask someone' },
  { value: 'DO_NOW', label: 'Do now' },
  { value: 'WILL_PROVIDE', label: 'Will provide' },
  { value: 'GET_UPDATE', label: 'Get update' }
]

export function followUpActionLabel(value) {
  const found = FOLLOW_UP_ACTION_OPTIONS.find(o => o.value === value)
  return found ? found.label : (value || 'Discussion')
}

export const TEAM_GROUP_OPTIONS = [
  { value: 'MY_TEAM', label: 'My team' },
  { value: 'CROSS_TEAM', label: 'Cross-team' }
]

export function teamGroupLabel(value) {
  const found = TEAM_GROUP_OPTIONS.find(o => o.value === value)
  return found ? found.label : (value || '')
}
