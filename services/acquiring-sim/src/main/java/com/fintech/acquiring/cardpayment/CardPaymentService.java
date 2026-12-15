package com.fintech.acquiring.cardpayment;

import com.fintech.acquiring.common.Audit;
import com.fintech.acquiring.common.Ids;
import com.fintech.acquiring.common.Timestamps;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CardPaymentService {

    private final CardPaymentRepository payments;
    private final SimulationProperties simulation;

    CardPaymentService(CardPaymentRepository payments, SimulationProperties simulation) {
        this.payments = payments;
        this.simulation = simulation;
    }

    @Transactional
    CardPaymentResponse charge(String merchantId, CreateCardPaymentRequest request, Audit audit) {
        CardToken card = CardToken.of(request.cardToken());
        Instant now = Timestamps.now();
        CardPayment payment = new CardPayment(Ids.newId(), merchantId, request.merchantReference(),
                request.cardToken(), request.amount(), request.currency(), card.outcome(), card.declineReason(),
                card == CardToken.DELAYED ? now.plus(simulation.settlementDelay()) : null, 0, now);
        if (payments.insert(payment, audit)) {
            return CardPaymentResponse.from(payment);
        }
        CardPayment existing = payments.findByReference(merchantId, request.merchantReference()).orElseThrow();
        if (!existing.sameAs(request)) {
            throw new MerchantReferenceReusedException(request.merchantReference());
        }
        return CardPaymentResponse.from(existing);
    }

    @Transactional
    CardPaymentResponse get(String merchantId, UUID id) {
        payments.settleDue(id, Timestamps.now());
        return CardPaymentResponse.from(payments.find(merchantId, id)
                .orElseThrow(() -> new CardPaymentNotFoundException(id)));
    }
}
