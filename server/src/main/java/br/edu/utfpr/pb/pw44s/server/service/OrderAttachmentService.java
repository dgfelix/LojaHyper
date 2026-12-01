package br.edu.utfpr.pb.pw44s.server.service;

import br.edu.utfpr.pb.pw44s.server.model.AttachmentType;
import br.edu.utfpr.pb.pw44s.server.model.Order;
import br.edu.utfpr.pb.pw44s.server.model.OrderAttachment;
import br.edu.utfpr.pb.pw44s.server.model.User;
import br.edu.utfpr.pb.pw44s.server.repository.OrderAttachmentRepository;
import br.edu.utfpr.pb.pw44s.server.repository.OrderRepository;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

/** Orquestra upload, listagem, download e remocao de anexos (RF08). */
@Service
public class OrderAttachmentService {

    private static final Logger audit = LoggerFactory.getLogger("audit.file");

    private final OrderRepository orderRepository;
    private final OrderAttachmentRepository attachmentRepository;
    private final StorageService storageService;
    private final AttachmentValidator validator;
    private final AuthService authService;

    public OrderAttachmentService(OrderRepository orderRepository,
                                  OrderAttachmentRepository attachmentRepository,
                                  StorageService storageService,
                                  AttachmentValidator validator,
                                  AuthService authService) {
        this.orderRepository = orderRepository;
        this.attachmentRepository = attachmentRepository;
        this.storageService = storageService;
        this.validator = validator;
        this.authService = authService;
    }

    @Transactional
    public OrderAttachment upload(Long orderId,
                                  AttachmentType type,
                                  MultipartFile file,
                                  String actorUsername) {
        validator.validate(file, type);
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new EntityNotFoundException("Pedido nao encontrado: " + orderId));

        String key = storageService.store(file, orderId);

        User actor = null;
        try {
            actor = (User) authService.loadUserByUsername(actorUsername);
        } catch (Exception ignored) { /* mantem null */ }

        OrderAttachment entity = OrderAttachment.builder()
                .order(order)
                .type(type)
                .fileName(file.getOriginalFilename() != null ? file.getOriginalFilename() : "anexo")
                .contentType(file.getContentType())
                .sizeBytes(file.getSize())
                .storageKey(key)
                .uploadedBy(actor)
                .uploadedAt(LocalDateTime.now())
                .build();

        OrderAttachment saved = attachmentRepository.save(entity);
        audit.info("[RF08] upload id={} type={} orderId={} actor={} size={}B name={}",
                saved.getId(), type, orderId, actorUsername, saved.getSizeBytes(),
                saved.getFileName());
        return saved;
    }

    public List<OrderAttachment> listByOrder(Long orderId) {
        return attachmentRepository.findByOrderIdOrderByUploadedAtDesc(orderId);
    }

    public OrderAttachment findById(Long attachmentId) {
        return attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new EntityNotFoundException("Anexo nao encontrado: " + attachmentId));
    }

    public Resource load(OrderAttachment attachment) {
        return storageService.load(attachment.getStorageKey());
    }

    @Transactional
    public void delete(Long attachmentId) {
        OrderAttachment att = findById(attachmentId);
        storageService.delete(att.getStorageKey());
        attachmentRepository.delete(att);
        audit.info("[RF08] delete id={} orderId={}", attachmentId, att.getOrder().getId());
    }
}
