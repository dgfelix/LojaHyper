package br.edu.utfpr.pb.pw44s.server.repository;

import br.edu.utfpr.pb.pw44s.server.model.AttachmentType;
import br.edu.utfpr.pb.pw44s.server.model.OrderAttachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OrderAttachmentRepository extends JpaRepository<OrderAttachment, Long> {

    List<OrderAttachment> findByOrderIdOrderByUploadedAtDesc(Long orderId);

    /** Usado pela regra de nota fiscal obrigatoria antes de EM_TRANSPORTE (RF07). */
    boolean existsByOrderIdAndTypeAndContentType(Long orderId, AttachmentType type, String contentType);
}
