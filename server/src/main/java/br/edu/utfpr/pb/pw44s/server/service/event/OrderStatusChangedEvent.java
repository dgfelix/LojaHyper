package br.edu.utfpr.pb.pw44s.server.service.event;

import br.edu.utfpr.pb.pw44s.server.model.Order;
import br.edu.utfpr.pb.pw44s.server.model.OrderStatus;
import lombok.Getter;

/**
 * Evento publicado quando o status de um pedido muda (RF07).
 * Consumido por RF09 (e-mail) e RF11 (log/auditoria).
 */
@Getter
public class OrderStatusChangedEvent {
    private final Order order;
    private final OrderStatus previousStatus;
    private final OrderStatus newStatus;
    private final String actorUsername;
    private final String observacao;

    public OrderStatusChangedEvent(Order order,
                                   OrderStatus previousStatus,
                                   OrderStatus newStatus,
                                   String actorUsername,
                                   String observacao) {
        this.order = order;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
        this.actorUsername = actorUsername;
        this.observacao = observacao;
    }
}
