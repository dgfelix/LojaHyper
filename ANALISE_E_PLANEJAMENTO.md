# Análise, Estrutura e Planejamento — Trabalho_Hyper

> Documento de referência com o estado atual do projeto, requisitos atendidos/pendentes,
> plano de desenvolvimento por requisito e mapeamento das aulas de referência.
>
> **Prazo de entrega com apresentação: 30/11/2026** (peso 0,70).
>
> **Progresso FINAL — 16/16 requisitos obrigatórios implementados:**
> - ✅ Parte 1 — RNF02, RNF01, RF02, RF01 (ver `PARTE1_EXECUCAO.md`)
> - ✅ Parte 2 — RF03, RNF03, RNF05, RF07 parcial (ver `PARTE2_EXECUCAO.md`)
> - ✅ Parte 3 — RF10, RF08+RNF04, fecha RF07 (regra NF), RF09 (ver `PARTE3_EXECUCAO.md`)
> - ✅ Parte 4 — RF04, RF05, RF06, RF11 (ver `PARTE4_EXECUCAO.md`)

---

## 1. Resumo do Projeto

**Natureza:** E-commerce simplificado desenvolvido como trabalho acadêmico da disciplina
**Programação Web (PW44S — UTFPR)**. A nova fase do trabalho exige transformar a aplicação
na **camada administrativa de um comércio eletrônico**, processando pedidos realizados por
clientes. Fullstack, com separação backend (Spring Boot) × frontend (React + Vite).

### Arquitetura geral

```
Trabalho_Hyper/
├── server/   -> API REST Java/Spring Boot (porta 8080)
└── client/   -> SPA React/TypeScript/Vite (porta 5173)
```

### Backend — `server/`

- **Stack:** Java 21, Spring Boot 3.4.4, JPA/Hibernate, Spring Security + JWT
  (Auth0 java-jwt), ModelMapper, Maven.
- **Banco:** H2 in-memory por padrão (perfil `dev`), com perfil `dev-postgres`
  também configurado. Schema recriado a cada boot + `import.sql`.
- **Pacote base:** `br.edu.utfpr.pb.pw44s.server`
- **Camadas:** `config/`, `controller/` (+ `CrudController` genérico),
  `service/` (interfaces + `impl/`), `repository/`, `model/`, `dto/`,
  `security/` (`WebSecurity`, filtros JWT), `error/` (`ApiError`,
  `ExceptionHandlerAdvice`), `shared/`.
- **Entidades:** `User`, `Address`, `Category`, `Product`, `Order`, `ItensOrder`,
  `FormaPgto`.
- **Testes:** `ServerApplicationTests`, `UserControllerTest`.

### Frontend — `client/`

- **Stack:** React 19, TypeScript 5.8, Vite 7, PrimeReact 10 (lara-dark-blue) +
  PrimeFlex + PrimeIcons, React Router 7, React Hook Form, Axios.
- **Páginas:** `home`, `login`, `register`, `product-list/detail/form`,
  `category-list/form`, `cart`, `payment`, `orders`.
- **Infra:** `AuthContext`, `CartContext`, `RequireAuth`, `services/` por recurso,
  `lib/axios.ts`, `lib/product-image.ts`.

### Autenticação & rotas atuais

- `POST /login` → JWT; enviado em `Authorization: Bearer <token>`.
- **Públicas:** listagens de produtos/categorias, login, registro.
- **Protegidas:** `/payment`, `/orders`.

### Execução local

- **Backend:** `cd server && mvn spring-boot:run` — `http://localhost:8080` (H2
  Console em `/h2-console`).
- **Frontend:** `cd client && npm install && npm run dev` — `http://localhost:5173`.

---

## 2. Perfis de usuário e Ciclo de vida do pedido (regras oficiais)

### 2.1 Perfis

| Perfil | Permissões |
|---|---|
| `ADMIN` | Acesso total: gerencia usuários (ativar, desativar, atribuir perfil), pedidos, anexos e auditoria. |
| `OPERADOR` | Dashboard, lista pedidos, altera status e anexa documentos. |
| `VISUALIZADOR` | Somente leitura: dashboard, pedidos e anexos. |
| *(novo usuário)* | Nenhuma permissão — **inativo** até ser ativado por um `ADMIN`. |

### 2.2 Ciclo de vida do pedido

Situações: `AGUARDANDO_PAGAMENTO`, `PAGO`, `EM_SEPARACAO`, `EM_TRANSPORTE`,
`ENTREGUE`, `CANCELADO`. Transições permitidas (validadas no backend):

