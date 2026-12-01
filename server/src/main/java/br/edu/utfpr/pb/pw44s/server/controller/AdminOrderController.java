package br.edu.utfpr.pb.pw44s.server.controller;

import br.edu.utfpr.pb.pw44s.server.dto.AddressDTO;
import br.edu.utfpr.pb.pw44s.server.dto.ItensOrderDTO;
import br.edu.utfpr.pb.pw44s.server.dto.OrderAttachmentDTO;
import br.edu.utfpr.pb.pw44s.server.dto.OrderDetailDTO;
import br.edu.utfpr.pb.pw44s.server.dto.OrderStatusHistoryDTO;
import br.edu.utfpr.pb.pw44s.server.dto.OrderSummaryDTO;
import br.edu.utfpr.pb.pw44s.server.model.Order;
import br.edu.utfpr.pb.pw44s.server.model.OrderStatus;
import br.edu.utfpr.pb.pw44s.server.repository.OrderAttachmentRepository;
import br.edu.utfpr.pb.pw44s.server.repository.OrderStatusHistoryRepository;
import br.edu.utfpr.pb.pw44s.server.service.IOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Endpoints administrativos de pedidos (RF05 + RF07).
 * - GET  /admin/orders            lista paginada com filtros (ADMIN/OPERADOR/VISUALIZADOR)
 * - PATCH /admin/orders/{id}/status altera o status (ADMIN/OPERADOR)
 */
@RestController
@RequestMapping("/admin/orders")
@Tag(name = "Admin - Pedidos", description = "Listagem e gestao de pedidos (RF05, RF07)")
public class AdminOrderController {

    private final IOrderService orderService;
    private final OrderAttachmentRepository attachmentRepository;
    private final OrderStatusHistoryRepository historyRepository;

    public AdminOrderController(IOrderService orderService,
                                OrderAttachmentRepository attachmentRepository,
                                OrderStatusHistoryRepository historyRepository) {
        this.orderService = orderService;
        this.attachmentRepository = attachmentRepository;
        this.historyRepository = historyRepository;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','OPERADOR','VISUALIZADOR')")
    @Operation(summary = "Lista pedidos com paginacao e filtros (status, cliente, periodo) - RF05")
    public ResponseEntity<Page<OrderSummaryDTO>> list(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) String cliente,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime dateTo,
            Pageable pageable) {
        Page<OrderSummaryDTO> page = orderService
                .findAllAdmin(status, cliente, dateFrom, dateTo, pageable)
                .map(OrderSummaryDTO::fromEntity);
        return ResponseEntity.ok(page);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','OPERADOR','VISUALIZADOR')")
    @Operation(summary = "Detalhe completo do pedido (itens, cliente, anexos, historico) - RF06")
    @Transactional(readOnly = true)
    public ResponseEntity<OrderDetailDTO> detail(@PathVariable Long id) {
        Order order = orderService.findOne(id);
        if (order == null) {
            throw new EntityNotFoundException("Pedido nao encontrado: " + id);
        }

        List<ItensOrderDTO> itensDTO = order.getItens() == null ? List.of() : order.getItens().stream()
                .map(it -> ItensOrderDTO.builder()
                        .id(it.getId())
                        .productId(it.getProduct() != null ? it.getProduct().getId() : null)
                        .productName(it.getProduct() != null ? it.getProduct().getName() : null)
                        .price(it.getPrice())
                        .quantity(it.getQuantity())
                        .build())
                .collect(Collectors.toList());

        AddressDTO addressDTO = null;
        if (order.getAddress() != null) {
            addressDTO = AddressDTO.builder()
                    .id(order.getAddress().getId())
                    .city(order.getAddress().getCity())
                    .street(order.getAddress().getStreet())
                    .CEP(order.getAddress().getCEP())
                    .build();
        }

        List<OrderAttachmentDTO> attachments = attachmentRepository
                .findByOrderIdOrderByUploadedAtDesc(id).stream()
                .map(OrderAttachmentDTO::fromEntity)
                .collect(Collectors.toList());

        List<OrderStatusHistoryDTO> history = historyRepository
                .findByOrderIdOrderByChangedAtDesc(id).stream()
                .map(OrderStatusHistoryDTO::fromEntity)
                .collect(Collectors.toList());

        return ResponseEntity.ok(OrderDetailDTO.builder()
                .id(order.getId())
                .date(order.getDate())
                .status(order.getStatus())
                .codigoRastreio(order.getCodigoRastreio())
                .formaPgto(order.getFormaPgto())
                .valorInicial(order.getValorInicial())
                .desconto(order.getDesconto())
                .valorFinal(order.getValorFinal())
                .clienteUsername(order.getUser() != null ? order.getUser().getUsername() : null)
                .clienteDisplayName(order.getUser() != null ? order.getUser().getDisplayName() : null)
                .clienteEmail(order.getUser() != null ? order.getUser().getEmail() : null)
                .address(addressDTO)
                .itens(itensDTO)
                .attachments(attachments)
                .history(history)
                .build());
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN','OPERADOR')")
    @Operation(summary = "Altera o status do pedido respeitando o ciclo de vida (RF07/RF15)")
    public ResponseEntity<StatusResponse> updateStatus(@PathVariable Long id,
                                                       @RequestBody @Valid UpdateStatusPayload payload,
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
            @Size(max = 50, message = "Codigo de rastreio deve ter no maximo 50 caracteres.")
            String codigoRastreio,
            @Size(max = 500, message = "Observacao deve ter no maximo 500 caracteres.")
            String observacao
    ) {}

    public record StatusResponse(Long id, OrderStatus status, String codigoRastreio) {}
}
