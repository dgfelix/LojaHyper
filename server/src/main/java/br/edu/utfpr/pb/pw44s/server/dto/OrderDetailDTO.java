package br.edu.utfpr.pb.pw44s.server.dto;

import br.edu.utfpr.pb.pw44s.server.model.OrderStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Agrega todas as informacoes do pedido em um unico payload (RF06):
 * itens, cliente, valores, anexos e historico.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderDetailDTO {

    private Long id;
    private LocalDateTime date;
    private OrderStatus status;
    private String codigoRastreio;
    private String formaPgto;
    private BigDecimal valorInicial;
    private BigDecimal desconto;
    private BigDecimal valorFinal;

    // Cliente
    private String clienteUsername;
    private String clienteDisplayName;
    private String clienteEmail;

    // Endereco de entrega
    private AddressDTO address;

    // Itens
    private List<ItensOrderDTO> itens;

    // Anexos (RF08)
    private List<OrderAttachmentDTO> attachments;

    // Historico (RF10)
    private List<OrderStatusHistoryDTO> history;
}
