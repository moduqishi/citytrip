import { describe, expect, it } from 'vitest'
import communitySource from '../Community.vue?raw'

describe('Community view recovery', () => {
  it('shows a dedicated empty-state recovery card instead of a bare empty placeholder', () => {
    expect(communitySource).toContain('class="empty-community-card state-card"')
    expect(communitySource).toContain('当前社区里还没有公开路线帖')
    expect(communitySource).toContain('去历史记录里发布')
    expect(communitySource).toContain('先生成一条新路线')
    expect(communitySource).toContain('handleOpenHistory')
    expect(communitySource).toContain('CommunitySortBar')
    expect(communitySource).toContain('description="暂时没有更多路线帖')
    expect(communitySource).not.toContain('CommunityFilterBar')
    expect(communitySource).not.toContain('model-keyword')
    expect(communitySource).not.toContain('model-theme')
  })
})
