export const PRIORITY_OPTIONS = [
  { value: 1, label: 'P1 — Boss / Senior' },
  { value: 2, label: 'P2 — Manager' },
  { value: 3, label: 'P3 — Team / Peer' },
  { value: 4, label: 'P4 — Junior' },
  { value: 5, label: 'P5 — Vendor' },
  { value: 6, label: 'P6 — Partner' }
]

export const RELATIONSHIP_OPTIONS = [
  { value: 'colleague', label: 'Colleague' },
  { value: 'boss', label: 'Boss' },
  { value: 'team', label: 'Team' },
  { value: 'client', label: 'Client' },
  { value: 'vendor', label: 'Vendor' },
  { value: 'partner', label: 'Partner' }
]

export function priorityLabel(priority) {
  const opt = PRIORITY_OPTIONS.find(o => o.value === Number(priority))
  return opt ? opt.label : `P${priority}`
}

export function relationshipLabel(value) {
  if (!value) return ''
  const opt = RELATIONSHIP_OPTIONS.find(o => o.value === value.toLowerCase())
  return opt ? opt.label : value
}

export function contactHaystack(contact) {
  if (!contact) return ''
  const phones = []
  if (contact.phone) phones.push(contact.phone)
  if (contact.phones) phones.push(...contact.phones.split(',').map(p => p.trim()).filter(Boolean))
  if (Array.isArray(contact.phoneNumbers)) phones.push(...contact.phoneNumbers.filter(Boolean))
  return [
    contact.name,
    contact.email,
    contact.role,
    contact.tags,
    contact.relationship,
    relationshipLabel(contact.relationship),
    priorityLabel(contact.priority),
    ...phones
  ]
    .filter(Boolean)
    .join(' ')
    .toLowerCase()
}

export function contactOptionLabel(contact) {
  if (!contact) return '—'
  const parts = [contact.name]
  if (contact.role) parts.push(contact.role)
  parts.push(`P${contact.priority}`)
  if (contact.relationship) parts.push(relationshipLabel(contact.relationship))
  return parts.join(' · ')
}

export function displayPhone(contact) {
  if (!contact) return ''
  if (Array.isArray(contact.phoneNumbers) && contact.phoneNumbers.length) return contact.phoneNumbers[0]
  return contact.phone || ''
}
