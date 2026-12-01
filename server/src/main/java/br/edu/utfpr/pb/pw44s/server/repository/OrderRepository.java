package br.edu.utfpr.pb.pw44s.server.repository;

import br.edu.utfpr.pb.pw44s.server.model.Order;
import br.edu.utfpr.pb.pw44s.server.model.OrderStatus;
import br.edu.utfpr.pb.pw44s.server.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long>, JpaSpecificationExecutor<Order> {
    List<Order> findByUser(User user);

    Page<Order> findByUser(User user, Pageable pageable);

    /**
     * RF04: quantidade de pedidos agrupada por status.
     * Resultado: Object[]{OrderStatus status, Long count}.
     */
    @Query("select o.status, count(o) from Order o group by o.status")
    List<Object[]> countByStatus();

    /**
     * RF04: soma de valor_final agrupada por ano e mes, excluindo os pedidos
     * com o status informado (normalmente CANCELADO).
     * Resultado: Object[]{Integer year, Integer month, BigDecimal total}.
     */
    @Query("select year(o.date) as y, month(o.date) as m, coalesce(sum(o.valorFinal), 0) " +
           "from Order o " +
           "where o.date >= :startDate and o.status <> :excludedStatus " +
           "group by year(o.date), month(o.date) " +
           "order by year(o.date), month(o.date)")
    List<Object[]> sumRevenueByMonth(@Param("startDate") LocalDateTime startDate,
                                     @Param("excludedStatus") OrderStatus excludedStatus);
}
