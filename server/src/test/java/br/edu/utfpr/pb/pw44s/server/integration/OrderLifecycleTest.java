package br.edu.utfpr.pb.pw44s.server.integration;

import br.edu.utfpr.pb.pw44s.server.dto.ItensOrderDTO;
import br.edu.utfpr.pb.pw44s.server.dto.OrderDTO;
import br.edu.utfpr.pb.pw44s.server.model.Address;
import br.edu.utfpr.pb.pw44s.server.model.OrderStatus;
import br.edu.utfpr.pb.pw44s.server.repository.AddressRepository;
import br.edu.utfpr.pb.pw44s.server.repository.OrderRepository;
import br.edu.utfpr.pb.pw44s.server.repository.OrderStatusHistoryRepository;
import br.edu.utfpr.pb.pw44s.server.repository.UserRepository;
import br.edu.utfpr.pb.pw44s.server.service.IOrderService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Teste de integracao do ciclo de vida do pedido (RF07) usando Postgres real
 * via Testcontainers. Garante que as regras:
 *  - transicao invalida eh rejeitada
 *  - transicao para EM_TRANSPORTE sem nota fiscal eh rejeitada
 *  - o historico eh persistido corretamente
 */
class OrderLifecycleTest extends IntegrationTestBase {

    @Autowired
    private IOrderService orderService;
    @Autowired
    private OrderRepository orderRepository;
    @Autowired
    private OrderStatusHistoryRepository historyRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private AddressRepository addressRepository;

    @AfterEach
    void cleanUp() {
        // Limpa somente os pedidos criados nos testes; os usuarios e enderecos
        // seed sao preservados pelas migrations.
        historyRepository.deleteAll();
        orderRepository.deleteAll();
    }

    @Test
    @DisplayName("Pedido novo nasce em AGUARDANDO_PAGAMENTO")
    void createOrderStartsInAguardandoPagamento() {
        OrderDTO dto = buildOrderDTO();
        var created = orderService.createOrder(dto, "admin");
        assertThat(created.getStatus()).isEqualTo(OrderStatus.AGUARDANDO_PAGAMENTO);
        assertThat(created.getValorFinal()).isEqualByComparingTo(new BigDecimal("12999.00"));
    }

    @Test
    @DisplayName("Transicao invalida eh rejeitada com IllegalStateException")
    void invalidTransitionIsRejected() {
        OrderDTO dto = buildOrderDTO();
        var created = orderService.createOrder(dto, "admin");

        assertThatThrownBy(() -> orderService.updateStatus(
                created.getId(), OrderStatus.ENTREGUE, null, null, "admin"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Transicao invalida");
    }

    @Test
    @DisplayName("EM_TRANSPORTE sem nota fiscal eh rejeitado")
    void transporteSemNotaFiscalIsRejected() {
        OrderDTO dto = buildOrderDTO();
        var created = orderService.createOrder(dto, "admin");
        orderService.updateStatus(created.getId(), OrderStatus.PAGO, null, null, "admin");
        orderService.updateStatus(created.getId(), OrderStatus.EM_SEPARACAO, null, null, "admin");

        assertThatThrownBy(() -> orderService.updateStatus(
                created.getId(), OrderStatus.EM_TRANSPORTE, "BR123", null, "admin"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("nota fiscal");
    }

    @Test
    @DisplayName("Transicoes validas geram historico ordenado")
    void successfulTransitionsGenerateHistory() {
        OrderDTO dto = buildOrderDTO();
        var created = orderService.createOrder(dto, "admin");
        orderService.updateStatus(created.getId(), OrderStatus.PAGO, null, "Confirmado", "admin");
        orderService.updateStatus(created.getId(), OrderStatus.EM_SEPARACAO, null, "No CD", "admin");

        var history = historyRepository.findByOrderIdOrderByChangedAtDesc(created.getId());
        assertThat(history).hasSize(2);
        assertThat(history.get(0).getNewStatus()).isEqualTo(OrderStatus.EM_SEPARACAO);
        assertThat(history.get(0).getPreviousStatus()).isEqualTo(OrderStatus.PAGO);
        assertThat(history.get(1).getNewStatus()).isEqualTo(OrderStatus.PAGO);
        assertThat(history.get(1).getObservacao()).isEqualTo("Confirmado");
    }

    private OrderDTO buildOrderDTO() {
        // admin e o id=1 do seed (migration V2)
        Address address = addressRepository.save(Address.builder()
                .city("Curitiba")
                .street("Rua Teste")
                .CEP("80000000")
                .user(userRepository.findByUsername("admin"))
                .build());
        return OrderDTO.builder()
                .formaPgto("PIX")
                .addressId(address.getId())
                .desconto(BigDecimal.ZERO)
                .itens(List.of(ItensOrderDTO.builder()
                        .productId(1L)
                        .quantity(1)
                        .build()))
                .build();
    }
}
