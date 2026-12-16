import '@fontsource-variable/onest'
import './app/styles.css'
import { VueQueryPlugin } from '@tanstack/vue-query'
import { createApp, watch } from 'vue'
import { createWebHistory } from 'vue-router'
import App from './app/App.vue'
import { createQueries } from './app/queries'
import { createAppRouter } from './app/router'
import { leaveWhenSessionEnds } from './app/sessionEnd'
import { currentLocale, i18n, setLocale } from './shared/i18n'
import { applyTheme } from './shared/theme/theme'

const queries = createQueries()
const router = createAppRouter(queries, createWebHistory())

leaveWhenSessionEnds(queries, router)

watch(
  [router.currentRoute, i18n.global.locale],
  ([route]) => {
    const title = route.meta.title
    document.title = title ? `${i18n.global.t(`pages.${title}`)} · FinTech` : 'FinTech'
  },
  { immediate: true },
)

applyTheme()
setLocale(currentLocale())

createApp(App).use(i18n).use(VueQueryPlugin, { queryClient: queries }).use(router).mount('#app')
