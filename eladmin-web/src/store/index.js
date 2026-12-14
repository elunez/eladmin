import { createPinia } from 'pinia'

const pinia = createPinia()

export default pinia

export { useApiStore } from './modules/api'
export { useAppStore } from './modules/app'
export { usePermissionStore } from './modules/permission'
export { useSettingsStore } from './modules/settings'
export { useTagsViewStore } from './modules/tagsView'
export { useUserStore } from './modules/user'
