# Parte 3 — Execução

Entrega de 4 requisitos: **RF10 (Histórico) → RF08+RNF04 (Anexos + MIME) → fecha
RF07 (regra NF) → RF09 (E-mail via Mailpit)**.

Todos validados via cURL e Mailpit UI com o backend rodando.

---

## 📘 RF10 — Histórico de alterações de status

### O que foi feito

**Migration V7** (`V7__order_status_history.sql`): tabela `tb_order_status_history`
com `order_id`, `previous_status`, `new_status`, `changed_by_id`, `changed_at`,
`observacao`. Índice em `order_id`.

**Backend**
- Entidade `model/OrderStatusHistory` com `@ManyToOne` para `Order` e `User`
  (changedBy), enums de status via `@Enumerated(STRING)`.
- `OrderStatusHistoryRepository` com `findByOrderIdOrderByChangedAtDesc`.
- DTO `OrderStatusHistoryDTO` expondo `orderId`, `previousStatus`, `newStatus`,
  `changedByUsername`, `changedByDisplayName`, `changedAt`, `observacao`.
- `OrderServiceImpl.updateStatus` agora, **antes de publicar o evento**,
  carrega o `User` que fez a alteração e grava um `OrderStatusHistory`.
- `OrderController` ganhou `GET /orders/{id}/history`:
  - Acessível ao dono do pedido ou a usuários com `ROLE_ADMIN`/`OPERADOR`/`VISUALIZADOR`.
  - Devolve lista ordenada por `changed_at DESC`.

### Como testar

```bash
ADMIN_TOKEN=$(curl -s -X POST http://localhost:8080/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"123"}' | grep -oE '"token":"[^"]+' | cut -d'"' -f4)

# Supondo pedido id=1 existente
curl -X PATCH http://localhost:8080/admin/orders/1/status \
  -H "Authorization: Bearer $ADMIN_TOKEN" -H "Content-Type: application/json" \
  -d '{"status":"PAGO","observacao":"Confirmado via PIX"}'

curl -X PATCH http://localhost:8080/admin/orders/1/status \
  -H "Authorization: Bearer $ADMIN_TOKEN" -H "Content-Type: application/json" \
  -d '{"status":"EM_SEPARACAO","observacao":"No CD"}'

curl -s http://localhost:8080/orders/1/history \
  -H "Authorization: Bearer $ADMIN_TOKEN"
# [
#   { "previousStatus":"PAGO","newStatus":"EM_SEPARACAO","changedByUsername":"admin",
#     "changedByDisplayName":"Administrador","changedAt":"...","observacao":"No CD" },
#   { "previousStatus":"AGUARDANDO_PAGAMENTO","newStatus":"PAGO",
#     "changedByUsername":"admin","observacao":"Confirmado via PIX" }
# ]
```

---

## 📘 RF08 + RNF04 — Upload de anexos com validação MIME

### O que foi feito

**Migration V8** (`V8__order_attachment.sql`): tabela `tb_order_attachment` com
`order_id`, `type`, `file_name`, `content_type`, `size_bytes`, `storage_key`,
`uploaded_by_id`, `uploaded_at`. Índices em `order_id` e `(order_id, type)`.

**Backend**
- Enum `AttachmentType { NOTA_FISCAL, COMPROVANTE_PAGAMENTO, OUTROS }`.
- Entidade `OrderAttachment` + DTO `OrderAttachmentDTO`.
- `OrderAttachmentRepository` com `findByOrderIdOrderByUploadedAtDesc` e
  `existsByOrderIdAndTypeAndContentType` (este último usado pela regra NF).
- **Configuração** (`application.yml`):
  ```
  spring.servlet.multipart.max-file-size: 10MB
  spring.servlet.multipart.max-request-size: 15MB
  app.attachments.allowed-content-types: application/pdf,image/jpeg,image/png
  app.attachments.max-file-size-bytes: 10485760
  app.storage.base-path: ./storage
  ```
- `AttachmentProperties` (`@ConfigurationProperties("app.attachments")`) tipa
  o allowlist e limite.
- `AttachmentValidator` (RNF04):
  - Rejeita arquivo vazio, acima do limite, com MIME fora do allowlist.
  - **Regra extra:** quando `type == NOTA_FISCAL`, exige `application/pdf`.
- `StorageService` (interface) + `LocalStorageService`:
  - Base-path configurável, cria `storage/orders/{id}/` sob demanda.
  - Nome final = `UUID-filename-sanitizado`.
  - Carrega via `UrlResource` (protegido contra path traversal).
  - `delete` silencioso para chaves inexistentes.
