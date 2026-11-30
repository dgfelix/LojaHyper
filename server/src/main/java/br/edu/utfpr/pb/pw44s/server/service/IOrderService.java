package br.edu.utfpr.pb.pw44s.server.service;

import br.edu.utfpr.pb.pw44s.server.dto.OrderDTO;
import br.edu.utfpr.pb.pw44s.server.model.Order;
import br.edu.utfpr.pb.pw44s.server.model.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface IOrderService extends ICrudService<Order, Long> {
    Order createOrder(OrderDTO orderDTO, String username);
    List<Order> findByUsername(String username);
    Page<Order> findByUsername(String username, Pageable pageable);

    /** Altera o status respeitando o ciclo de vida (RF07). */
    Order updateStatus(Long orderId,
                       OrderStatus newStatus,
                       String codigoRastreio,
                       String observacao,
                       String actorUsername);
}
