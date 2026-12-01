package br.edu.utfpr.pb.pw44s.server.controller;

import br.edu.utfpr.pb.pw44s.server.model.Order;
import br.edu.utfpr.pb.pw44s.server.model.OrderStatus;
import br.edu.utfpr.pb.pw44s.server.model.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.hibernate.envers.AuditReader;
import org.hibernate.envers.AuditReaderFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

/**
 * Consulta da trilha de auditoria gerada pelo Hibernate Envers (RNF08).
 * Mostra as revisoes de Order e User usando AuditReader.
 */
@RestController
@RequestMapping("/admin/audit")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin - Auditoria", description = "Revisoes das entidades auditadas (RNF08)")
public class AuditController {

    @PersistenceContext
    private EntityManager entityManager;

    @GetMapping("/orders/{id}")
    @Operation(summary = "Revisoes do pedido (Envers)")
    @Transactional(readOnly = true)
    public ResponseEntity<List<RevisionDTO>> orderRevisions(@PathVariable Long id) {
        AuditReader reader = AuditReaderFactory.get(entityManager);
        @SuppressWarnings("unchecked")
        List<Number> revs = reader.getRevisions(Order.class, id);
        List<RevisionDTO> result = new ArrayList<>(revs.size());
        for (Number rev : revs) {
            Order snapshot = reader.find(Order.class, id, rev);
            OrderStatus status = snapshot != null ? snapshot.getStatus() : null;
            String codigoRastreio = snapshot != null ? snapshot.getCodigoRastreio() : null;
            long timestamp = reader.getRevisionDate(rev).getTime();
            result.add(new RevisionDTO(rev.intValue(), timestamp, status, codigoRastreio));
        }
        return ResponseEntity.ok(result);
    }

    @GetMapping("/users/{id}")
    @Operation(summary = "Revisoes do usuario (Envers)")
    @Transactional(readOnly = true)
    public ResponseEntity<List<UserRevisionDTO>> userRevisions(@PathVariable Long id) {
        AuditReader reader = AuditReaderFactory.get(entityManager);
        @SuppressWarnings("unchecked")
        List<Number> revs = reader.getRevisions(User.class, id);
        List<UserRevisionDTO> result = new ArrayList<>(revs.size());
        for (Number rev : revs) {
            User snapshot = reader.find(User.class, id, rev);
            long timestamp = reader.getRevisionDate(rev).getTime();
            result.add(new UserRevisionDTO(
                    rev.intValue(),
                    timestamp,
                    snapshot != null ? snapshot.getUsername() : null,
                    snapshot != null && snapshot.isActive(),
                    snapshot != null ? snapshot.getEmail() : null));
        }
        return ResponseEntity.ok(result);
    }

    public record RevisionDTO(int rev, long timestamp, OrderStatus status, String codigoRastreio) {}
    public record UserRevisionDTO(int rev, long timestamp, String username, boolean active, String email) {}
}
