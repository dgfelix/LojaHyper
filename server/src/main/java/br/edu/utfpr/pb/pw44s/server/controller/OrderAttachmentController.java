package br.edu.utfpr.pb.pw44s.server.controller;

import br.edu.utfpr.pb.pw44s.server.dto.OrderAttachmentDTO;
import br.edu.utfpr.pb.pw44s.server.model.AttachmentType;
import br.edu.utfpr.pb.pw44s.server.model.OrderAttachment;
import br.edu.utfpr.pb.pw44s.server.service.OrderAttachmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.stream.Collectors;

/** Endpoints de anexos do pedido (RF08). */
@RestController
@RequestMapping("/orders/{orderId}/attachments")
@Tag(name = "Pedidos - Anexos", description = "Upload, listagem e download de anexos (RF08)")
public class OrderAttachmentController {

    private final OrderAttachmentService service;

    public OrderAttachmentController(OrderAttachmentService service) {
        this.service = service;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','OPERADOR')")
    @Operation(summary = "Envia um anexo (NOTA_FISCAL, COMPROVANTE_PAGAMENTO ou OUTROS)")
    public ResponseEntity<OrderAttachmentDTO> upload(
            @PathVariable Long orderId,
            @RequestParam("type") AttachmentType type,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserDetails userDetails) {
        OrderAttachment saved = service.upload(orderId, type, file, userDetails.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(OrderAttachmentDTO.fromEntity(saved));
    }

    @GetMapping
    @Operation(summary = "Lista metadados dos anexos do pedido")
    public ResponseEntity<List<OrderAttachmentDTO>> list(@PathVariable Long orderId) {
        List<OrderAttachmentDTO> list = service.listByOrder(orderId).stream()
                .map(OrderAttachmentDTO::fromEntity)
                .collect(Collectors.toList());
        return ResponseEntity.ok(list);
    }

    @GetMapping("/{attachmentId}/download")
    @Operation(summary = "Faz download do anexo (stream binario)")
    public ResponseEntity<Resource> download(@PathVariable Long orderId,
                                             @PathVariable Long attachmentId) {
        OrderAttachment att = service.findById(attachmentId);
        if (!att.getOrder().getId().equals(orderId)) {
            return ResponseEntity.notFound().build();
        }
        Resource resource = service.load(att);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(att.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + att.getFileName() + "\"")
                .body(resource);
    }

    @DeleteMapping("/{attachmentId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Remove um anexo (somente ADMIN)")
    public ResponseEntity<Void> delete(@PathVariable Long orderId,
                                       @PathVariable Long attachmentId) {
        OrderAttachment att = service.findById(attachmentId);
        if (!att.getOrder().getId().equals(orderId)) {
            return ResponseEntity.notFound().build();
        }
        service.delete(attachmentId);
        return ResponseEntity.noContent().build();
    }
}
