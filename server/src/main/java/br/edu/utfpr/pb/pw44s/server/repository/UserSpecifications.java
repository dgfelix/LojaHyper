package br.edu.utfpr.pb.pw44s.server.repository;

import br.edu.utfpr.pb.pw44s.server.model.User;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

/**
 * Specifications reutilizaveis para listagem administrativa de usuarios (RF03).
 */
public final class UserSpecifications {

    private UserSpecifications() {
    }

    public static Specification<User> bySearch(String search) {
        if (search == null || search.isBlank()) {
            return null;
        }
        String term = "%" + search.trim().toLowerCase() + "%";
        return (root, query, cb) -> {
            Predicate byUsername    = cb.like(cb.lower(root.get("username")),    term);
            Predicate byDisplayName = cb.like(cb.lower(root.get("displayName")), term);
            Predicate byEmail       = cb.like(cb.lower(cb.coalesce(root.get("email"), "")), term);
            return cb.or(byUsername, byDisplayName, byEmail);
        };
    }

    public static Specification<User> byActive(Boolean active) {
        if (active == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("active"), active);
    }
}
