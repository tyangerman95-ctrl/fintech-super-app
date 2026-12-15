package com.fintech.acquiring.cardpayment;

import java.util.Arrays;

enum CardToken {
    SUCCESS("tok_success", CardPaymentStatus.CAPTURED, null),
    INSUFFICIENT_FUNDS("tok_insufficient_funds", CardPaymentStatus.DECLINED, "Insufficient funds on the card"),
    EXPIRED_CARD("tok_expired_card", CardPaymentStatus.DECLINED, "The card has expired"),
    DELAYED("tok_delayed", CardPaymentStatus.PROCESSING, null),
    TIMEOUT("tok_timeout", CardPaymentStatus.CAPTURED, null);

    private final String token;
    private final CardPaymentStatus outcome;
    private final String declineReason;

    CardToken(String token, CardPaymentStatus outcome, String declineReason) {
        this.token = token;
        this.outcome = outcome;
        this.declineReason = declineReason;
    }

    static CardToken of(String token) {
        return Arrays.stream(values())
                .filter(known -> known.token.equals(token))
                .findFirst()
                .orElseThrow(UnknownCardTokenException::new);
    }

    CardPaymentStatus outcome() {
        return outcome;
    }

    String declineReason() {
        return declineReason;
    }
}