- `OrderAttachmentService` orquestra: valida → salva arquivo → persiste
  metadados. Também expõe `listByOrder`, `findById`, `load`, `delete`.
- `OrderAttachmentController` em `/orders/{orderId}/attachments`:
  | Endpoint | Role | Descrição |
  |---|---|---|
  | `POST ?type=&file=` (multipart) | ADMIN, OPERADOR | 201 com metadados |
  | `GET` | qualquer autenticado | Lista DTOs ordenada desc |
  | `GET /{id}/download` | qualquer autenticado | Stream binário + Content-Disposition |
  | `DELETE /{id}` | ADMIN | 204 |

- `storage/` adicionado ao `.gitignore`.

### Como testar

```bash
# PDF mínimo (325 bytes) em /tmp/fake-nf.pdf — veja abaixo como gerar
# JPEG falso (6 bytes) em /tmp/fake-img.jpg

# 1) NOTA_FISCAL JPEG → 400
curl -X POST "http://localhost:8080/orders/1/attachments?type=NOTA_FISCAL" \
  -H "Authorization: Bearer $ADMIN_TOKEN" -F "file=@/tmp/fake-img.jpg"
# {"status":400,"message":"Nota fiscal deve ser um arquivo PDF.", ...}

# 2) NOTA_FISCAL PDF → 201
curl -X POST "http://localhost:8080/orders/1/attachments?type=NOTA_FISCAL" \
  -H "Authorization: Bearer $ADMIN_TOKEN" -F "file=@/tmp/fake-nf.pdf"
# { id, orderId, type:"NOTA_FISCAL", fileName, contentType:"application/pdf", sizeBytes, ... }

# 3) OUTROS JPEG → 201
curl -X POST "http://localhost:8080/orders/1/attachments?type=OUTROS" \
  -H "Authorization: Bearer $ADMIN_TOKEN" -F "file=@/tmp/fake-img.jpg"

# 4) Listagem
curl http://localhost:8080/orders/1/attachments -H "Authorization: Bearer $ADMIN_TOKEN"

# 5) Download byte-a-byte idêntico
curl http://localhost:8080/orders/1/attachments/1/download \
  -H "Authorization: Bearer $ADMIN_TOKEN" -o /tmp/downloaded.pdf
diff -q /tmp/fake-nf.pdf /tmp/downloaded.pdf  # devem ser idênticos
```

Gerar PDF e JPEG falsos para teste:
```bash
cat > /tmp/fake-nf.pdf <<'EOF'
%PDF-1.4
1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj
2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj
3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] >> endobj
xref
0 4
0000000000 65535 f
0000000009 00000 n
0000000056 00000 n
0000000104 00000 n
trailer << /Size 4 /Root 1 0 R >>
startxref
160
%%EOF
EOF
printf '\xff\xd8\xff\xd9\x00\x00' > /tmp/fake-img.jpg
```

---

## 📘 RF07 (fecha) — Nota fiscal obrigatória na transição `EM_TRANSPORTE`

### O que foi feito

Em `OrderServiceImpl.updateStatus`, logo após validar a transição pelo mapa
`OrderStatusTransition`, quando `newStatus == EM_TRANSPORTE`:

```java
boolean hasNf = attachmentRepository
        .existsByOrderIdAndTypeAndContentType(orderId, AttachmentType.NOTA_FISCAL, "application/pdf");
if (!hasNf) {
    throw new IllegalStateException(
        "Anexe a nota fiscal (.pdf) antes de enviar o pedido para transporte.");
}
```

A exceção cai no `ExceptionHandlerAdvice.handlerIllegalState` → 400 com mensagem
do serviço.

### Como testar

```bash
# Pedido id=1 em EM_SEPARACAO, sem anexo NOTA_FISCAL
curl -X PATCH http://localhost:8080/admin/orders/1/status \
  -H "Authorization: Bearer $ADMIN_TOKEN" -H "Content-Type: application/json" \
  -d '{"status":"EM_TRANSPORTE"}'
# {"status":400,"message":"Anexe a nota fiscal (.pdf) antes de enviar o pedido para transporte.", ...}

# Anexa NF PDF
curl -X POST "http://localhost:8080/orders/1/attachments?type=NOTA_FISCAL" \
  -H "Authorization: Bearer $ADMIN_TOKEN" -F "file=@/tmp/fake-nf.pdf"

# Tenta de novo
curl -X PATCH http://localhost:8080/admin/orders/1/status \
  -H "Authorization: Bearer $ADMIN_TOKEN" -H "Content-Type: application/json" \
  -d '{"status":"EM_TRANSPORTE","codigoRastreio":"BR999"}'
# {"id":1,"status":"EM_TRANSPORTE","codigoRastreio":"BR999"}  200
```