```
[*] → AGUARDANDO_PAGAMENTO
AGUARDANDO_PAGAMENTO → PAGO
AGUARDANDO_PAGAMENTO → CANCELADO
PAGO → EM_SEPARACAO
PAGO → CANCELADO
EM_SEPARACAO → EM_TRANSPORTE      ⚠ exige nota fiscal em PDF anexada ao pedido
EM_TRANSPORTE → ENTREGUE
ENTREGUE → [*]
CANCELADO → [*]
```

- `CANCELADO` e `ENTREGUE` são estados **finais**.
- **Regra de negócio obrigatória:** a transição `EM_SEPARACAO → EM_TRANSPORTE`
  **só pode ser executada se existir ao menos um anexo do tipo `NOTA_FISCAL` em
  PDF** vinculado ao pedido. O backend deve rejeitar a mudança de status quando
  essa condição não for atendida (RF07 ↔ RF08 ↔ RNF04).

---

## 3. Estrutura detalhada

### Backend — árvore de pastas

```
server/
├── mvnw, mvnw.cmd, pom.xml
└── src/
    ├── main/
    │   ├── java/br/edu/utfpr/pb/pw44s/server/
    │   │   ├── ServerApplication.java
    │   │   ├── config/WebConfig.java
    │   │   ├── controller/
    │   │   │   ├── AddressController.java, CategoryController.java,
    │   │   │   ├── CrudController.java, FormaPgtoController.java,
    │   │   │   ├── OrderController.java, ProductController.java,
    │   │   │   └── UserController.java
    │   │   ├── dto/
    │   │   │   ├── AddressDTO.java, CategoryDTO.java, FormaPgtoDTO.java,
    │   │   │   ├── ItensOrderDTO.java, OrderDTO.java, ProductDTO.java,
    │   │   │   ├── UserDTO.java, UserResponseDTO.java
    │   │   ├── error/{ApiError, ErrorHandler, ExceptionHandlerAdvice}.java
    │   │   ├── model/{Address, Category, FormaPgto, ItensOrder, Order,
    │   │   │         Product, User}.java
    │   │   ├── repository/{Address, Category, FormaPgto, ItensOrder, Order,
    │   │   │              Product, User}Repository.java
    │   │   ├── security/
    │   │   │   ├── EntryPointUnauthorizedHandler, JWTAuthenticationFilter,
    │   │   │   ├── JWTAuthorizationFilter, SecurityConstants, WebSecurity
    │   │   │   └── dto/{AuthenticationResponse, AuthorityResponseDTO,
    │   │   │           UserResponseDTO}.java
    │   │   ├── service/
    │   │   │   ├── AuthService.java, UserService.java, I*Service.java
    │   │   │   └── impl/{Address, Category, Crud, FormaPgto, Order,
    │   │   │            Product}ServiceImpl.java
    │   │   └── shared/GenericResponse.java
    │   └── resources/
    │       ├── ValidationMessages[_pt_BR].properties,
    │       ├── application.yml, import.sql, import_old.sql
    └── test/java/.../server/
        ├── ServerApplicationTests.java
        └── UserControllerTest.java
```

### Frontend — árvore de pastas

```
client/
├── eslint.config.js, index.html, package*.json, tsconfig*.json, vite.config.ts
├── public/
└── src/
    ├── App.css, App.tsx, main.tsx, index.css, vite-env.d.ts
    ├── assets/, imagens/
    ├── commons/types.ts
    ├── components/{banner-grid, carrosel-produtos, layout, require-auth, top-menu}/
    ├── context/{AuthContext.tsx, CartContext.tsx, hooks/{use-auth, use-cart}.ts}
    ├── lib/{axios.ts, product-image.ts}
    ├── pages/{cart, category-form, category-list, home, login, orders,
    │          payment, product-detail, product-form, product-list, register}/
    ├── routes/app-routes/index.tsx
    └── services/{address, auth, category, formas-pgto, order, product}-service.ts
```

---

## 4. Status dos Requisitos

> Atualizado após a conclusão das Partes 1 e 2. Detalhes em
> `PARTE1_EXECUCAO.md` e `PARTE2_EXECUCAO.md`.

### 4.1 Requisitos Funcionais — Obrigatórios

