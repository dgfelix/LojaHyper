package br.edu.utfpr.pb.pw44s.server.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/** Propriedades de validacao de anexos (RNF04). */
@Configuration
@ConfigurationProperties(prefix = "app.attachments")
public class AttachmentProperties {

    /** Lista de content-types aceitos para anexos em geral. */
    private List<String> allowedContentTypes = List.of("application/pdf", "image/jpeg", "image/png");

    /** Tamanho maximo em bytes (10 MB). */
    private long maxFileSizeBytes = 10L * 1024 * 1024;

    public List<String> getAllowedContentTypes() {
        return allowedContentTypes;
    }

    public void setAllowedContentTypes(List<String> allowedContentTypes) {
        this.allowedContentTypes = allowedContentTypes;
    }

    public long getMaxFileSizeBytes() {
        return maxFileSizeBytes;
    }

    public void setMaxFileSizeBytes(long maxFileSizeBytes) {
        this.maxFileSizeBytes = maxFileSizeBytes;
    }
}
