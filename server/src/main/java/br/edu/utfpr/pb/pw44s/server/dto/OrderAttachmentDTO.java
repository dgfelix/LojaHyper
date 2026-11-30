package br.edu.utfpr.pb.pw44s.server.dto;

import br.edu.utfpr.pb.pw44s.server.model.AttachmentType;
import br.edu.utfpr.pb.pw44s.server.model.OrderAttachment;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderAttachmentDTO {

    private Long id;
    private Long orderId;
    private AttachmentType type;
    private String fileName;
    private String contentType;
    private long sizeBytes;
    private String uploadedByUsername;
    private LocalDateTime uploadedAt;

    public static OrderAttachmentDTO fromEntity(OrderAttachment a) {
        return OrderAttachmentDTO.builder()
                .id(a.getId())
                .orderId(a.getOrder() != null ? a.getOrder().getId() : null)
                .type(a.getType())
                .fileName(a.getFileName())
                .contentType(a.getContentType())
                .sizeBytes(a.getSizeBytes())
                .uploadedByUsername(a.getUploadedBy() != null ? a.getUploadedBy().getUsername() : null)
                .uploadedAt(a.getUploadedAt())
                .build();
    }
}
