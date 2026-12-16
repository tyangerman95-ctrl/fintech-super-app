import type { ErrorCode } from '@/shared/api/errors'

const codes: Record<ErrorCode, string> = {
  ACCOUNT_NOT_FOUND: 'Счёт не найден.',
  CLIENT_ALREADY_ONBOARDED: 'Вы уже клиент банка.',
  IDEMPOTENCY_KEY_INVALID: 'Не удалось отправить операцию. Попробуйте ещё раз.',
  IDEMPOTENCY_KEY_REUSED: 'Данные операции изменились. Проверьте их и отправьте заново.',
  INVALID_PAYOUT_ACCOUNT: 'На этот счёт нельзя получать выплаты. Выберите другой.',
  ONBOARDING_REQUIRED: 'Сначала заполните анкету клиента.',
  ORDER_NOT_FOUND: 'Заказ не найден.',
  ORDER_NOT_PAID: 'Это действие доступно только для оплаченного заказа.',
  OUT_OF_STOCK: 'Столько товара нет в наличии.',
  OWN_PRODUCT: 'Нельзя купить товар в своём магазине.',
  PHONE_ALREADY_REGISTERED: 'Этот номер уже принадлежит другому клиенту.',
  PRODUCT_NOT_FOUND: 'Товар не найден.',
  RECIPIENT_NOT_FOUND: 'По этому номеру нет клиента банка со счётом в этой валюте.',
  REQUEST_IN_PROGRESS: 'Операция ещё выполняется.',
  REQUEST_REJECTED: 'Банк отклонил операцию. Проверьте данные.',
  SELF_TRANSFER: 'Нельзя перевести самому себе.',
  SELLER_ALREADY_REGISTERED: 'Вы уже зарегистрировали магазин.',
  SELLER_NOT_REGISTERED: 'Сначала зарегистрируйте магазин.',
  SERVICE_UNAVAILABLE: 'Сервис временно недоступен. Попробуйте через минуту.',
  TRANSFER_NOT_FOUND: 'Перевод не найден.',
}

export const ru = {
  app: {
    skipToContent: 'К содержанию',
    navigation: 'Разделы',
    loading: 'Загрузка',
    close: 'Закрыть',
    retry: 'Повторить',
  },
  pages: {
    welcome: 'Вход',
    home: 'Главная',
    settings: 'Настройки',
    notFound: 'Страница не найдена',
    unavailable: 'Сервис недоступен',
  },
  welcome: {
    title: 'Счета, переводы и покупки в одном месте',
    text: 'Пароль вводится на отдельной защищённой странице.',
    signIn: 'Войти',
    register: 'Зарегистрироваться',
    demo: 'Учебный проект: деньги здесь ненастоящие.',
    failed: 'Войти не получилось. Попробуйте ещё раз.',
    ended: 'Сеанс завершён. Войдите снова, и вы вернётесь на ту же страницу.',
    idle: 'Вы вышли автоматически: 15 минут не было действий.',
  },
  home: {
    greeting: 'Здравствуйте, {name}',
  },
  settings: {
    language: 'Язык',
    theme: 'Оформление',
    themes: { system: 'Авто', light: 'Светлое', dark: 'Тёмное' },
    account: 'Учётная запись',
    signOut: 'Выйти',
  },
  idle: {
    title: 'Вы ещё здесь?',
    text: 'Для безопасности мы завершим сеанс через {seconds} с.',
    stay: 'Остаться',
    signOut: 'Выйти сейчас',
  },
  notFound: {
    title: 'Такой страницы нет',
    text: 'Возможно, ссылка устарела.',
    home: 'На главную',
  },
  unavailable: {
    title: 'Не удаётся связаться с банком',
    text: 'Проверьте интернет и повторите.',
  },
  errors: {
    codes,
    network: 'Нет связи с банком. Проверьте интернет.',
    tooManyRequests: 'Слишком много запросов. Подождите несколько секунд.',
    unknownOutcome: 'Банк пока не подтвердил операцию. Повторите: второй раз деньги не спишутся.',
    unexpected: 'Что-то пошло не так. Попробуйте ещё раз.',
  },
}

export type Messages = typeof ru
