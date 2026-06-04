import { describe, expect, it } from 'vitest'
import source from '../admin/CommunityManage.vue?raw'

describe('Admin community manage pin controls', () => {
  it('uses community pinned wording for governance actions', () => {
    expect(source).toContain('社区置顶')
    expect(source).toContain('置顶状态')
    expect(source).toContain('设为置顶')
    expect(source).toContain('取消置顶')
    expect(source).toContain('reqAdminCommunityPin')
  })
})
