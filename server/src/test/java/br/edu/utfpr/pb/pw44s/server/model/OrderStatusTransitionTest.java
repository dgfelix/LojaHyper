package br.edu.utfpr.pb.pw44s.server.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testes unitarios puros (sem Spring) do mapa de transicoes do pedido (RF07).
 */
class OrderStatusTransitionTest {

    @Test
    @DisplayName("AGUARDANDO_PAGAMENTO aceita apenas PAGO e CANCELADO")
    void fromAguardandoPagamento() {
        assertThat(OrderStatusTransition.isAllowed(OrderStatus.AGUARDANDO_PAGAMENTO, OrderStatus.PAGO)).isTrue();
        assertThat(OrderStatusTransition.isAllowed(OrderStatus.AGUARDANDO_PAGAMENTO, OrderStatus.CANCELADO)).isTrue();
        assertThat(OrderStatusTransition.isAllowed(OrderStatus.AGUARDANDO_PAGAMENTO, OrderStatus.EM_SEPARACAO)).isFalse();
        assertThat(OrderStatusTransition.isAllowed(OrderStatus.AGUARDANDO_PAGAMENTO, OrderStatus.EM_TRANSPORTE)).isFalse();
        assertThat(OrderStatusTransition.isAllowed(OrderStatus.AGUARDANDO_PAGAMENTO, OrderStatus.ENTREGUE)).isFalse();
    }

    @Test
    @DisplayName("PAGO aceita EM_SEPARACAO e CANCELADO")
    void fromPago() {
        assertThat(OrderStatusTransition.isAllowed(OrderStatus.PAGO, OrderStatus.EM_SEPARACAO)).isTrue();
        assertThat(OrderStatusTransition.isAllowed(OrderStatus.PAGO, OrderStatus.CANCELADO)).isTrue();
        assertThat(OrderStatusTransition.isAllowed(OrderStatus.PAGO, OrderStatus.AGUARDANDO_PAGAMENTO)).isFalse();
        assertThat(OrderStatusTransition.isAllowed(OrderStatus.PAGO, OrderStatus.ENTREGUE)).isFalse();
    }

    @Test
    @DisplayName("EM_SEPARACAO aceita apenas EM_TRANSPORTE")
    void fromEmSeparacao() {
        assertThat(OrderStatusTransition.isAllowed(OrderStatus.EM_SEPARACAO, OrderStatus.EM_TRANSPORTE)).isTrue();
        assertThat(OrderStatusTransition.isAllowed(OrderStatus.EM_SEPARACAO, OrderStatus.CANCELADO)).isFalse();
        assertThat(OrderStatusTransition.isAllowed(OrderStatus.EM_SEPARACAO, OrderStatus.PAGO)).isFalse();
        assertThat(OrderStatusTransition.isAllowed(OrderStatus.EM_SEPARACAO, OrderStatus.ENTREGUE)).isFalse();
    }

    @Test
    @DisplayName("EM_TRANSPORTE aceita apenas ENTREGUE")
    void fromEmTransporte() {
        assertThat(OrderStatusTransition.isAllowed(OrderStatus.EM_TRANSPORTE, OrderStatus.ENTREGUE)).isTrue();
        assertThat(OrderStatusTransition.isAllowed(OrderStatus.EM_TRANSPORTE, OrderStatus.CANCELADO)).isFalse();
    }

    @Test
    @DisplayName("ENTREGUE e CANCELADO sao estados finais (nenhuma saida)")
    void finalStates() {
        for (OrderStatus target : OrderStatus.values()) {
            assertThat(OrderStatusTransition.isAllowed(OrderStatus.ENTREGUE, target))
                    .as("ENTREGUE -> " + target)
                    .isFalse();
            assertThat(OrderStatusTransition.isAllowed(OrderStatus.CANCELADO, target))
                    .as("CANCELADO -> " + target)
                    .isFalse();
        }
        assertThat(OrderStatusTransition.nextAllowed(OrderStatus.ENTREGUE)).isEmpty();
        assertThat(OrderStatusTransition.nextAllowed(OrderStatus.CANCELADO)).isEmpty();
    }

    @Test
    @DisplayName("null source ou target sempre retorna false")
    void nullsReturnFalse() {
        assertThat(OrderStatusTransition.isAllowed(null, OrderStatus.PAGO)).isFalse();
        assertThat(OrderStatusTransition.isAllowed(OrderStatus.PAGO, null)).isFalse();
        assertThat(OrderStatusTransition.isAllowed(null, null)).isFalse();
    }

    @Test
    @DisplayName("nextAllowed de AGUARDANDO_PAGAMENTO contem exatamente PAGO e CANCELADO")
    void nextAllowedFromInitial() {
        assertThat(OrderStatusTransition.nextAllowed(OrderStatus.AGUARDANDO_PAGAMENTO))
                .containsExactlyInAnyOrder(OrderStatus.PAGO, OrderStatus.CANCELADO);
    }
}
