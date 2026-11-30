package br.edu.utfpr.pb.pw44s.server.dto;

import br.edu.utfpr.pb.pw44s.server.model.OrderStatus;
import br.edu.utfpr.pb.pw44s.server.model.OrderStatusHistory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderStatusHistoryDTO {

    private Long id;
    private Long orderId;
    private OrderStatus previousStatus;
    private OrderStatus newStatus;
    private String changedByUsername;
    private String changedByDisplayName;
    private LocalDateTime changedAt;
    private String observacao;

    public static OrderStatusHistoryDTO fromEntity(OrderStatusHistory h) {
        return OrderStatusHistoryDTO.builder()
                .id(h.getId())
                .orderId(h.getOrder() != null ? h.getOrder().getId() : null)
                .previousStatus(h.getPreviousStatus())
                .newStatus(h.getNewStatus())
                .changedByUsername(h.getChangedBy() != null ? h.getChangedBy().getUsername() : null)
                .changedByDisplayName(h.getChangedBy() != null ? h.getChangedBy().getDisplayName() : null)
                .changedAt(h.getChangedAt())
                .observacao(h.getObservacao())
                .build();
    }
}