| Código | Requisito | Status | Observação-chave |
|---|---|---|---|
| **RF01** | Autocadastro (inativo até ativação). | ✅ Concluído (Parte 1) | Campos `active`/`activationToken`/`activationTokenExpiresAt` em `User`. `POST /users` cria inativo. `GET /users/activate?token=...` ativa. Login bloqueado com 403 enquanto inativo. UI de cadastro com e-mail + aviso. |
| **RF02** | Login/logout com controle por perfil. | ✅ Concluído (Parte 1) | Enum `Role { ROLE_ADMIN, ROLE_OPERADOR, ROLE_VISUALIZADOR }`. `User` com `Set<Role> roles` via `@ElementCollection`. JWT carrega claim `roles`. `@EnableMethodSecurity`. `AuthContext.hasRole()` e `RequireAuth roles=[...]` no frontend. |
| **RF03** | Gerenciamento de usuários pelo `ADMIN`. | ✅ Concluído (Parte 2) | `AdminUserController` em `/admin/users` com `GET` paginado + filtros, `PATCH /active`, `PATCH /roles`. Regra "último admin" protege o sistema. Tela `/admin/users` com `DataTable` lazy + `Dialog` de edição. |
| **RF04** | Dashboard (totalizadores + gráfico 12 meses). | ❌ Inexistente (Parte 4) | Depende de `status` do pedido (já disponível). |
| **RF05** | Listagem de pedidos com paginação e filtros. | ❌ Inexistente (Parte 4) | Falta tela admin com filtros status/cliente/período. Paginação do servidor já disponível. |
| **RF06** | Detalhe do pedido (itens, cliente, valores, anexos, histórico). | ⚠️ Parcial (Parte 4) | Itens/cliente/valores OK. Faltam anexos (Parte 3) e histórico (Parte 3). Tela unificada vem na Parte 4. |
| **RF07** | Alteração de status respeitando o ciclo de vida. | ⚠️ Parcial (Parte 2) | Enum `OrderStatus`, `OrderStatusTransition`, `PATCH /admin/orders/{id}/status`, evento `OrderStatusChangedEvent` publicado. **Falta regra** `EM_SEPARACAO → EM_TRANSPORTE` exigir anexo PDF de nota fiscal → fecha na Parte 3 após RF08. |
| **RF08** | Upload de anexos (visualização e download). | ❌ Inexistente (Parte 3) | — |
| **RF09** | E-mail ao cliente a cada alteração de status. | ❌ Inexistente (Parte 3) | Infra pronta: evento já é publicado em `OrderService.updateStatus`. |
| **RF10** | Histórico de alterações de status. | ❌ Inexistente (Parte 3) | — |
| **RF11** | Log de operações e e-mails. | ⚠️ Parcial (Parte 4) | `UserService` e `OrderService` já logam via SLF4J prefixado (`[RF01]`, `[RF03]`, `[RF07]`). Falta `logback-spring.xml` com appender `audit.log` dedicado. |

### 4.2 Requisitos Funcionais — Opcionais (bônus, peso 10%)

| Código | Requisito | Status |
|---|---|---|
| **RF12** | E-mail com o documento anexado (ex.: nota fiscal). | ❌ Inexistente |
| **RF13** | E-mail ao usuário quando sua conta for ativada pelo `ADMIN`. | ❌ Inexistente |
| **RF14** | Recuperação de senha por e-mail. | ❌ Inexistente |
| **RF15** | Observação interna ao mudar status + código de rastreio. | ⚠️ Parcial (Parte 2) | **`codigoRastreio`** e **`observacao`** já aceitos no `PATCH /admin/orders/{id}/status`. Falta persistir `observacao` (vai com RF10 — entidade de histórico). |
| **RF16** | Exportação da listagem (CSV ou PDF). | ❌ Inexistente |
| **RF17** | Filtro de período + ticket médio + produtos mais vendidos + pedidos parados > X dias. | ❌ Inexistente |
| **RF18** | Tela de consulta da auditoria (`ADMIN`). | ❌ Inexistente |

### 4.3 Requisitos Não Funcionais — Obrigatórios

| Código | Requisito | Status | Observação-chave |
|---|---|---|---|
| **RNF01** | OpenAPI 3.x (Swagger UI). | ✅ Concluído (Parte 1) | `springdoc-openapi 2.8.3`, `OpenApiConfig` com bearer JWT, `/swagger-ui.html` liberado. |
| **RNF02** | Versionamento do banco (Flyway/Liquibase). | ✅ Concluído (Parte 1) | `flyway-core` + migrations V1–V6. `import.sql` desativado. `ddl-auto: none`. |
| **RNF03** | Bean Validation + `@ControllerAdvice` global. | ✅ Concluído (Parte 2) | 13 handlers (`EntityNotFound`, `ConstraintViolation`, `MaxUploadSize`, `DataIntegrity`, fallback, etc.). DTOs enriquecidos. `ApiError` com `timestamp`. |
| **RNF04** | Validação de anexos (MIME + tamanho). | ❌ Inexistente (Parte 3) | Casado com RF08. |
| **RNF05** | Paginação e ordenação no servidor. | ✅ Concluído (Parte 2) | `OrderRepository` com `JpaSpecificationExecutor`, `/orders/page` paginado, `/admin/users` paginado nativo. Frontend consome com `Paginator`. |

### 4.4 Requisitos Não Funcionais — Opcionais (bônus)

