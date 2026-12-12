export const SERVICES = [
  {
    id: 'general-consult',
    name: 'General Consultation',
    specialist: 'Dr. Maya Lin',
    role: 'Primary Care Physician',
    duration: 30,
    price: 65,
    description: 'Comprehensive health assessment, symptom review, and personalized care plan.',
    slots: [
      '09:00 AM',
      '09:30 AM',
      '10:00 AM',
      '11:00 AM',
      '11:30 AM',
      '02:00 PM',
      '02:30 PM',
      '03:30 PM',
      '04:30 PM',
    ],
  },
  {
    id: 'dental-checkup',
    name: 'Dental Checkup & Cleaning',
    specialist: 'Dr. Ethan Brooks',
    role: 'General Dentist',
    duration: 45,
    price: 90,
    description: 'Routine oral exam, gentle scaling and polishing, plus preventive guidance.',
    slots: [
      '09:00 AM',
      '10:00 AM',
      '11:00 AM',
      '01:30 PM',
      '02:30 PM',
      '03:30 PM',
      '04:30 PM',
    ],
  },
  {
    id: 'physiotherapy',
    name: 'Physiotherapy Session',
    specialist: 'Nadia Patel',
    role: 'Senior Physiotherapist',
    duration: 60,
    price: 110,
    description: 'Targeted mobility evaluation, manual therapy, and guided recovery exercises.',
    slots: [
      '08:30 AM',
      '10:00 AM',
      '11:30 AM',
      '02:00 PM',
      '03:30 PM',
      '05:00 PM',
    ],
  },
  {
    id: 'dermatology',
    name: 'Dermatology Screening',
    specialist: 'Dr. Lucas Bennett',
    role: 'Consultant Dermatologist',
    duration: 30,
    price: 95,
    description: 'Focused skin check, rash or acne evaluation, and evidence-based treatment options.',
    slots: [
      '09:30 AM',
      '10:30 AM',
      '11:30 AM',
      '01:30 PM',
      '02:30 PM',
      '04:00 PM',
      '05:00 PM',
    ],
  },
]

export function getServiceById(serviceId) {
  return SERVICES.find((service) => service.id === serviceId) ?? SERVICES[0]
}

export function groupSlotsByPeriod(slots) {
  const morning = []
  const afternoon = []

  for (const slot of slots) {
    if (slot.endsWith('AM')) {
      morning.push(slot)
    } else {
      afternoon.push(slot)
    }
  }

  return [
    { label: 'Morning', slots: morning },
    { label: 'Afternoon', slots: afternoon },
  ].filter((group) => group.slots.length > 0)
}
