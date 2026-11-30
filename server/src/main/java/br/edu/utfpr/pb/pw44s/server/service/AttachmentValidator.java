package br.edu.utfpr.pb.pw44s.server.service;

import br.edu.utfpr.pb.pw44s.server.config.AttachmentProperties;
import br.edu.utfpr.pb.pw44s.server.model.AttachmentType;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * Validacao de anexos: tipo MIME e tamanho (RNF04).
 *
 * Regra adicional (RF07/RF08): quando o tipo logico for NOTA_FISCAL, o
 * content-type do arquivo DEVE ser exatamente application/pdf.
 */
@Component
public class AttachmentValidator {

    private static final String PDF = "application/pdf";

    private final AttachmentProperties properties;

    public AttachmentValidator(AttachmentProperties properties) {
        this.properties = properties;
    }

    public void validate(MultipartFile file, AttachmentType type) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Arquivo vazio.");
        }
        long size = file.getSize();
        if (size > properties.getMaxFileSizeBytes()) {
            throw new IllegalStateException(
                    "Arquivo excede o tamanho maximo de "
                            + (properties.getMaxFileSizeBytes() / 1024 / 1024) + " MB.");
        }
        String contentType = file.getContentType() != null ? file.getContentType() : "";
        if (!properties.getAllowedContentTypes().contains(contentType)) {
            throw new IllegalStateException(
                    "Tipo de arquivo nao permitido. Aceitos: "
                            + String.join(", ", properties.getAllowedContentTypes()));
        }
        if (type == AttachmentType.NOTA_FISCAL && !PDF.equals(contentType)) {
            throw new IllegalStateException("Nota fiscal deve ser um arquivo PDF.");
        }
    }
}