| Código | Requisito | Status |
|---|---|---|
| **RNF06** | Refresh token + bloqueio após várias falhas de login. | ❌ Inexistente |
| **RNF07** | Download via URL temporária (presigned URL MinIO/S3). | ❌ Inexistente |
| **RNF08** | Auditoria com Hibernate Envers ou tabela própria. | ❌ Inexistente |
| **RNF09** | Testes unitários + integração (JUnit + Testcontainers). | ⚠️ Parcial | Existem 2 arquivos de teste, mas sem Testcontainers. |

---

## 5. Mapeamento das aulas de referência

| Aula | Conteúdo | Requisitos a que atende |
|---|---|---|
| **aula01** | OpenAPI 3.0 (Swagger UI) + **Flyway**. | **RNF01, RNF02** (diretos). |
| **aula02** | Spring Security com permissões de usuário (backend). | **RF02, RF03**. |
| **aula03** | React Context API + rotas por *role* (frontend). | **RF02, RF03**. |
| **aula04** | Login com Google — ID Token validado no server. | **RF02** (opcional). |
| **aula05** | Login com Google — OAuth2 Authorization Code no server. | **RF02** (opcional, mais robusto). |
| **aula06** | Upload de arquivos (BLOB no BD + sistema de arquivos). | **RF08, RNF04**. |
| **aula07** | Upload em RustFS (storage S3-compatível). | **RF08, RNF04, RNF07**. |
| **aula08** | Spring Boot Admin + Actuator + logs JSON ELK/Filebeat. | **RF11**. |
| **aula09** | OpenTelemetry → Grafana LGTM. | **RF11** avançado (bônus). |
| **aula10** | Spring AI (OpenAI, DeepSeek, Ollama). | Bônus / apresentação. |
| **aula11** | Docker/Docker Compose + Jenkins. | Entregável obrigatório (docker-compose). |
| **aula12** | PyScript + Pyodide. | Não se aplica. |

---

## 6. Planejamento por Requisito

> **Nenhuma alteração foi executada** — este documento é apenas o roteiro.

### RF01 — Autocadastro com ativação
**Referência:** padrão Spring (não há aula específica).

**O que falta:** flag `active`, token de ativação, endpoint de confirmação.

**Plano:**
1. Em `model/User.java`: adicionar `active` (default `false`), `email`,
   `activationToken`, `activationTokenExpiresAt`. `isEnabled()` → `this.active`.
2. `UserService.save`: gerar token UUID + validade (ex.: 24h), persistir inativo.
3. Disparar e-mail de ativação (depende de RF09). Enquanto RF09 não estiver pronto,
   logar o token para teste manual.
4. Endpoint público `GET /users/activate?token=...` → `UserService.activate`.
5. `JWTAuthenticationFilter`: rejeitar login com `active=false` (mensagem clara).
6. `ExceptionHandlerAdvice`: handler para `DisabledException` → 403.
7. Atualizar migration/seed para que usuários seed fiquem `active=true`.

---

### RF02 — Autenticação com perfis (roles)
**Referência:** `aula02` (backend) + `aula03` (frontend). `aula04`/`aula05` = bônus Google.

**O que falta:** modelo de perfis, injeção de authorities reais, guards.

**Plano:**
1. Criar `enum Role { ROLE_ADMIN, ROLE_OPERADOR, ROLE_VISUALIZADOR }`.
2. Em `User`: `@ElementCollection(fetch = EAGER) @Enumerated(STRING) Set<Role> roles`.
   `getAuthorities()` → mapear `roles` para `SimpleGrantedAuthority`.
3. `UserService.save`: default sem roles (usuário fica sem permissão até ADMIN atribuir).
4. `WebSecurity`: habilitar `@EnableMethodSecurity`.
5. Filtros JWT: incluir `roles` como claim no token e reidratar na autorização.
6. Frontend: `AuthContext` persistir `authorities`; `RequireAuth` aceitar prop
   `roles` para filtrar rotas.
7. Logout stateless (frontend remove token). Refresh token / bloqueio por tentativas
   = **RNF06 (opcional)**.
8. Seed: usuário `admin` com `ROLE_ADMIN`.

---

### RF03 — Gerenciamento de usuários pelo ADMIN
**Referência:** `aula02`.

**O que falta:** endpoints administrativos protegidos por `ROLE_ADMIN`.

**Plano (depende de RF02):**
1. `AdminUserController` em `/admin/users`:
   - `GET /admin/users?page=&size=&search=&active=` paginado.
   - `PATCH /admin/users/{id}/active` body `{ "active": bool }`.
   - `PATCH /admin/users/{id}/roles` body `{ "roles": ["ROLE_OPERADOR"] }`.
