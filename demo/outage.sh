#!/usr/bin/env bash
source "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

PRICE=1500000
TRANSFER=100000
STOPPED=""

compose() { (cd "$ROOT" && docker compose "$@"); }
stop_service() { STOPPED="$1"; compose stop "$1" >/dev/null 2>&1; }
start_service() { compose up -d --no-deps --no-build --wait "$1" >/dev/null 2>&1; STOPPED=""; }
restore() { if [[ -n "$STOPPED" ]]; then start_service "$STOPPED"; fi; }
trap restore EXIT

heading "Preparation"
prepare_people
ensure_shop "$BOB" "$BOB_ACCOUNT"
add_product "$BOB" "$PRICE" 10
request POST "/bank/v1/accounts/$ALICE_ACCOUNT/top-ups" "$ALICE" '{"amount":1000000}'
expect_http 201 "top-up"
passed "Alice has money, Bob has a shop"

heading "1. The card acquirer is down"
stop_service acquiring-sim
buy "$ALICE" "$PRODUCT" tok_success
expect_equal "$ORDER_STATUS" PROCESSING "order during the outage"
passed "the order is accepted and stays PROCESSING"
start_service acquiring-sim
wait_for_order "$ORDER" PAID "$ALICE"
passed "the acquirer is back: the order became PAID by itself"

heading "2. The payment platform is down"
balance_of "$ALICE" "$ALICE_ACCOUNT"; BEFORE="$BALANCE"
stop_service processing-service
KEY="$(new_key)"
TRANSFER_BODY="{\"fromAccountId\":\"$ALICE_ACCOUNT\",\"phone\":\"$BOB_PHONE\",\"amount\":$TRANSFER}"
request POST /bank/v1/transfers "$ALICE" "$TRANSFER_BODY" "$KEY"
expect_http 503 "transfer during the outage"
passed "a transfer answers 503: the outcome is unknown, retry with the same key"
buy "$ALICE" "$PRODUCT" tok_success
expect_equal "$ORDER_STATUS" PROCESSING "order during the outage"
passed "a purchase is accepted and stays PROCESSING: the card is charged, the ledger is not"
start_service processing-service
sign_in
DEADLINE=$((SECONDS + WAIT_SECONDS))
request POST /bank/v1/transfers "$ALICE" "$TRANSFER_BODY" "$KEY"
while [[ "$STATUS" == 503 ]] && ((SECONDS < DEADLINE)); do
  sleep 2
  request POST /bank/v1/transfers "$ALICE" "$TRANSFER_BODY" "$KEY"
done
expect_http 201 "retried transfer"
expect_equal "$(field status)" COMPLETED "retried transfer status"
balance_of "$ALICE" "$ALICE_ACCOUNT"
expect_equal "$BALANCE" "$((BEFORE - TRANSFER))" "Alice's balance"
passed "the platform is back: the retry completed the transfer, the money moved once"
wait_for_order "$ORDER" PAID "$ALICE"
passed "the order became PAID by itself"

heading "3. Ledger"
assert_ledger_balanced

heading "Every operation survived the outages"
