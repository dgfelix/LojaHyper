package br.edu.utfpr.pb.pw44s.server.service.impl;

import br.edu.utfpr.pb.pw44s.server.service.StorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/** Implementacao de storage em filesystem local (RF08 - baseado na aula06). */
@Service
public class LocalStorageService implements StorageService {

    private static final Logger log = LoggerFactory.getLogger(LocalStorageService.class);

    private final Path basePath;

    public LocalStorageService(@Value("${app.storage.base-path:./storage}") String basePath) {
        this.basePath = Paths.get(basePath).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.basePath);
            log.info("[RF08] Storage base-path = {}", this.basePath);
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Nao foi possivel criar o diretorio de storage: " + this.basePath, e);
        }
    }

    @Override
    public String store(MultipartFile file, Long orderId) {
        try {
            Path orderDir = basePath.resolve("orders").resolve(orderId.toString());
            Files.createDirectories(orderDir);

            String safeName = sanitize(file.getOriginalFilename());
            String key = UUID.randomUUID() + "-" + safeName;
            Path target = orderDir.resolve(key);

            try (var in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
            // storageKey relativa ao basePath, para nao expor caminho absoluto.
            String relative = basePath.relativize(target).toString().replace('\\', '/');
            log.info("[RF08] Arquivo gravado: {} ({} bytes)", relative, file.getSize());
            return relative;
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao gravar o anexo.", e);
        }
    }

    @Override
    public Resource load(String storageKey) {
        try {
            Path file = basePath.resolve(storageKey).normalize();
            if (!file.startsWith(basePath)) {
                throw new IllegalStateException("Caminho invalido.");
            }
            Resource resource = new UrlResource(file.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new IllegalStateException("Arquivo indisponivel: " + storageKey);
            }
            return resource;
        } catch (MalformedURLException e) {
            throw new IllegalStateException("URL invalida para " + storageKey, e);
        }
    }

    @Override
    public void delete(String storageKey) {
        try {
            Path file = basePath.resolve(storageKey).normalize();
            if (file.startsWith(basePath)) {
                Files.deleteIfExists(file);
            }
        } catch (IOException e) {
            log.warn("[RF08] Falha ao remover {}: {}", storageKey, e.toString());
        }
    }

    private String sanitize(String original) {
        if (original == null || original.isBlank()) return "anexo";
        // remove path separators e caracteres estranhos; mantem letras, numeros, _ . -
        String base = Paths.get(original).getFileName().toString();
        return base.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
