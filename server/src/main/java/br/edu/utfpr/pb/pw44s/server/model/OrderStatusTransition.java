package br.edu.utfpr.pb.pw44s.server.model;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Mapa de transicoes permitidas no ciclo de vida do pedido (RF07).
 *
 * <pre>
 *   AGUARDANDO_PAGAMENTO -> PAGO, CANCELADO
 *   PAGO                 -> EM_SEPARACAO, CANCELADO
 *   EM_SEPARACAO         -> EM_TRANSPORTE   (RF07 completo: exigira anexo NF em PDF)
 *   EM_TRANSPORTE        -> ENTREGUE
 *   ENTREGUE             -> (final)
 *   CANCELADO            -> (final)
 * </pre>
 */
public final class OrderStatusTransition {

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED;

    static {
        ALLOWED = new EnumMap<>(OrderStatus.class);
        ALLOWED.put(OrderStatus.AGUARDANDO_PAGAMENTO, EnumSet.of(OrderStatus.PAGO, OrderStatus.CANCELADO));
        ALLOWED.put(OrderStatus.PAGO,                 EnumSet.of(OrderStatus.EM_SEPARACAO, OrderStatus.CANCELADO));
        ALLOWED.put(OrderStatus.EM_SEPARACAO,         EnumSet.of(OrderStatus.EM_TRANSPORTE));
        ALLOWED.put(OrderStatus.EM_TRANSPORTE,        EnumSet.of(OrderStatus.ENTREGUE));
        ALLOWED.put(OrderStatus.ENTREGUE,             EnumSet.noneOf(OrderStatus.class));
        ALLOWED.put(OrderStatus.CANCELADO,            EnumSet.noneOf(OrderStatus.class));
    }

    private OrderStatusTransition() {
    }

    public static boolean isAllowed(OrderStatus from, OrderStatus to) {
        if (from == null || to == null) return false;
        return ALLOWED.getOrDefault(from, EnumSet.noneOf(OrderStatus.class)).contains(to);
    }

    public static Set<OrderStatus> nextAllowed(OrderStatus from) {
        return EnumSet.copyOf(ALLOWED.getOrDefault(from, EnumSet.noneOf(OrderStatus.class)));
    }
}
