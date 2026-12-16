import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import App from '../App.vue'
import { homeForRole, canAccessRole } from '../router/roleRoutes'

describe('S3 application shell and role routing', () => {
  it('renders the router outlet', () => {
    const wrapper = mount(App, { global: { stubs: { RouterView: { template: '<div>route outlet</div>' } } } })
    expect(wrapper.text()).toContain('route outlet')
  })
  it('selects the correct role homepage', () => {
    expect(homeForRole('STUDENT')).toBe('/activities')
    expect(homeForRole('LEADER')).toBe('/leader')
    expect(homeForRole('ADMIN')).toBe('/admin')
    expect(homeForRole('unknown')).toBe('/login')
  })
  it('denies access to another role workspace', () => {
    expect(canAccessRole('STUDENT', 'ADMIN')).toBe(false)
    expect(canAccessRole('LEADER', 'LEADER')).toBe(true)
    expect(canAccessRole(null, 'STUDENT')).toBe(false)
  })
})