---

## 📘 RF09 — E-mail por mudança de status (Mailpit + Thymeleaf)

### O que foi feito

**Dependências novas no `pom.xml`:**
- `spring-boot-starter-mail`
- `spring-boot-starter-thymeleaf`

**`application.yml`:**
```
spring:
  mail:
    host: localhost
    port: 1025
    properties:
      mail:
        smtp:
          auth: false
          starttls:
            enable: false
  thymeleaf:
    prefix: classpath:/templates/
app:
  mail:
    from: noreply@trabalho-hyper.local
    enabled: true
```

**Mailpit em Docker** (`docker-compose.dev.yml` na raiz do projeto):
```yaml
services:
  mailpit:
    image: axllent/mailpit:latest
    ports:
      - "1025:1025"   # SMTP
      - "8025:8025"   # UI
    environment:
      MP_MAX_MESSAGES: 500
      MP_SMTP_AUTH_ACCEPT_ANY: 1
      MP_SMTP_AUTH_ALLOW_INSECURE: 1
```

**Template Thymeleaf** `src/main/resources/templates/email/order-status-changed.html`
- Layout escuro no cabeçalho + corpo claro.
- Tabela com `Status anterior`, `Novo status`, `Codigo de rastreio` (condicional)
  e `Observacao` (condicional).
- Variáveis: `clienteNome`, `pedidoId`, `statusAnterior`, `statusNovo`,
  `codigoRastreio`, `observacao`.

**`EmailService.sendOrderStatusChanged`** com `@Async`:
- Verifica `app.mail.enabled` e e-mail do destinatário.
- Renderiza template via `TemplateEngine` + `Context`.
- Envia `MimeMessage` HTML via `JavaMailSender` + `MimeMessageHelper`.
- Logs: `[RF09] E-mail enviado to=... pedido=... status=...` em caso de sucesso,
  `[RF09] Falha ao enviar ...` em caso de erro (nunca propaga exceção para a request).

**Listener desacoplado** (`OrderStatusChangedEventListener`):
- `@TransactionalEventListener(phase = AFTER_COMMIT)` — só dispara após a
  transação de `updateStatus` commitar, evitando enviar e-mail de uma
  mudança que acabou revertida.
- `@Async` — o envio ocorre em thread separada, sem bloquear a resposta HTTP.

**`ServerApplication` recebeu `@EnableAsync`** para habilitar as execuções assíncronas.

### Como testar

Terminal 1 — Mailpit (precisa de Docker Desktop rodando):
```powershell
cd C:\Users\Douglas\Documents\UFF\WebAvançado\Trabalho_Hyper
docker compose -f docker-compose.dev.yml up -d
# Mailpit UI em http://localhost:8025
```

Terminal 2 — Backend:
```powershell
cd C:\Users\Douglas\Documents\UFF\WebAvançado\Trabalho_Hyper\server
.\mvnw.cmd spring-boot:run
```

Terminal 3 — provoque uma mudança de status:
```bash
ADMIN_TOKEN=$(curl -s -X POST http://localhost:8080/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"123"}' | grep -oE '"token":"[^"]+' | cut -d'"' -f4)

# Supondo pedido id=1 em AGUARDANDO_PAGAMENTO
curl -X PATCH http://localhost:8080/admin/orders/1/status \
  -H "Authorization: Bearer $ADMIN_TOKEN" -H "Content-Type: application/json" \
  -d '{"status":"PAGO","observacao":"Confirmado via PIX"}'
```

Abra `http://localhost:8025` — o e-mail aparece com subject
`Pedido #1 - PAGO`, de `noreply@trabalho-hyper.local` para o e-mail do dono do
pedido (ex.: `admin@trabalho-hyper.local`). Clique para ver o corpo HTML
renderizado.

Verificação via API do Mailpit:
```bash
curl -s http://localhost:8025/api/v1/messages | head -c 600
```

---

## 🚀 Passo a passo para executar e testar a Parte 3

### Pré-requisitos
- JDK 24
- Node.js
- Docker Desktop (apenas para o Mailpit do RF09)

### Terminal 1 — Mailpit

