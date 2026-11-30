package br.edu.utfpr.pb.pw44s.server.controller;

import br.edu.utfpr.pb.pw44s.server.dto.ItensOrderDTO;
import br.edu.utfpr.pb.pw44s.server.dto.OrderDTO;
import br.edu.utfpr.pb.pw44s.server.dto.OrderStatusHistoryDTO;
import br.edu.utfpr.pb.pw44s.server.model.Order;
import br.edu.utfpr.pb.pw44s.server.repository.OrderStatusHistoryRepository;
import br.edu.utfpr.pb.pw44s.server.service.IOrderService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("orders")
public class OrderController {

    private final IOrderService orderService;
    private final OrderStatusHistoryRepository historyRepository;

    public OrderController(IOrderService orderService,
                           OrderStatusHistoryRepository historyRepository) {
        this.orderService = orderService;
        this.historyRepository = historyRepository;
    }

    /**POST /orders
     * Body: { "addressId": 1, "itens": [{ "productId": 2, "quantity": 3 }] }*/
    @PostMapping
    public ResponseEntity<OrderDTO> create(
            @RequestBody @Valid OrderDTO orderDTO,
            @AuthenticationPrincipal UserDetails userDetails) {

        Order order = orderService.createOrder(orderDTO, userDetails.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(toDTO(order));
    }

    /**Lista todos os pedidos do usuario autenticado.
     * GET /orders*/
    @GetMapping
    public ResponseEntity<List<OrderDTO>> findAll(
            @AuthenticationPrincipal UserDetails userDetails) {

        List<OrderDTO> orders = orderService
                .findByUsername(userDetails.getUsername())
                .stream()
                .map(this::toDTO)
                .collect(Collectors.toList());

        return ResponseEntity.ok(orders);
    }

    /**
     * Lista paginada dos pedidos do usuario autenticado (RNF05).
     * GET /orders/page?page=0&size=10&sort=date,desc
     */
    @GetMapping("/page")
    public ResponseEntity<Page<OrderDTO>> findAllPaged(
            @AuthenticationPrincipal UserDetails userDetails,
            Pageable pageable) {

        Page<OrderDTO> page = orderService
                .findByUsername(userDetails.getUsername(), pageable)
                .map(this::toDTO);
        return ResponseEntity.ok(page);
    }

    /**Retorna os detalhes de um pedido específico pelo ID.
     * GET /orders/{id}*/
    @GetMapping("{id}")
    public ResponseEntity<OrderDTO> findById(@PathVariable Long id,
                                             @AuthenticationPrincipal UserDetails userDetails) {
        Order order = orderService.findOne(id);
        if (order == null) {
            return ResponseEntity.notFound().build();
        }
        if (!isOwnerOrPrivileged(order, userDetails)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return ResponseEntity.ok(toDTO(order));
    }

    /**
     * Historico de alteracoes de status do pedido (RF10).
     * Acessivel ao dono do pedido ou a ADMIN/OPERADOR/VISUALIZADOR.
     */
    @GetMapping("{id}/history")
    public ResponseEntity<List<OrderStatusHistoryDTO>> history(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        Order order = orderService.findOne(id);
        if (order == null) {
            return ResponseEntity.notFound().build();
        }
        if (!isOwnerOrPrivileged(order, userDetails)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        List<OrderStatusHistoryDTO> history = historyRepository
                .findByOrderIdOrderByChangedAtDesc(id)
                .stream()
                .map(OrderStatusHistoryDTO::fromEntity)
                .collect(Collectors.toList());
        return ResponseEntity.ok(history);
    }

    private boolean isOwnerOrPrivileged(Order order, UserDetails userDetails) {
        if (order.getUser().getUsername().equals(userDetails.getUsername())) {
            return true;
        }
        return userDetails.getAuthorities().stream()
                .map(org.springframework.security.core.GrantedAuthority::getAuthority)
                .anyMatch(r -> r.equals("ROLE_ADMIN")
                        || r.equals("ROLE_OPERADOR")
                        || r.equals("ROLE_VISUALIZADOR"));
    }

    // --- mapeamento interno ---
    private OrderDTO toDTO(Order order) {
        List<ItensOrderDTO> itensDTO = order.getItens().stream()
                .map(item -> ItensOrderDTO.builder()
                        .id(item.getId())
                        .productId(item.getProduct().getId())
                        .productName(item.getProduct().getName())
                        .price(item.getPrice())
                        .quantity(item.getQuantity())
                        .build())
                .collect(Collectors.toList());

        return OrderDTO.builder()
                .id(order.getId())
                .date(order.getDate())
                .valorInicial(order.getValorInicial())
                .desconto(order.getDesconto())
                .valorFinal(order.getValorFinal())
                .formaPgto(order.getFormaPgto())
                .username(order.getUser().getUsername())
                .addressId(order.getAddress() != null ? order.getAddress().getId() : null)
                .itens(itensDTO)
                .status(order.getStatus())
                .codigoRastreio(order.getCodigoRastreio())
                .build();
    }
}
