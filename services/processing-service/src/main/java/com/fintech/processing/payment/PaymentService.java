package com.fintech.processing.payment;

import com.fintech.processing.common.Audit;
import com.fintech.processing.common.Ids;
import com.fintech.processing.common.SagaProperties;
import com.fintech.processing.common.Timestamps;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService {

    private final PaymentRepository payments;
    private final SagaProperties saga;

    public PaymentService(PaymentRepository payments, SagaProperties saga) {
        this.payments = payments;
        this.saga = saga;
    }

    @Transactional
    public PaymentResponse create(CreatePaymentRequest request, Audit audit) {
        if (request.payerAccountId().equals(request.payeeAccountId())) {
            throw new SameAccountException();
        }
        Payment payment = new Payment(Ids.newId(), request.payerAccountId(), request.payeeAccountId(),
                request.amount(), request.currency(), PaymentStatus.NEW, null, null, 0, null, audit.actorId(),
                Timestamps.now());
        payments.insert(payment, audit, saga.leaseSeconds());
        return PaymentResponse.from(payment);
    }

    @Transactional(readOnly = true)
    public PaymentResponse get(UUID id) {
        return PaymentResponse.from(payments.findById(id).orElseThrow(() -> new PaymentNotFoundException(id)));
    }
}
