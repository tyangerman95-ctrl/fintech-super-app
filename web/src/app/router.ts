import type { QueryClient } from '@tanstack/vue-query'
import {
  createRouter,
  type RouteRecordRaw,
  type Router,
  type RouterHistory,
  type RouteLocationNormalized,
} from 'vue-router'
import { clientQuery } from '@/features/client/client'
import { rememberReturnPath, takeReturnPath } from '@/features/session/returnPath'
import { sessionQuery } from '@/features/session/session'
import { rememberSignOutReason } from '@/features/session/signOutReason'
import type { Messages } from '@/shared/i18n/ru'

declare module 'vue-router' {
  interface RouteMeta {
    title: keyof Messages['pages']
    public?: boolean
    forClients?: boolean
  }
}

const routes: RouteRecordRaw[] = [
  {
    path: '/welcome',
    name: 'welcome',
    component: () => import('@/features/session/WelcomePage.vue'),
    meta: { title: 'welcome', public: true },
  },
  {
    path: '/unavailable',
    name: 'unavailable',
    component: () => import('@/app/UnavailablePage.vue'),
    meta: { title: 'unavailable', public: true },
  },
  {
    path: '/',
    component: () => import('@/app/AppShell.vue'),
    children: [
      {
        path: '',
        name: 'home',
        component: () => import('@/features/home/HomePage.vue'),
        meta: { title: 'home', forClients: true },
      },
      {
        path: 'onboarding',
        name: 'onboarding',
        component: () => import('@/features/client/OnboardingPage.vue'),
        meta: { title: 'onboarding' },
      },
      {
        path: 'accounts/:id',
        name: 'account',
        component: () => import('@/features/accounts/AccountPage.vue'),
        props: true,
        meta: { title: 'account', forClients: true },
      },
      {
        path: 'accounts/:id/top-up',
        name: 'top-up',
        component: () => import('@/features/topup/TopUpPage.vue'),
        props: true,
        meta: { title: 'topUp', forClients: true },
      },
      {
        path: 'transfer',
        name: 'transfer',
        component: () => import('@/features/transfer/TransferPage.vue'),
        meta: { title: 'transfer', forClients: true },
      },
      {
        path: 'transfers/:id',
        name: 'transfer-result',
        component: () => import('@/features/transfer/TransferResultPage.vue'),
        props: true,
        meta: { title: 'transfer', forClients: true },
      },
      {
        path: 'market',
        name: 'market',
        component: () => import('@/features/market/CatalogPage.vue'),
        meta: { title: 'market' },
      },
      {
        path: 'market/products/:id',
        name: 'product',
        component: () => import('@/features/market/ProductPage.vue'),
        props: true,
        meta: { title: 'product' },
      },
      {
        path: 'market/products/:id/buy',
        name: 'checkout',
        component: () => import('@/features/orders/CheckoutPage.vue'),
        props: true,
        meta: { title: 'checkout' },
      },
      {
        path: 'market/orders',
        name: 'orders',
        component: () => import('@/features/orders/OrdersPage.vue'),
        meta: { title: 'orders' },
      },
      {
        path: 'market/orders/:id',
        name: 'order',
        component: () => import('@/features/orders/OrderPage.vue'),
        props: true,
        meta: { title: 'order' },
      },
      {
        path: 'shop',
        name: 'shop',
        component: () => import('@/features/shop/ShopPage.vue'),
        meta: { title: 'shop' },
      },
      {
        path: 'shop/open',
        name: 'open-shop',
        component: () => import('@/features/shop/OpenShopPage.vue'),
        meta: { title: 'openShop', forClients: true },
      },
      {
        path: 'shop/products/new',
        name: 'new-product',
        component: () => import('@/features/shop/NewProductPage.vue'),
        meta: { title: 'newProduct' },
      },
      {
        path: 'shop/orders',
        name: 'shop-orders',
        component: () => import('@/features/shop/ShopOrdersPage.vue'),
        meta: { title: 'shopOrders' },
      },
      {
        path: 'assistant',
        name: 'assistant',
        component: () => import('@/features/assistant/AssistantPage.vue'),
        meta: { title: 'assistant' },
      },
      {
        path: 'notifications',
        name: 'notifications',
        component: () => import('@/features/notifications/NotificationsPage.vue'),
        meta: { title: 'notifications' },
      },
      {
        path: 'settings',
        name: 'settings',
        component: () => import('@/features/settings/SettingsPage.vue'),
        meta: { title: 'settings' },
      },
      {
        path: ':path(.*)*',
        name: 'not-found',
        component: () => import('@/app/NotFoundPage.vue'),
        meta: { title: 'notFound' },
      },
    ],
  },
]

if (import.meta.env.DEV) {
  routes.unshift({
    path: '/ui-kit',
    name: 'ui-kit',
    component: () => import('@/app/UiKitPage.vue'),
    meta: { title: 'home', public: true },
  })
}

export function createAppRouter(queries: QueryClient, history: RouterHistory): Router {
  const router = createRouter({ history, routes, scrollBehavior: () => ({ top: 0 }) })
  router.beforeEach((to) => guard(queries, to))
  return router
}

async function guard(queries: QueryClient, to: RouteLocationNormalized) {
  if (to.name === 'unavailable') {
    return true
  }
  if (to.query['sign-in'] === 'failed') {
    rememberSignOutReason('failed')
    return { name: 'welcome' }
  }
  let user
  try {
    user = await queries.ensureQueryData(sessionQuery)
  } catch {
    return to.name === 'welcome' ? true : { name: 'unavailable', query: { from: to.fullPath } }
  }
  if (user === null) {
    if (to.meta.public) {
      return true
    }
    if (to.name !== 'home') {
      rememberReturnPath(to.fullPath)
    }
    return { name: 'welcome' }
  }
  if (to.name === 'welcome') {
    return { name: 'home' }
  }
  const returnPath = to.name === 'home' ? takeReturnPath() : null
  return returnPath ?? guardClientPages(queries, to)
}

async function guardClientPages(queries: QueryClient, to: RouteLocationNormalized) {
  const onboarding = to.name === 'onboarding'
  if (!to.meta.forClients && !onboarding) {
    return true
  }
  let client
  try {
    client = await queries.ensureQueryData(clientQuery)
  } catch {
    return { name: 'unavailable', query: { from: to.fullPath } }
  }
  if (client === null) {
    return onboarding || { name: 'onboarding' }
  }
  return onboarding ? { name: 'home' } : true
}
