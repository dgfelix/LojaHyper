package br.edu.utfpr.pb.pw44s.server.service.event;

import br.edu.utfpr.pb.pw44s.server.service.EmailService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Dispara e-mail de boas-vindas quando a ativacao for commitada (RF13). */
@Component
public class UserActivatedEventListener {

    private static final Logger log = LoggerFactory.getLogger(UserActivatedEventListener.class);

    private final EmailService emailService;

    public UserActivatedEventListener(EmailService emailService) {
        this.emailService = emailService;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onUserActivated(UserActivatedEvent event) {
        log.debug("[RF13] Ativacao detectada user={}", event.getActivatedUser().getUsername());
        emailService.sendUserActivated(event.getActivatedUser(), event.getActivatedBy());
    }
}
