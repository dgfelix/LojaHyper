package br.edu.utfpr.pb.pw44s.server.dto;

import br.edu.utfpr.pb.pw44s.server.model.Order;
import br.edu.utfpr.pb.pw44s.server.model.OrderStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Resumo de pedido usado na listagem administrativa (RF05). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderSummaryDTO {

    private Long id;
    private LocalDateTime date;
    private OrderStatus status;
    private String clienteUsername;
    private String clienteDisplayName;
    private BigDecimal valorFinal;
    private String codigoRastreio;
    private int totalItens;

    public static OrderSummaryDTO fromEntity(Order o) {
        int itens = 0;
        if (o.getItens() != null) {
            itens = o.getItens().stream().mapToInt(i -> i.getQuantity()).sum();
        }
        return OrderSummaryDTO.builder()
                .id(o.getId())
                .date(o.getDate())
                .status(o.getStatus())
                .clienteUsername(o.getUser() != null ? o.getUser().getUsername() : null)
                .clienteDisplayName(o.getUser() != null ? o.getUser().getDisplayName() : null)
                .valorFinal(o.getValorFinal())
                .codigoRastreio(o.getCodigoRastreio())
                .totalItens(itens)
                .build();
    }
}
