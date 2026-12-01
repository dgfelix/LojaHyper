package br.edu.utfpr.pb.pw44s.server.repository;

import br.edu.utfpr.pb.pw44s.server.model.Order;
import br.edu.utfpr.pb.pw44s.server.model.OrderStatus;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;

/** Specifications para listagem administrativa de pedidos (RF05). */
public final class OrderSpecifications {

    private OrderSpecifications() {}

    public static Specification<Order> byStatus(OrderStatus status) {
        if (status == null) return null;
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    /** Busca por username OU displayName do cliente (case-insensitive, like). */
    public static Specification<Order> byCliente(String term) {
        if (term == null || term.isBlank()) return null;
        String like = "%" + term.trim().toLowerCase() + "%";
        return (root, query, cb) -> {
            Join<Object, Object> user = root.join("user", JoinType.LEFT);
            Predicate byUsername    = cb.like(cb.lower(user.get("username")),    like);
            Predicate byDisplayName = cb.like(cb.lower(user.get("displayName")), like);
            return cb.or(byUsername, byDisplayName);
        };
    }

    public static Specification<Order> dateFrom(LocalDateTime from) {
        if (from == null) return null;
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("date"), from);
    }

    public static Specification<Order> dateTo(LocalDateTime to) {
        if (to == null) return null;
        return (root, query, cb) -> cb.lessThanOrEqualTo(root.get("date"), to);
    }
}