2. `@PreAuthorize("hasRole('ADMIN')")` em todos.
3. DTO `AdminUserDTO` com id, displayName, username, email, active, roles.
4. `UserService.setActive(id, active)`, `setRoles(id, roles)` com regra defensiva
   (não remover o último ADMIN).
5. Frontend: tela `/admin/users` (PrimeReact `DataTable` + `Dialog` para editar
   perfil/ativar).

---

### RF04 — Dashboard (totalizadores + gráfico 12 meses)
**Referência:** sem aula específica (frontend usa `Chart` do PrimeReact).

**O que falta:** endpoints de agregação (dependem de RF07).

**Plano (depende de RF07):**
1. `DashboardController` em `/admin/dashboard` — perfis: ADMIN, OPERADOR, VISUALIZADOR.
2. Endpoints:
   - `GET /admin/dashboard/totals-by-status` → `[{ status, count }]`.
   - `GET /admin/dashboard/revenue-by-month?months=12` → `[{ year, month, total }]`.
3. Queries JPQL com `group by o.status` e `group by year/month(o.date)`.
4. Preencher meses sem vendas com zero no serviço.
5. Frontend (`client/src/pages/dashboard/`): página com `Card`s de totalizadores
   e `Chart` (bar/line) do PrimeReact.

---

### RF05 — Listagem de pedidos com paginação e filtros
**Referência:** Spring Data Pageable + JPA Specifications.

**O que falta:** paginação + filtros (status, cliente, período) no admin.

**Plano (depende de RF07):**
1. `GET /admin/orders` com `Pageable` → `Page<OrderSummaryDTO>`.
2. Parâmetros: `status`, `username|userId`, `dateFrom`, `dateTo`, `page`, `size`, `sort`.
3. Implementar com `JpaSpecificationExecutor<Order>` + `Specification<Order>`
   compondo os filtros opcionais.
4. `GET /orders` do próprio usuário também paginado.
5. Frontend: `DataTable` lazy (`lazy`, `rows`, `first`, `totalRecords`, `onPage`,
   `onSort`, `onFilter`).

---

### RF06 — Detalhe do pedido
**Referência:** composição do backend atual.

**O que falta:** anexos e histórico no payload.

**Plano (depende de RF08 e RF10):**
1. `OrderDTO` ganha `List<AttachmentDTO> attachments` + `List<OrderStatusHistoryDTO> history`.
2. `OrderController.findById` e `GET /admin/orders/{id}` devolvem tudo.
3. Frontend: criar `order-detail` (user) e `admin/order-detail` com abas
   (Itens / Anexos / Histórico, usando `TabView` do PrimeReact; histórico com `Timeline`).

---

### RF07 — Alteração de status com ciclo de vida
**Referência:** state machine implementada manualmente (ou com `spring-statemachine`).

**O que falta:** campo `status`, transições válidas, endpoint.

**Plano:**
1. `enum OrderStatus { AGUARDANDO_PAGAMENTO, PAGO, EM_SEPARACAO, EM_TRANSPORTE, ENTREGUE, CANCELADO }`.
2. Em `Order.java`: `@Enumerated(STRING) status`. `OrderServiceImpl.createOrder`
   inicializa `AGUARDANDO_PAGAMENTO`.
3. `OrderStatusTransition`: `Map<OrderStatus, Set<OrderStatus>>` com transições
   permitidas (ver §2.2). `CANCELADO` e `ENTREGUE` sem saída.
4. `OrderService.updateStatus(id, newStatus, user)`:
   - Valida transição; lança `IllegalStateException` com mensagem clara se inválida.
   - Persiste `OrderStatusHistory` (RF10).
   - Publica evento `OrderStatusChangedEvent` (Spring `ApplicationEventPublisher`);
     listeners enviam e-mail (RF09) e gravam auditoria (RF11).
5. **Regra de nota fiscal (obrigatória):** antes de permitir a transição
   `EM_SEPARACAO → EM_TRANSPORTE`, o serviço consulta
   `OrderAttachmentRepository.existsByOrderIdAndTypeAndContentType(id, NOTA_FISCAL, "application/pdf")`.
   Se não houver anexo, lança `IllegalStateException` com mensagem clara
   ("Anexe a nota fiscal (.pdf) antes de enviar para transporte."), devolvida ao
   cliente como 400.
6. Endpoint `PATCH /admin/orders/{id}/status` (ADMIN ou OPERADOR), body
   `{ "status": "EM_TRANSPORTE", "codigoRastreio": "opcional" }`.
7. Frontend: `Dropdown` de status no detalhe do pedido admin; quando o status
   escolhido for `EM_TRANSPORTE`, exibir aviso prévio se ainda não houver NF
   anexada.

---

