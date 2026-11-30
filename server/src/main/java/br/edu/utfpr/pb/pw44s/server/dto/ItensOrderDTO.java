package br.edu.utfpr.pb.pw44s.server.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Getter @Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ItensOrderDTO {
    private Long id;

    @NotNull(message = "O produto do item e obrigatorio.")
    private Long productId;

    private String productName;

    private BigDecimal price;

    @Min(value = 1, message = "A quantidade minima do item e 1.")
    private int quantity;
}