```powershell
cd C:\Users\Douglas\Documents\UFF\WebAvançado\Trabalho_Hyper
docker compose -f docker-compose.dev.yml up -d
# UI: http://localhost:8025
```

### Terminal 2 — Backend

```powershell
cd C:\Users\Douglas\Documents\UFF\WebAvançado\Trabalho_Hyper\server
.\mvnw.cmd spring-boot:run
```

Aguarde: `Successfully applied 8 migrations` e `Started ServerApplication`.

### Terminal 3 — Frontend (quando necessário)

```powershell
cd C:\Users\Douglas\Documents\UFF\WebAvançado\Trabalho_Hyper\client
npm run dev
```

### Checklist (cumulativo Partes 1–3)

| # | Teste | Como | Esperado |
|---|---|---|---|
| 1 | Flyway V7 + V8 aplicadas | log do backend | "Successfully applied 8 migrations" |
| 2 | `/orders/{id}/history` vazio inicialmente | GET | `[]` |
| 3 | 3 transições com `observacao` | 3 PATCHs | `history` tem 3 entradas desc |
| 4 | Upload NOTA_FISCAL JPEG | POST multipart | 400 "Nota fiscal deve ser PDF" |
| 5 | Upload NOTA_FISCAL PDF | POST multipart | 201 + DTO |
| 6 | Upload OUTROS JPEG | POST multipart | 201 + DTO |
| 7 | Lista anexos | GET | lista desc |
| 8 | Download byte-a-byte idêntico | GET + diff | arquivos idênticos |
| 9 | EM_TRANSPORTE sem NF | PATCH status | 400 "Anexe a nota fiscal" |
| 10 | EM_TRANSPORTE com NF PDF | PATCH status | 200 |
| 11 | E-mail aparece no Mailpit | abrir UI em :8025 | 1 mensagem com HTML renderizado |

### URLs úteis

- Backend: `http://localhost:8080`
- Frontend: `http://localhost:5173`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- H2 Console: `http://localhost:8080/h2-console` (jdbc:h2:mem:pw44s-dev)
- Mailpit UI: `http://localhost:8025`

### Credenciais (seed da Parte 1)

| Usuário | Senha | Perfil | E-mail (seed) |
|---|---|---|---|
| admin | 123 | ROLE_ADMIN | admin@trabalho-hyper.local |
| test | 123 | ROLE_OPERADOR | operador@trabalho-hyper.local |
| test1 | 123 | ROLE_VISUALIZADOR | visualizador@trabalho-hyper.local |

> O e-mail de status é enviado para o endereço do **dono do pedido**. Como os
> pedidos de teste foram criados com `admin`, os e-mails chegam para
> `admin@trabalho-hyper.local` no Mailpit.

---

## 📁 Arquivos criados/modificados na Parte 3

### Novos
- `db/migration/V7__order_status_history.sql`
- `db/migration/V8__order_attachment.sql`
- `model/OrderStatusHistory.java`
- `model/OrderAttachment.java`
- `model/AttachmentType.java`
- `repository/OrderStatusHistoryRepository.java`
- `repository/OrderAttachmentRepository.java`
- `dto/OrderStatusHistoryDTO.java`
- `dto/OrderAttachmentDTO.java`
- `config/AttachmentProperties.java`
- `service/StorageService.java` + `service/impl/LocalStorageService.java`
- `service/AttachmentValidator.java`
- `service/OrderAttachmentService.java`
- `service/EmailService.java`
- `service/event/OrderStatusChangedEventListener.java`
- `controller/OrderAttachmentController.java`
- `templates/email/order-status-changed.html`
- `docker-compose.dev.yml` (raiz do projeto)

### Modificados
- `pom.xml` (+ mail, + thymeleaf)
- `application.yml` (+ multipart, + mail, + thymeleaf, + app.mail/attachments/storage)
- `ServerApplication.java` (+ `@EnableAsync`)
- `service/impl/OrderServiceImpl.java` (grava histórico + regra NF + injeta
  `attachmentRepository` e `historyRepository`)
- `controller/OrderController.java` (+ `GET /orders/{id}/history`,
  `isOwnerOrPrivileged`)
- `server/.gitignore` (+ `storage/`, `logs/`)

---

## 🗺️ Próxima parte

**Parte 4 (final):** `RF04 (Dashboard)` → `RF05 (Listagem admin com filtros)` →
`RF06 (Detalhe completo do pedido)` → `RF11 (Logs com appender dedicado)`.
Com ela, todos os RF01–RF11 e RNF01–RNF05 obrigatórios estarão fechados.
