set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
GATEWAY="${GATEWAY_URL:-http://localhost:8080}/api"
KEYCLOAK="${KEYCLOAK_URL:-http://localhost:8180}"
REALM_FILE="$ROOT/infra/keycloak/fintech-realm.json"
WAIT_SECONDS="${WAIT_SECONDS:-60}"

STATUS=""
BODY=""

heading() { printf '\n\033[1m%s\033[0m\n' "$1"; }
passed() { printf '  \033[32mOK\033[0m  %s\n' "$1"; }
failed() {
  printf '  \033[31mFAIL\033[0m  %s\n' "$1" >&2
  printf '  last response: %s %s\n' "$STATUS" "$BODY" >&2
  exit 1
}

field() { sed -nE "s/.*[{,]\"$1\":\"?([^\",}]*)\"?[,}].*/\1/p" <<<"${2:-$BODY}" | head -n 1; }
first_field() { grep -oE "\"$1\":\"[^\"]*\"" <<<"$BODY" | head -n 1 | cut -d'"' -f4 || true; }
new_key() { printf 'demo-%s-%s%s' "$(date +%s)" "$RANDOM" "$RANDOM"; }
tenge() { printf '%d.%02d KZT' "$(($1 / 100))" "$(($1 % 100))"; }

password_of() {
  grep -A 12 "\"username\": \"$1\"" "$REALM_FILE" | sed -nE 's/.*"value": "([^"]*)".*/\1/p' | head -n 1
}

login() {
  local response
  response="$(curl -s --data-urlencode "password=$(password_of "$1")" \
    -d grant_type=password -d client_id=fintech-dev -d "username=$1" \
    "$KEYCLOAK/realms/fintech/protocol/openid-connect/token")" || true
  TOKEN="$(sed -nE 's/.*"access_token":"([^"]*)".*/\1/p' <<<"$response")"
  if [[ -z "$TOKEN" ]]; then
    echo "Cannot sign in as $1 at $KEYCLOAK. Is the stack running? docker compose up -d --build --wait" >&2
    exit 1
  fi
}

request() {
  local method="$1" path="$2" token="$3" body="${4:-}" key="${5:-$(new_key)}" response
  local options=(-s -w '\n%{http_code}' -X "$method" -H "Authorization: Bearer $token")
  if [[ "$method" != GET ]]; then
    options+=(-H "Idempotency-Key: $key" -H 'Content-Type: application/json' -d "$body")
  fi
  response="$(curl "${options[@]}" "$GATEWAY$path")" || true
  STATUS="${response##*$'\n'}"
  BODY="${response%$'\n'*}"
}

expect_http() { [[ "$STATUS" == "$1" ]] || failed "$2: expected HTTP $1, got $STATUS"; }
expect_equal() { [[ "$1" == "$2" ]] || failed "$3: expected $2, got $1"; }

wait_for_order() {
  local order="$1" expected="$2" token="$3" deadline=$((SECONDS + WAIT_SECONDS))
  while ((SECONDS < deadline)); do
    request GET "/marketplace/v1/orders/$order" "$token"
    if [[ "$STATUS" == 200 && "$(field status)" == "$expected" ]]; then
      return
    fi
    sleep 1
  done
  failed "order $order did not become $expected in $WAIT_SECONDS s"
}

wait_for_text() {
  local path="$1" token="$2" text="$3" deadline=$((SECONDS + WAIT_SECONDS))
  while ((SECONDS < deadline)); do
    request GET "$path" "$token"
    if [[ "$STATUS" == 200 && "$BODY" == *"$text"* ]]; then
      return
    fi
    sleep 1
  done
  failed "$path did not contain $text in $WAIT_SECONDS s"
}

newest_notification_of() {
  request GET '/notifications/v1/notifications?limit=1' "$1"
  expect_http 200 "notification history"
  NEWEST="$(first_field id)"
}

wait_for_new_notification() {
  local token="$1" newest="${2:-none}" template="$3" deadline=$((SECONDS + WAIT_SECONDS))
  while ((SECONDS < deadline)); do
    request GET '/notifications/v1/notifications?limit=100' "$token"
    if [[ "$STATUS" == 200 && "${BODY%%"$newest"*}" == *"\"$template\""* ]]; then
      return
    fi
    sleep 1
  done
  failed "no new notification $template in $WAIT_SECONDS s"
}

ensure_client() {
  local token="$1" first="$2" last="$3"
  request GET /bank/v1/clients/me "$token"
  if [[ "$STATUS" != 200 ]]; then
    local phone
    phone="$(printf '+7701%04d%03d' "$((RANDOM % 10000))" "$((RANDOM % 1000))")"
    request POST /bank/v1/clients "$token" "{\"phone\":\"$phone\",\"firstName\":\"$first\",\"lastName\":\"$last\"}"
    expect_http 201 "onboarding of $first"
  fi
  PHONE="$(field phone)"
}

ensure_account() {
  local token="$1"
  request GET /bank/v1/accounts "$token"
  expect_http 200 "list of accounts"
  ACCOUNT="$(first_field id)"
  if [[ -z "$ACCOUNT" ]]; then
    request POST /bank/v1/accounts "$token" '{"currency":"KZT"}'
    expect_http 201 "opening an account"
    ACCOUNT="$(field id)"
  fi
}

ensure_shop() {
  local token="$1" account="$2"
  request GET /marketplace/v1/sellers/me "$token"
  if [[ "$STATUS" != 200 ]]; then
    request POST /marketplace/v1/sellers "$token" "{\"shopName\":\"Steppe Coffee\",\"payoutAccountId\":\"$account\"}"
    expect_http 201 "shop registration"
  fi
  PAYOUT_ACCOUNT="$(field payoutAccountId)"
}

balance_of() {
  request GET "/bank/v1/accounts/$2" "$1"
  expect_http 200 "account balance"
  BALANCE="$(field balance)"
}

add_product() {
  request POST /marketplace/v1/products "$1" \
    "{\"title\":\"Coffee grinder\",\"description\":\"Hand grinder\",\"price\":$2,\"stock\":$3}"
  expect_http 201 "adding a product"
  PRODUCT="$(field id)"
}

buy() {
  request POST /marketplace/v1/orders "$1" "{\"productId\":\"$2\",\"quantity\":1,\"cardToken\":\"$3\"}"
  expect_http 201 "order with $3"
  ORDER="$(field id)"
  ORDER_STATUS="$(field status)"
}

sign_in() {
  login alice; ALICE="$TOKEN"
  login bob; BOB="$TOKEN"
}

prepare_people() {
  sign_in
  ensure_client "$ALICE" Alice Smith
  ensure_account "$ALICE"; ALICE_ACCOUNT="$ACCOUNT"
  ensure_client "$BOB" Bob Brown; BOB_PHONE="$PHONE"
  ensure_account "$BOB"; BOB_ACCOUNT="$ACCOUNT"
}

assert_ledger_balanced() {
  local total
  total="$(cd "$ROOT" && docker compose exec -T postgres psql -U accounts -d accounts -tAc \
    'SELECT COALESCE(SUM(balance), 0) FROM accounts' | tr -d '[:space:]')"
  expect_equal "$total" 0 "sum of all ledger balances"
  passed "the sum of all account balances in the ledger is 0"
}
