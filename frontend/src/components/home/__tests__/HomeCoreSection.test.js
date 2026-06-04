import { describe, expect, it } from 'vitest'
import homeCoreSectionSource from '../HomeCoreSection.vue?raw'

describe('HomeCoreSection route form', () => {
  it('keeps a single complete route-planning form without smart-fill or advanced-toggle code', () => {
    expect(homeCoreSectionSource).toContain('mustVisitPoiNames')
    expect(homeCoreSectionSource).not.toContain('defineAsyncComponent')
    expect(homeCoreSectionSource).not.toContain('aiPanelVisible')
    expect(homeCoreSectionSource).not.toContain('ai-panel')
    expect(homeCoreSectionSource).not.toContain('showAdvanced')
    expect(homeCoreSectionSource).not.toContain('advanced-toggle')
  })
})
