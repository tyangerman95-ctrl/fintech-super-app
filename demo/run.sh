#!/usr/bin/env bash
source "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

TOP_UP=5000000
TRANSFER=$((1000000 + RANDOM % 10000 * 100))
PRICE=1500000

heading "1. Security"
STATUS="$(curl -s -o /dev/null -w '%{http_code}' "$GATEWAY/bank/v1/accounts")" || true
expect_http 401 "request without a token"
passed "a request without a token is rejected: 401"

heading "2. Bank: two clients with accounts"
prepare_people
passed "Alice and Bob are bank clients and have KZT accounts"
request GET "/bank/v1/accounts/$BOB_ACCOUNT" "$ALICE"
expect_http 404 "another client's account"
passed "Alice cannot see Bob's account: 404"
request POST "/bank/v1/accounts/$ALICE_ACCOUNT/top-ups" "$ALICE" "{\"amount\":$TOP_UP}"
expect_http 201 "top-up"
newest_notification_of "$ALICE"; ALICE_NEWEST="$NEWEST"
newest_notification_of "$BOB"; BOB_NEWEST="$NEWEST"
passed "Alice topped up $(tenge "$TOP_UP")"

heading "3. Bank: transfer by phone"
request POST /bank/v1/recipients/search "$ALICE" "{\"phone\":\"$BOB_PHONE\"}"
expect_http 200 "recipient search"
passed "the phone belongs to $(field displayName)"
balance_of "$ALICE" "$ALICE_ACCOUNT"; ALICE_BEFORE="$BALANCE"
balance_of "$BOB" "$BOB_ACCOUNT"; BOB_BEFORE="$BALANCE"
KEY="$(new_key)"
TRANSFER_BODY="{\"fromAccountId\":\"$ALICE_ACCOUNT\",\"phone\":\"$BOB_PHONE\",\"amount\":$TRANSFER}"
request POST /bank/v1/transfers "$ALICE" "$TRANSFER_BODY" "$KEY"
expect_http 201 "transfer"
expect_equal "$(field status)" COMPLETED "transfer status"
FIRST_TRANSFER="$(field id)"
passed "Alice sent Bob $(tenge "$TRANSFER")"
request POST /bank/v1/transfers "$ALICE" "$TRANSFER_BODY" "$KEY"
expect_http 201 "repeated transfer"
expect_equal "$(field id)" "$FIRST_TRANSFER" "transfer ID of the repeated request"
balance_of "$ALICE" "$ALICE_ACCOUNT"
expect_equal "$BALANCE" "$((ALICE_BEFORE - TRANSFER))" "Alice's balance"
balance_of "$BOB" "$BOB_ACCOUNT"
expect_equal "$BALANCE" "$((BOB_BEFORE + TRANSFER))" "Bob's balance"
passed "the same request sent twice moved the money once"
balance_of "$BOB" "$BOB_ACCOUNT"
request POST /bank/v1/transfers "$BOB" \
  "{\"fromAccountId\":\"$BOB_ACCOUNT\",\"phone\":\"$BOB_PHONE\",\"amount\":100}"
expect_http 422 "transfer to own phone"
passed "a transfer to your own phone is rejected: 422"

heading "4. Marketplace: purchase, refund, payout"
ensure_shop "$BOB" "$BOB_ACCOUNT"
add_product "$BOB" "$PRICE" 10
passed "Bob sells a coffee grinder for $(tenge "$PRICE")"
buy "$ALICE" "$PRODUCT" tok_insufficient_funds
expect_equal "$ORDER_STATUS" FAILED "order with a declined card"
passed "a declined card: order FAILED, $(field failureReason)"
buy "$ALICE" "$PRODUCT" tok_success
wait_for_order "$ORDER" PAID "$ALICE"
REFUNDED_ORDER="$ORDER"
passed "order PAID, the money waits in Bob's escrow account"
request POST "/marketplace/v1/orders/$REFUNDED_ORDER/refund" "$ALICE"
expect_http 200 "refund"
wait_for_order "$REFUNDED_ORDER" REFUNDED "$ALICE"
passed "Alice changed her mind: order REFUNDED"
buy "$ALICE" "$PRODUCT" tok_success
wait_for_order "$ORDER" PAID "$ALICE"
balance_of "$BOB" "$PAYOUT_ACCOUNT"; BOB_BEFORE="$BALANCE"
request POST "/marketplace/v1/orders/$ORDER/confirm-receipt" "$ALICE"
expect_http 200 "receipt confirmation"
wait_for_order "$ORDER" COMPLETED "$ALICE"
balance_of "$BOB" "$PAYOUT_ACCOUNT"
expect_equal "$BALANCE" "$((BOB_BEFORE + PRICE))" "Bob's balance after the payout"
passed "Alice confirmed receipt: Bob received $(tenge "$PRICE")"
request POST "/marketplace/v1/orders/$ORDER/refund" "$ALICE"
expect_http 409 "refund after the payout"
passed "a refund after the payout is rejected: 409"

heading "5. Events: statement and notifications"
wait_for_text "/bank/v1/accounts/$ALICE_ACCOUNT/statement" "$ALICE" "\"amount\":$TRANSFER"
passed "the transfer is in Alice's statement"
wait_for_new_notification "$ALICE" "$ALICE_NEWEST" bank.transfer.sent
wait_for_new_notification "$BOB" "$BOB_NEWEST" marketplace.payout.sent
passed "Alice and Bob received their notifications"

heading "6. Ledger"
assert_ledger_balanced

heading "All scenarios passed"
