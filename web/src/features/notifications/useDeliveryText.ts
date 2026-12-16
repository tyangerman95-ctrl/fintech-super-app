import { useI18n } from 'vue-i18n'
import type { Delivery } from './notifications'

export function useDeliveryText() {
  const { t, te } = useI18n()

  return function deliveryText({ channel, status }: Delivery): string {
    const name = te(`channels.${channel}`) ? t(`channels.${channel}`) : channel
    const problem = `notifications.deliveries.${status}`
    return te(problem) ? t(problem, { channel: name }) : name
  }
}
