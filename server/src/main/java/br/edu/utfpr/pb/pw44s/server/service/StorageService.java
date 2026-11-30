package br.edu.utfpr.pb.pw44s.server.service;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

/**
 * Abstracao de armazenamento de anexos (RF08).
 * Implementacao padrao usa filesystem local; permite futura troca por
 * MinIO/S3 sem alterar o controller (RNF07 opcional).
 */
public interface StorageService {

    /** Grava o arquivo e devolve uma chave opaca que identifica o anexo. */
    String store(MultipartFile file, Long orderId);

    /** Recupera o anexo como Resource para download/stream. */
    Resource load(String storageKey);

    /** Remove o anexo (falha silenciosa quando a chave nao existe). */
    void delete(String storageKey);
}
