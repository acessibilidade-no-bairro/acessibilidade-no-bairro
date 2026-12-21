import type { AssessmentDraft } from './assessmentForm'
import type { Point } from './components/PointPicker'

export type PlaceDraft = { name: string; category: string; address: string; point: Point | null; assessment: AssessmentDraft; placeId: number | null }

const KEY = 'place-draft'

// Kept only in this browser tab (sessionStorage), never sent to the server.
export function saveDraft(draft: PlaceDraft) {
  try {
    sessionStorage.setItem(KEY, JSON.stringify(draft))
  } catch {
    // Storage blocked by the browser: signing in still works, the form just comes back empty
  }
}

export function readDraft(): PlaceDraft | null {
  try {
    return JSON.parse(sessionStorage.getItem(KEY) ?? 'null')
  } catch {
    return null
  }
}

export function clearDraft() {
  try {
    sessionStorage.removeItem(KEY)
  } catch {
    // Storage blocked by the browser: there is nothing saved
  }
}