### RF08 — Upload de anexos
**Referência:** `aula06` (filesystem — mais simples) ou `aula07` (RustFS/MinIO — bônus RNF07).

**Decisão sugerida:** começar com **filesystem** (aula06); se sobrar tempo, migrar
para RustFS/MinIO integrado ao `docker-compose.yml` da aula11.

**O que falta:** entidade, endpoint, storage, download, validação (RNF04).

**Plano (acoplado a RNF04):**
1. Enum `AttachmentType { NOTA_FISCAL, COMPROVANTE_PAGAMENTO, OUTROS }`.
2. Entidade `OrderAttachment { id, order, type, fileName, contentType, size,
   storageKey, uploadedBy, uploadedAt }`.
3. Abstração `interface StorageService { String store(MultipartFile); Resource load(String); void delete(String); }`.
4. Implementação inicial `LocalStorageService` em
   `storage/orders/{orderId}/{uuid}-{filename}`.
5. Endpoints em `OrderAttachmentController`:
   - `POST /orders/{id}/attachments?type=NOTA_FISCAL` (multipart; ADMIN ou OPERADOR).
   - `GET /orders/{id}/attachments` (metadados).
   - `GET /orders/{id}/attachments/{attId}/download` (stream + `Content-Disposition`).
   - `DELETE /orders/{id}/attachments/{attId}` (ADMIN).
6. `application.yml`: `spring.servlet.multipart.max-file-size=10MB`,
   `max-request-size=15MB`.
7. **Regra adicional (ligada a RF07):** quando `type=NOTA_FISCAL`, validar que
   `contentType` é exatamente `application/pdf` (os demais tipos aceitam PDF +
   JPEG + PNG).
8. Frontend: `FileUpload` do PrimeReact na aba Anexos do detalhe do pedido,
   com seletor do tipo do documento.

---

### RF09 — E-mail a cada mudança de status
**Referência:** Spring Mail + Mailpit/MailHog via Docker (base da aula11).

**O que falta:** `email` em `User`, Spring Mail, servidor SMTP de teste.

**Plano:**
1. Campo `email` em `User` (migration Flyway de RNF02). DTOs atualizados.
2. `pom.xml`: `spring-boot-starter-mail` + `spring-boot-starter-thymeleaf`
   (templates HTML).
3. `application.yml`: bloco `spring.mail` apontando para **Mailpit** em
   `localhost:1025` (sem auth) em dev.
4. `docker-compose.yml` (aula11) deve incluir serviço Mailpit (UI em `:8025`).
5. `EmailService.sendOrderStatusChanged(order, previous, newStatus)`:
   - Template `src/main/resources/templates/email/order-status-changed.html`.
   - `JavaMailSender` + `MimeMessageHelper`.
6. Listener `@EventListener` do `OrderStatusChangedEvent` (RF07), com `@Async`
   (`@EnableAsync` em `ServerApplication`) para não travar a request.
7. Log de envio: logger `audit.email` (RF11).

---

### RF10 — Histórico de alterações de status
**Referência:** composição ao redor de RF07.

**Plano:**
1. Entidade `OrderStatusHistory { id, order, previousStatus, newStatus, changedBy,
   changedAt }`.
2. `@OneToMany` em `Order` com `OrderBy changedAt DESC`.
3. `OrderService.updateStatus` grava antes de publicar o evento.
4. `GET /orders/{id}/history` para listar.
5. DTO `OrderStatusHistoryDTO`.
6. Frontend: aba "Histórico" com `Timeline` do PrimeReact.

---

### RF11 — Log de operações e e-mails
**Referência:** `aula08` (Spring Boot Admin + logs JSON ELK). Alternativa simples:
`logback-spring.xml` dedicado.

**Plano:**
1. Loggers nomeados:
   - `audit.order` em `OrderService` (criação, atualização, cancelamento).
   - `audit.email` em `EmailService` (sucesso, falha, retries).
   - `audit.auth` em filtros JWT (login ok/falha).
2. `logback-spring.xml` com appender `audit.log` (rolling por dia) separado
   do log da aplicação.
3. (Opcional) Entidade `AuditLog { id, actor, action, entityType, entityId,
   payloadJson, createdAt }` + `AuditService.record(...)` + `GET /admin/audit`
   paginado (= **RF18** opcional).
4. (Bônus avançado) `aula09` — OpenTelemetry/Grafana LGTM.

---

### RNF01 — OpenAPI 3.x + Swagger UI
**Referência:** `aula01`.

**Plano:**
1. `pom.xml`: `org.springdoc:springdoc-openapi-starter-webmvc-ui:2.6.0`
   (ou versão compatível com Spring Boot 3.4).
