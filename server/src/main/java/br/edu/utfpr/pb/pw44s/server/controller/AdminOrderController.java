package br.edu.utfpr.pb.pw44s.server.controller;

import br.edu.utfpr.pb.pw44s.server.model.Order;
import br.edu.utfpr.pb.pw44s.server.model.OrderStatus;
import br.edu.utfpr.pb.pw44s.server.service.IOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

/**
 * Endpoints administrativos de pedidos (RF07 parcial).
 * Permite alterar o status respeitando o ciclo de vida.
 * Acesso restrito a ADMIN e OPERADOR.
 */
@RestController
@RequestMapping("/admin/orders")
@Tag(name = "Admin - Pedidos", description = "Gerenciamento de pedidos pelo ADMIN/OPERADOR (RF07)")
public class AdminOrderController {

    private final IOrderService orderService;

    public AdminOrderController(IOrderService orderService) {
        this.orderService = orderService;
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN','OPERADOR')")
    @Operation(summary = "Altera o status do pedido respeitando o ciclo de vida (RF07)")
    public ResponseEntity<StatusResponse> updateStatus(@PathVariable Long id,
                                                       @RequestBody UpdateStatusPayload payload,
                                                       @AuthenticationPrincipal UserDetails userDetails) {
        Order updated = orderService.updateStatus(
                id,
                payload.status(),
                payload.codigoRastreio(),
                payload.observacao(),
                userDetails.getUsername());
        return ResponseEntity.ok(
                new StatusResponse(updated.getId(), updated.getStatus(), updated.getCodigoRastreio()));
    }

    public record UpdateStatusPayload(
            @NotNull(message = "O novo status e obrigatorio.") OrderStatus status,
            String codigoRastreio,
            String observacao
    ) {}

    public record StatusResponse(Long id, OrderStatus status, String codigoRastreio) {}
}
