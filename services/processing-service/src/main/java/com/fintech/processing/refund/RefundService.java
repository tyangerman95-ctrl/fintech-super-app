package com.fintech.processing.refund;

import com.fintech.processing.common.Audit;
import com.fintech.processing.common.Ids;
import com.fintech.processing.common.SagaProperties;
import com.fintech.processing.common.Timestamps;
import com.fintech.processing.payment.Payment;
import com.fintech.processing.payment.PaymentNotFoundException;
import com.fintech.processing.payment.PaymentRepository;
import com.fintech.processing.payment.PaymentStatus;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RefundService {

    private final RefundRepository refunds;
    private final PaymentRepository payments;
    private final SagaProperties saga;

    RefundService(RefundRepository refunds, PaymentRepository payments, SagaProperties saga) {
        this.refunds = refunds;
        this.payments = payments;
        this.saga = saga;
    }

    @Transactional
    public RefundResponse create(CreateRefundCommand command, Audit audit) {
        Payment payment = payments.lock(command.paymentId())
                .orElseThrow(() -> new PaymentNotFoundException(command.paymentId()));
        if (payment.status() != PaymentStatus.CAPTURED) {
            throw new PaymentNotRefundableException(payment.id(), payment.status());
        }
        if (command.amount() > payment.refundableAmount()) {
            throw new RefundExceedsPaymentException(payment.id(), payment.refundableAmount());
        }

        payments.changeRefundedAmount(payment.id(), command.amount());
        Refund refund = new Refund(Ids.newId(), payment.id(), command.amount(), payment.currency(), RefundStatus.NEW,
                null, null, audit.actorId(), Timestamps.now());
        refunds.insert(refund, audit, saga.leaseSeconds());
        return RefundResponse.from(refund);
    }

    @Transactional(readOnly = true)
    public RefundResponse get(UUID id) {
        return RefundResponse.from(refunds.findById(id).orElseThrow(() -> new RefundNotFoundException(id)));
    }
}
