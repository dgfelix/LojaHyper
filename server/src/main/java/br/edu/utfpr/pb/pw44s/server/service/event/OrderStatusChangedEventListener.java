package br.edu.utfpr.pb.pw44s.server.service.event;

import br.edu.utfpr.pb.pw44s.server.service.EmailService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Dispara e-mail do RF09 apos a transacao do updateStatus commitar. */
@Component
public class OrderStatusChangedEventListener {

    private static final Logger log = LoggerFactory.getLogger(OrderStatusChangedEventListener.class);

    private final EmailService emailService;

    public OrderStatusChangedEventListener(EmailService emailService) {
        this.emailService = emailService;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onStatusChanged(OrderStatusChangedEvent event) {
        log.debug("[RF09] Processando evento de mudanca pedido={} -> {}",
                event.getOrder().getId(), event.getNewStatus());
        emailService.sendOrderStatusChanged(
                event.getOrder(),
                event.getPreviousStatus(),
                event.getNewStatus(),
                event.getObservacao());
    }
}
