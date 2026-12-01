package br.edu.utfpr.pb.pw44s.server.service.impl;

import br.edu.utfpr.pb.pw44s.server.dto.ItensOrderDTO;
import br.edu.utfpr.pb.pw44s.server.dto.OrderDTO;
import br.edu.utfpr.pb.pw44s.server.model.Address;
import br.edu.utfpr.pb.pw44s.server.model.AttachmentType;
import br.edu.utfpr.pb.pw44s.server.model.ItensOrder;
import br.edu.utfpr.pb.pw44s.server.model.Order;
import br.edu.utfpr.pb.pw44s.server.model.OrderStatus;
import br.edu.utfpr.pb.pw44s.server.model.OrderStatusHistory;
import br.edu.utfpr.pb.pw44s.server.model.OrderStatusTransition;
import br.edu.utfpr.pb.pw44s.server.model.Product;
import br.edu.utfpr.pb.pw44s.server.model.User;
import br.edu.utfpr.pb.pw44s.server.repository.AddressRepository;
import br.edu.utfpr.pb.pw44s.server.repository.OrderAttachmentRepository;
import br.edu.utfpr.pb.pw44s.server.repository.OrderRepository;
import br.edu.utfpr.pb.pw44s.server.repository.OrderSpecifications;
import br.edu.utfpr.pb.pw44s.server.repository.OrderStatusHistoryRepository;
import br.edu.utfpr.pb.pw44s.server.repository.ProductRepository;
import br.edu.utfpr.pb.pw44s.server.service.AuthService;
import br.edu.utfpr.pb.pw44s.server.service.IOrderService;
import br.edu.utfpr.pb.pw44s.server.service.event.OrderStatusChangedEvent;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class OrderServiceImpl extends CrudServiceImpl<Order, Long>
        implements IOrderService {

    private static final Logger audit = LoggerFactory.getLogger("audit.order");

    private static final String PDF = "application/pdf";

    private final OrderRepository orderRepository;
    private final AddressRepository addressRepository;
    private final ProductRepository productRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final OrderAttachmentRepository attachmentRepository;
    private final AuthService authService;
    private final ApplicationEventPublisher eventPublisher;

    public OrderServiceImpl(OrderRepository orderRepository,
                            AddressRepository addressRepository,
                            ProductRepository productRepository,
                            OrderStatusHistoryRepository historyRepository,
                            OrderAttachmentRepository attachmentRepository,
                            AuthService authService,
                            ApplicationEventPublisher eventPublisher) {
        this.orderRepository = orderRepository;
        this.addressRepository = addressRepository;
        this.productRepository = productRepository;
        this.historyRepository = historyRepository;
        this.attachmentRepository = attachmentRepository;
        this.authService = authService;
        this.eventPublisher = eventPublisher;
    }

    @Override
    protected JpaRepository<Order, Long> getRepository() {
        return this.orderRepository;
    }

    @Override
    @Transactional
    public Order createOrder(OrderDTO orderDTO, String username) {
        // 1. Carrega o usuário autenticado
        User user = (User) authService.loadUserByUsername(username);

        // 2. Carrega o endereço de entrega (deve pertencer ao usuário)
        Address address = addressRepository.findById(orderDTO.getAddressId())
                .orElseThrow(() -> new IllegalArgumentException("Endereço não encontrado."));

        // 3. Monta o pedido (nasce em AGUARDANDO_PAGAMENTO - RF07)
        Order order = Order.builder()
                .user(user)
                .address(address)
                .date(LocalDateTime.now())
                .formaPgto(orderDTO.getFormaPgto())
                .status(OrderStatus.AGUARDANDO_PAGAMENTO)
                .itens(new ArrayList<>())
                .build();

        // 4. Adiciona os itens com preço vindo do produto (servidor)
        for (ItensOrderDTO itemDTO : orderDTO.getItens()) {
            Product product = productRepository.findById(itemDTO.getProductId())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Produto não encontrado: ID " + itemDTO.getProductId()));

            ItensOrder item = ItensOrder.builder()
                    .order(order)
                    .product(product)
                    .price(product.getPrice())
                    .quantity(itemDTO.getQuantity())
                    .build();

            order.getItens().add(item);
        }

        // 5. Calcula valorInicial (soma bruta dos itens)
        BigDecimal valorInicial = order.getItens().stream()
                .map(item -> item.getPrice()
                        .multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // 6. Desconto enviado pelo cliente (0 se não informado)
        BigDecimal desconto = orderDTO.getDesconto() != null
                ? orderDTO.getDesconto()
                : BigDecimal.ZERO;

        order.setValorInicial(valorInicial);
        order.setDesconto(desconto);
        order.setValorFinal(valorInicial.subtract(desconto));

        // 7. Salva o pedido junto com seus itens (CascadeType.ALL)
        Order saved = orderRepository.save(order);
        audit.info("[RF07] create orderId={} username={} total={} itens={}",
                saved.getId(), username, saved.getValorFinal(), saved.getItens().size());
        return saved;
    }

    @Override
    public List<Order> findByUsername(String username) {
        User user = (User) authService.loadUserByUsername(username);
        return orderRepository.findByUser(user);
    }

    @Override
    public Page<Order> findByUsername(String username, Pageable pageable) {
        User user = (User) authService.loadUserByUsername(username);
        return orderRepository.findByUser(user, pageable);
    }

    @Override
    @Transactional
    public Order updateStatus(Long orderId,
                              OrderStatus newStatus,
                              String codigoRastreio,
                              String observacao,
                              String actorUsername) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new EntityNotFoundException("Pedido nao encontrado: " + orderId));

        OrderStatus current = order.getStatus();
        if (!OrderStatusTransition.isAllowed(current, newStatus)) {
            throw new IllegalStateException(
                    "Transicao invalida: " + current + " -> " + newStatus
                            + ". Permitidas: " + OrderStatusTransition.nextAllowed(current));
        }

        // RF07/RF08: a transicao EM_SEPARACAO -> EM_TRANSPORTE exige ao menos
        // um anexo do tipo NOTA_FISCAL em PDF vinculado ao pedido.
        if (newStatus == OrderStatus.EM_TRANSPORTE) {
            boolean hasNf = attachmentRepository.existsByOrderIdAndTypeAndContentType(
                    orderId, AttachmentType.NOTA_FISCAL, PDF);
            if (!hasNf) {
                throw new IllegalStateException(
                        "Anexe a nota fiscal (.pdf) antes de enviar o pedido para transporte.");
            }
        }

        OrderStatus previous = current;
        order.setStatus(newStatus);
        if (codigoRastreio != null && !codigoRastreio.isBlank()) {
            order.setCodigoRastreio(codigoRastreio.trim());
        }
        Order saved = orderRepository.save(order);
        audit.info("[RF07] update-status orderId={} {} -> {} actor={} rastreio={} obs={}",
                saved.getId(), previous, newStatus, actorUsername,
                saved.getCodigoRastreio(), observacao);

        // RF10: grava o historico da alteracao (quem, quando, de/para, observacao)
        User actor = null;
        try {
            actor = (User) authService.loadUserByUsername(actorUsername);
        } catch (Exception ignored) {
            // mantem null se o usuario nao for encontrado (não deveria acontecer)
        }
        OrderStatusHistory historyEntry = OrderStatusHistory.builder()
                .order(saved)
                .previousStatus(previous)
                .newStatus(newStatus)
                .changedBy(actor)
                .changedAt(LocalDateTime.now())
                .observacao(observacao)
                .build();
        historyRepository.save(historyEntry);

        eventPublisher.publishEvent(
                new OrderStatusChangedEvent(saved, previous, newStatus, actorUsername, observacao));

        return saved;
    }

    @Override
    public Page<Order> findAllAdmin(OrderStatus status,
                                    String cliente,
                                    LocalDateTime dateFrom,
                                    LocalDateTime dateTo,
                                    Pageable pageable) {
        Specification<Order> spec = Specification.allOf(
                OrderSpecifications.byStatus(status),
                OrderSpecifications.byCliente(cliente),
                OrderSpecifications.dateFrom(dateFrom),
                OrderSpecifications.dateTo(dateTo));
        return orderRepository.findAll(spec, pageable);
    }
}