2. Liberar `/v3/api-docs/**` e `/swagger-ui/**` no `WebSecurity`.
3. `OpenApiConfig` com `@Bean OpenAPI`: título, versão, servidores, `SecurityScheme`
   do tipo `bearer JWT`.
4. Anotações `@Tag`/`@Operation`/`@ApiResponse` nos controllers principais.
5. Validar em `http://localhost:8080/swagger-ui.html`.

---

### RNF02 — Flyway
**Referência:** `aula01`.

**Plano:**
1. `pom.xml`: `org.flywaydb:flyway-core` + `flyway-database-postgresql`.
2. Trocar `ddl-auto` para `validate` (ou remover).
3. Migrations em `src/main/resources/db/migration/`:
   - `V1__initial_schema.sql` (DDL atual).
   - `V2__seed_catalog.sql` (categorias/produtos/formas de pagamento).
   - `V3__user_add_active_email_token.sql`.
   - `V4__user_roles.sql` (tabela `tb_user_roles`).
   - `V5__order_add_status.sql`.
   - `V6__order_status_history.sql`.
   - `V7__order_attachment.sql`.
   - `V8__audit_log.sql` (se adotar RF18).
4. Renomear `import.sql` → já há `import_old.sql`; manter só como referência.
5. Avaliar: dev em H2 continua, ou migrar dev para Postgres (via `docker-compose`
   da aula11)? Recomendação: Postgres em dev para alinhar com produção.

---

### RNF03 — Bean Validation + @ControllerAdvice completo
**Referência:** padrão Spring.

**Plano:**
1. Enriquecer DTOs:
   - `OrderDTO`: `@NotNull addressId`, `@NotEmpty @Valid List<ItensOrderDTO> itens`,
     `@NotBlank formaPgto`, `@PositiveOrZero desconto`.
   - `ItensOrderDTO`: `@NotNull productId`, `@Min(1) quantity`.
   - `User`/`UserDTO`: `@Email email`.
   - `AddressDTO`: campos obrigatórios conforme regra.
2. Expandir `ExceptionHandlerAdvice`:
   - `EntityNotFoundException` → 404.
   - `AccessDeniedException` → 403.
   - `AuthenticationException` / `DisabledException` → 401/403.
   - `ConstraintViolationException` → 400.
   - `MaxUploadSizeExceededException` → 413.
   - `DataIntegrityViolationException` → 409.
   - Fallback `Exception` → 500 com mensagem genérica + log do stack.
3. Padronizar `ApiError` com `timestamp` e, opcionalmente, `traceId`.

---

### RNF04 — Validação de anexos (MIME + tamanho)
**Referência:** `aula06`/`aula07`.

**Plano (parte de RF08, destacado):**
1. `app.attachments.allowed-content-types` e `app.attachments.max-file-size` em
   `application.yml`.
2. Classe `@ConfigurationProperties` tipando.
3. `AttachmentValidator.validate(MultipartFile)` chamado no início do upload:
   - Rejeita se `contentType` fora do whitelist (PDF, JPEG, PNG).
   - Rejeita se `size > maxFileSize`.
   - (Opcional) Apache Tika para checar magic bytes.
4. Alinhar com `spring.servlet.multipart.max-file-size`.

---

### RNF05 — Paginação e ordenação no servidor
**Referência:** Spring Data `Pageable`.

**Plano:**
1. Refatorar `OrderController.findAll` para aceitar `Pageable` nativo.
2. `GET /admin/orders` paginado (RF05).
3. `GET /admin/users` paginado (RF03).
4. Documentar paginação nas anotações OpenAPI (RNF01).
5. Frontend: todas as listagens com `DataTable` lazy.

---

## 7. Opcionais (bônus — peso 10%)

Priorizar conforme tempo após obrigatórios:

| Opcional | Referência | Observação |
|---|---|---|
| **RF13** — e-mail ao ativar conta | RF09 + listener de evento de ativação | Reaproveita infra do RF09. |
| **RF15** — observação + código de rastreio | Campo extra em `OrderStatusHistory` + `Order` | Pequeno escopo. |
| **RF17** — métricas extras no dashboard | Novas queries | Após RF04/RF07. |
| **RF18** — tela de auditoria | Reaproveita `AuditLog` do RF11 | Boa dupla com RF11. |
| **RF14** — recuperação de senha | Reutiliza token de ativação + e-mail | Moderado. |
| **RF16** — export CSV/PDF | OpenCSV ou iText/OpenPDF | Backend puro. |
| **RF12** — anexo no e-mail | Reusa RF08 + RF09 | 🚫 Se o anexo foco era nota fiscal, revisar. |
| **RNF06** — refresh token + bloqueio | Tabela de tokens + contador de falhas | Médio. |
| **RNF07** — presigned URL | `aula07` (RustFS/MinIO) | Alinha com aula07. |
| **RNF08** — Hibernate Envers | Dependência + `@Audited` nas entidades | Baixo esforço. |
| **RNF09** — testes com Testcontainers | Postgres container em testes | Requer Docker no CI. |
| **RF02 social** — login com Google | `aula04` ou `aula05` | Reforça RF02. |
| **RF11 observabilidade** | `aula09` (OpenTelemetry) | Avançado. |
| **IA** | `aula10` (Spring AI) | Fora da grade, impacta apresentação. |

