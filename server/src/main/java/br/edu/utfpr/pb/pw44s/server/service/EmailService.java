package br.edu.utfpr.pb.pw44s.server.service;

import br.edu.utfpr.pb.pw44s.server.model.Order;
import br.edu.utfpr.pb.pw44s.server.model.OrderStatus;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

/** Envio de e-mail transacional (RF09). Rodado em thread @Async. */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    private static final Logger audit = LoggerFactory.getLogger("audit.email");

    private final JavaMailSender mailSender;
    private final TemplateEngine templateEngine;
    private final String from;
    private final boolean enabled;

    public EmailService(JavaMailSender mailSender,
                        TemplateEngine templateEngine,
                        @Value("${app.mail.from:noreply@trabalho-hyper.local}") String from,
                        @Value("${app.mail.enabled:true}") boolean enabled) {
        this.mailSender = mailSender;
        this.templateEngine = templateEngine;
        this.from = from;
        this.enabled = enabled;
    }

    @Async
    public void sendOrderStatusChanged(Order order,
                                       OrderStatus previousStatus,
                                       OrderStatus newStatus,
                                       String observacao) {
        if (!enabled) {
            log.info("[RF09] E-mail desativado (app.mail.enabled=false). Pedido={}", order.getId());
            return;
        }
        if (order.getUser() == null || order.getUser().getEmail() == null) {
            log.warn("[RF09] Pedido id={} sem e-mail de destinatario; envio ignorado.", order.getId());
            return;
        }
        String to = order.getUser().getEmail();
        try {
            Context ctx = new Context();
            ctx.setVariable("clienteNome", order.getUser().getDisplayName());
            ctx.setVariable("pedidoId", order.getId());
            ctx.setVariable("statusAnterior", previousStatus != null ? previousStatus.name() : "-");
            ctx.setVariable("statusNovo", newStatus.name());
            ctx.setVariable("codigoRastreio", order.getCodigoRastreio());
            ctx.setVariable("observacao", observacao);

            String html = templateEngine.process("email/order-status-changed", ctx);

            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(from);
            helper.setTo(to);
            helper.setSubject("Pedido #" + order.getId() + " - " + newStatus.name());
            helper.setText(html, true);

            mailSender.send(message);
            audit.info("[RF09] sent to={} pedido={} status={}", to, order.getId(), newStatus);
        } catch (MessagingException | RuntimeException e) {
            audit.error("[RF09] failed to={} pedido={} reason={}",
                    to, order.getId(), e.toString());
            log.error("[RF09] Falha ao enviar e-mail", e);
        }
    }
}
