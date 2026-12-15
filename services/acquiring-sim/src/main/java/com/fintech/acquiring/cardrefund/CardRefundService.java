package com.fintech.acquiring.cardrefund;

import com.fintech.acquiring.cardpayment.CardPayment;
import com.fintech.acquiring.cardpayment.CardPaymentNotFoundException;
import com.fintech.acquiring.cardpayment.CardPaymentRepository;
import com.fintech.acquiring.cardpayment.CardPaymentStatus;
import com.fintech.acquiring.common.Audit;
import com.fintech.acquiring.common.Ids;
import com.fintech.acquiring.common.Timestamps;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CardRefundService {

    private final CardPaymentRepository payments;
    private final JdbcClient jdbc;

    CardRefundService(CardPaymentRepository payments, JdbcClient jdbc) {
        this.payments = payments;
        this.jdbc = jdbc;
    }

    @Transactional
    CardRefundResponse refund(String merchantId, CreateCardRefundCommand command, Audit audit) {
        CardPayment payment = payments.lock(merchantId, command.cardPaymentId())
                .orElseThrow(() -> new CardPaymentNotFoundException(command.cardPaymentId()));
        if (payment.status() != CardPaymentStatus.CAPTURED || command.amount() > payment.refundableAmount()) {
            throw new CardPaymentNotRefundableException(payment);
        }

        payments.addRefund(payment.id(), command.amount());
        CardRefundResponse refund = new CardRefundResponse(Ids.newId(), payment.id(), command.amount(),
                payment.currency(), CardRefundStatus.COMPLETED, Timestamps.now());
        insert(refund, audit);
        return refund;
    }

    private void insert(CardRefundResponse refund, Audit audit) {
        jdbc.sql("""
                        INSERT INTO card_refunds (id, card_payment_id, amount, created_at, request_id, actor_id)
                        VALUES (:id, :cardPaymentId, :amount, :createdAt, :requestId, :actorId)
                        """)
                .param("id", refund.id())
                .param("cardPaymentId", refund.cardPaymentId())
                .param("amount", refund.amount())
                .param("createdAt", Timestamps.toDatabase(refund.createdAt()))
                .param("requestId", audit.requestId())
                .param("actorId", audit.actorId())
                .update();
    }
}