---

## 8. Ordem recomendada de execução

```
1.  RNF02 + RNF01        → aula01 (Flyway + Swagger)
2.  RF02 backend         → aula02 (Spring Security + roles)
3.  RF02 frontend + RF03 → aula03 (Context API + rotas por role)
4.  RF01                 → autocadastro + ativação
5.  RNF03                → endurecer validações/handlers de erro
6.  RF07                 → status + state machine (com regra de nota fiscal PDF)
7.  RF10                 → histórico (acoplado ao RF07)
8.  RF08 + RNF04         → aula06 (filesystem) OU aula07 (RustFS)
9.  RF09                 → Spring Mail + Mailpit (base aula11)
10. RF11                 → aula08 (Spring Boot Admin + logs) ou logback-spring.xml
11. RF04                 → dashboard
12. RF05 + RNF05         → paginação/filtros admin
13. RF06                 → frontend final (abas itens/anexos/histórico)
14. aula11               → docker-compose.yml empacotando tudo
15. Opcionais            → RF13, RF15, RF17, RF18, etc.
```

---

## 9. Entregáveis exigidos pelo enunciado

- Repositório Git com histórico de commits (**OK** — histórico existente).
- `README.md` com instruções de execução (**parcial** — atualizar quando houver
  Mailpit, MinIO e perfis ADMIN/OPERADOR/VISUALIZADOR).
- **`docker-compose.yml`** com Postgres + MinIO (ou RustFS) + Mailpit/MailHog
  (aula11 serve de base) — **PENDENTE**.
- Migrations Flyway com dados de exemplo (usuários, produtos, pedidos) —
  **PENDENTE** (RNF02).
- Documentação Swagger UI acessível — **PENDENTE** (RNF01).

---

## 10. Regra de negócio: nota fiscal obrigatória

A transição `EM_SEPARACAO → EM_TRANSPORTE` só pode ocorrer se já existir um anexo
do tipo `NOTA_FISCAL` em PDF vinculado ao pedido. Essa regra aparece em três
pontos do enunciado oficial (`Requisitos.md` / `WebAvancado/README.md`):

- Linha ~91 — texto do projeto final: *"Ao atualizar um pedido para
  `EM_TRANSPORTE`, deverá ser anexada uma nota fiscal ao pedido, ou seja, deverá
  ser possível anexar um arquivo no formato .pdf."*
- Linha ~116 — diagrama Mermaid do ciclo de vida:
  `EM_SEPARACAO --> EM_TRANSPORTE: exige nota fiscal (.pdf)`.
- Linha ~123 — observação após o diagrama: *"A passagem para `EM_TRANSPORTE`
  exige a nota fiscal anexada (e, opcionalmente, o código de rastreio)."*

A regra não é um RF numerado isolado — é um cruzamento entre **RF07**
(ciclo de vida) e **RF08** (upload de anexos), com validação adicional em
**RNF04** (tipo MIME). Implementação resumida:

| Componente | Responsabilidade |
|---|---|
| `AttachmentType.NOTA_FISCAL` | Diferencia o anexo "nota fiscal" dos demais. |
| `OrderAttachmentService.upload` | Rejeita upload de `NOTA_FISCAL` que não seja `application/pdf`. |
| `OrderService.updateStatus` | Antes de aplicar a transição `EM_SEPARACAO → EM_TRANSPORTE`, consulta o repositório para confirmar a existência do anexo de nota fiscal em PDF; se não existir, lança erro 400. |
| Frontend | Dropdown de status exibe aviso quando o usuário tenta mudar para `EM_TRANSPORTE` sem nota fiscal anexada. |

---

## 11. Pontos a decidir antes de executar

- **Storage:** filesystem (aula06, simples) × MinIO/RustFS (aula07, atende RNF07)?
- **Dev DB:** continuar com H2 ou migrar para Postgres via Docker (aula11)?
- **Logs:** apenas `logback-spring.xml` (baixo esforço) × Spring Boot Admin
  (aula08, atende melhor RF11)?
- **Login social (Google):** entra como bônus desde o início ou fica para o final?
- **Auditoria persistida:** `AuditLog` próprio × Hibernate Envers (RNF08)?

---

_Última atualização: 2026-11-23._
