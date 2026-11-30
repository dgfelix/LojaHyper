# Parte 2 — Execução

Entrega de 4 requisitos: **RF03 (Admin de usuários) → RNF03 (Validação global) →
RNF05 (Paginação no servidor) → RF07 parcial (Status + state machine)**.

Todos validados via cURL com o backend rodando. Frontend com typecheck ok.

> **Observação importante (compat de DB):** foi detectado um problema em que
> Hibernate mapeava o `@Table("tb_itensOrder")` para `tb_itens_order`
> (snake_case automático), enquanto a V1 havia criado `tb_itensorder`. Corrigi
> os dois para **`tb_itens_order`**. Como o H2 é in-memory, basta reiniciar e
> a V1 roda do zero com o nome correto. Em um banco persistente seria
> necessária uma migration de `ALTER TABLE ... RENAME`.

---

## 📘 RF03 — Gerenciamento de usuários pelo ADMIN

### O que foi feito

**Backend**
- DTO `AdminUserDTO { id, displayName, username, email, active, roles }` —
  não expõe senha nem token.
- `UserRepository extends JpaSpecificationExecutor<User>`.
- Novo `UserSpecifications` com:
  - `bySearch(term)` → `like` case-insensitive em `username`, `displayName`
    ou `email`.
  - `byActive(bool)` → igualdade.
- `UserService` ganhou:
  - `findAllAdmin(search, active, pageable)` → `Page<User>` combinando as
    specifications.
  - `setActive(id, bool)` e `setRoles(id, Set<Role>)`.
  - **Regra defensiva:** `setRoles` recusa remover `ROLE_ADMIN` do último
    administrador ativo do sistema (retorna 400 com mensagem clara).
- `AdminUserController` em **`/admin/users`**:
  - `GET /admin/users?page=&size=&search=&active=&sort=` → `Page<AdminUserDTO>`.
  - `PATCH /admin/users/{id}/active` body `{ "active": bool }`.
  - `PATCH /admin/users/{id}/roles` body `{ "roles": ["ROLE_OPERADOR"] }`.
  - Classe inteira anotada com `@PreAuthorize("hasRole('ADMIN')")`.
  - Anotações `@Tag` / `@Operation` para o Swagger.

**Frontend**
- Novo tipo e service `admin-user-service.ts` com `list/setActive/setRoles`
  e `PageResponse<T>` reutilizável.
- `TopMenu` ganhou item **"Usuários"** dentro do submenu Admin, visível só
  para quem tem `ROLE_ADMIN` (usa o `hasRole()` do `AuthContext`).
- Nova rota protegida `/admin/users` com `<RequireAuth roles={["ROLE_ADMIN"]}/>`.
- Página `/admin/users` (`client/src/pages/admin/users/index.tsx`) com o
  mesmo estilo visual das telas administrativas existentes:
  - Container `card` + título.
  - Barra de filtros no topo: `InputText` com busca, `Dropdown` de status
    (Todos / Ativos / Inativos) e botão `refresh`.
  - `DataTable` em modo **lazy** (`first`, `rows`, `totalRecords`, `onPage`,
    `sortField`, `sortOrder`, `onSort`, `paginator`,
    `rowsPerPageOptions=[10,20,50]`).
  - Colunas: ID, Nome, Usuário, E-mail, Status (`Tag` verde/amarelo), Perfis
    (chips azuis "ADMIN"/"OPERADOR"/"VISUALIZADOR") e Ações.
  - `Dialog` modal de edição com `MultiSelect` de perfis + `InputSwitch`
    ativo/inativo; salva com uma chamada de cada PATCH **somente se mudou**.

### Como testar

Com o backend rodando (ver seção "Executar" ao final):

```bash
# 1) Pega token de admin
ADMIN_TOKEN=$(curl -s -X POST http://localhost:8080/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"123"}' | grep -oE '"token":"[^"]+' | cut -d'"' -f4)

# 2) Lista paginada
curl -s "http://localhost:8080/admin/users?page=0&size=5" \
  -H "Authorization: Bearer $ADMIN_TOKEN"
# retorna { content:[...], totalElements, totalPages, number, size, ... }

# 3) OPERADOR tenta acessar -> 403
OPER_TOKEN=$(curl -s -X POST http://localhost:8080/login \
  -H "Content-Type: application/json" \
  -d '{"username":"test","password":"123"}' | grep -oE '"token":"[^"]+' | cut -d'"' -f4)
curl -s "http://localhost:8080/admin/users" -H "Authorization: Bearer $OPER_TOKEN"
# {"status":403,"message":"Acesso negado para esse recurso.", ...}

# 4) Cria usuario via /users (fluxo da Parte 1) e ativa/atribui role
curl -s -X POST http://localhost:8080/users \
  -H "Content-Type: application/json" \
  -d '{"displayName":"Promovido","username":"promov","email":"p@x.com","password":"Senha1"}'

# Localize o ID em /admin/users?search=promov
NOVO_ID=4
curl -s -X PATCH "http://localhost:8080/admin/users/$NOVO_ID/active" \
  -H "Authorization: Bearer $ADMIN_TOKEN" -H "Content-Type: application/json" \
  -d '{"active":true}'

curl -s -X PATCH "http://localhost:8080/admin/users/$NOVO_ID/roles" \
  -H "Authorization: Bearer $ADMIN_TOKEN" -H "Content-Type: application/json" \
  -d '{"roles":["ROLE_OPERADOR"]}'

# 5) Regra defensiva: tentar remover ROLE_ADMIN do unico admin -> 400
curl -s -X PATCH "http://localhost:8080/admin/users/1/roles" \
  -H "Authorization: Bearer $ADMIN_TOKEN" -H "Content-Type: application/json" \
  -d '{"roles":["ROLE_OPERADOR"]}'
# {"status":400,"message":"Nao e possivel remover ROLE_ADMIN: este e o unico administrador ativo.", ...}
```

Via UI:
1. Login como `admin` em `http://localhost:5173/login`.
2. Menu **Admin → Usuários**.
3. Busque, filtre por status, pagine.
4. Clique no lápis de uma linha → `Dialog` abre com `MultiSelect` + `InputSwitch`.
5. Salve e observe o toast de sucesso.

---

## 📘 RNF03 — Bean Validation + ControllerAdvice completo

### O que foi feito

**DTOs enriquecidos**
- `OrderDTO`: `@NotBlank formaPgto`, `@NotNull addressId`,
  `@NotEmpty @Valid List<ItensOrderDTO> itens`, `@PositiveOrZero desconto`
  (+ novos campos `status` e `codigoRastreio` adicionados pelo RF07).
- `ItensOrderDTO`: `@NotNull productId`, `@Min(1) quantity`.
- `AddressDTO`: `@NotBlank` + `@Size` em `city`, `street`, `CEP`.

**ExceptionHandlerAdvice reescrito** cobrindo:

| Exceção | HTTP | Propósito |
|---|---|---|
| `MethodArgumentNotValidException` | 400 | Erros de `@Valid` em `@RequestBody` (payload `validationErrors`). |
| `ConstraintViolationException` | 400 | Erros em `@RequestParam`/`@PathVariable`. |
| `MissingServletRequestParameterException` | 400 | Parâmetro obrigatório ausente. |
| `IllegalStateException` | 400 | Regras de negócio violadas (ex.: último ADMIN; transições de status). Propaga `getMessage()`. |
| `IllegalArgumentException` | 400 | Mesma ideia com mensagem. |
| `HttpMessageNotReadableException` | 400 | JSON malformado. |
| `DisabledException` | 403 | Conta inativa (vindo de controladores — login tem handler próprio no filtro JWT). |
| `AccessDeniedException` | 403 | Falha no `@PreAuthorize`. |
| `EntityNotFoundException` | 404 | Entidade não existe. Propaga `getMessage()`. |
| `ResponseStatusException` | dinâmico | Honra o status/reason da exceção. |
| `DataIntegrityViolationException` | 409 | Conflito de FK/unique. |
| `MaxUploadSizeExceededException` | 413 | Arquivo grande demais (preparação do RF08). |
| `Exception` (fallback) | 500 | Último recurso. Loga stack. |

Payload padrão (`ApiError`): `timestamp` (Unix ms), `status`, `message`,
`url`, `validationErrors`.

### Como testar

```bash
# JSON malformado em controller
curl -s -X POST http://localhost:8080/users -H "Content-Type: application/json" -d '{abc'
# {"status":400,"message":"Corpo da requisicao invalido ou mal formatado.", ...}

# Cadastro invalido
curl -s -X POST http://localhost:8080/users -H "Content-Type: application/json" \
  -d '{"username":"xx","password":"abc","displayName":"a"}'
# {"status":400,"message":"Falha na validacao dos dados.","validationErrors":{...}}

# Order sem itens (precisa de token)
curl -s -X POST http://localhost:8080/orders \
  -H "Authorization: Bearer $ADMIN_TOKEN" -H "Content-Type: application/json" \
  -d '{"formaPgto":"PIX","addressId":1,"itens":[]}'
# {"status":400,"validationErrors":{"itens":"O pedido deve conter pelo menos um item."}}
```

---

## 📘 RNF05 — Paginação e ordenação no servidor

### O que foi feito

**Backend**
- `OrderRepository` passou a estender `JpaSpecificationExecutor<Order>` e
  ganhou `findByUser(User, Pageable)`.
- `IOrderService.findByUsername(username, Pageable)` + impl nativa.
- Novo endpoint `GET /orders/page?page=&size=&sort=` devolve
  `Page<OrderDTO>`.
- Mantido `GET /orders` sem paginação para compatibilidade com a tela atual.
- `GET /admin/users` já nasceu paginado (RF03).

**Frontend**
- `order-service.ts` ganhou `findPage(page, size, sort)` e tipo `PageResponse<T>`.
- Tela `/orders` foi refatorada:
  - Carrega paginado (`size=5`, `sort=date,desc`).
  - Cards de sumário mostram "Total de Pedidos" (vem do `totalElements`),
    "Nesta Página" e "Mais Recente".
  - Rodapé com `Paginator` do PrimeReact permitindo trocar página e
    `rowsPerPage` (5/10/20).
  - Estado vazio agora respeita `totalRecords === 0` (não mais `orders.length`).

### Como testar

```bash
# Login como admin e cria um pedido primeiro (precisa de endereco)
curl -s -X POST http://localhost:8080/addresses \
  -H "Authorization: Bearer $ADMIN_TOKEN" -H "Content-Type: application/json" \
  -d '{"city":"Curitiba","street":"R. X","cep":"80000000"}'

curl -s -X POST http://localhost:8080/orders \
  -H "Authorization: Bearer $ADMIN_TOKEN" -H "Content-Type: application/json" \
  -d '{"formaPgto":"PIX","addressId":1,"desconto":0,"itens":[{"productId":1,"quantity":2}]}'

# Lista paginada
curl -s "http://localhost:8080/orders/page?page=0&size=5&sort=date,desc" \
  -H "Authorization: Bearer $ADMIN_TOKEN"
# { content:[...], totalElements, totalPages, number, size, ... }
```

Via UI:
1. Login como `admin` e crie alguns pedidos via `/products → /cart → /payment`.
2. Vá em **Meus Pedidos**.
3. Observe o `Paginator` no rodapé. Mude `rowsPerPage`, navegue páginas,
   confirme que o card "Total de Pedidos" permanece com o total global.

---

## 📘 RF07 (parcial) — Status + state machine

> A regra "transição `EM_SEPARACAO → EM_TRANSPORTE` exige nota fiscal PDF"
> será fechada na **Parte 3**, depois que a entidade de anexos (RF08) existir.
> O restante do ciclo de vida já está no ar.

### O que foi feito

**Migration**
- **V6__order_add_status.sql** — adiciona `status VARCHAR(30) NOT NULL DEFAULT 'AGUARDANDO_PAGAMENTO'`
  e `codigo_rastreio VARCHAR(100)` em `tb_order`. Pedidos pré-existentes
  recebem o default.

**Backend**
- Enum `model/OrderStatus { AGUARDANDO_PAGAMENTO, PAGO, EM_SEPARACAO, EM_TRANSPORTE, ENTREGUE, CANCELADO }`.
- `model/OrderStatusTransition` — mapa `EnumMap` + `EnumSet` com transições:
  - `AGUARDANDO_PAGAMENTO` → `{PAGO, CANCELADO}`
  - `PAGO` → `{EM_SEPARACAO, CANCELADO}`
  - `EM_SEPARACAO` → `{EM_TRANSPORTE}`
  - `EM_TRANSPORTE` → `{ENTREGUE}`
  - `ENTREGUE`, `CANCELADO` → `{}` (estados finais)
- `model/Order` ganhou `@Enumerated(STRING) OrderStatus status` (default
  `AGUARDANDO_PAGAMENTO`) e `codigoRastreio`.
- `OrderServiceImpl.createOrder` inicializa `status=AGUARDANDO_PAGAMENTO`.
- `OrderServiceImpl.updateStatus(id, newStatus, codigoRastreio, observacao, actor)`:
  - Busca pedido; lança `EntityNotFoundException` se não existir.
  - Chama `OrderStatusTransition.isAllowed(current, newStatus)`.
    Se falso → `IllegalStateException` com mensagem clara listando as
    transições permitidas a partir do estado atual.
  - Grava `codigoRastreio` quando enviado.
  - Publica `OrderStatusChangedEvent` (consumidores virão na Parte 3 — RF09
    e-mail, RF11 auditoria).
  - Log atual: `[RF07] Pedido id=... status X -> Y actor=... obs=...`.
- Novo evento `service/event/OrderStatusChangedEvent` com `order, previous,
  newStatus, actor, observacao`.
- Novo controller `AdminOrderController` em `/admin/orders`:
  - `PATCH /admin/orders/{id}/status` body
    `{ "status": "...", "codigoRastreio":"...", "observacao":"..." }`.
  - `@PreAuthorize("hasAnyRole('ADMIN','OPERADOR')")`.
  - Resposta leve: `{ id, status, codigoRastreio }`.
- `OrderDTO` ganhou `status` + `codigoRastreio`.
- `OrderController.toDTO` propaga esses campos.

### Como testar

```bash
# Supondo que ja existe o pedido id=1 em AGUARDANDO_PAGAMENTO:

# Transicao invalida -> 400 com mensagem
curl -s -X PATCH "http://localhost:8080/admin/orders/1/status" \
  -H "Authorization: Bearer $ADMIN_TOKEN" -H "Content-Type: application/json" \
  -d '{"status":"ENTREGUE"}'
# {"status":400,"message":"Transicao invalida: AGUARDANDO_PAGAMENTO -> ENTREGUE. Permitidas: [PAGO, CANCELADO]", ...}

# Caminho feliz
curl -X PATCH .../1/status -d '{"status":"PAGO"}'          # 200
curl -X PATCH .../1/status -d '{"status":"EM_SEPARACAO"}'  # 200
curl -X PATCH .../1/status -d '{"status":"EM_TRANSPORTE","codigoRastreio":"BR1234567890"}'  # 200
curl -X PATCH .../1/status -d '{"status":"ENTREGUE"}'      # 200

# Estado final
curl -X PATCH .../1/status -d '{"status":"CANCELADO"}'
# {"status":400,"message":"Transicao invalida: ENTREGUE -> CANCELADO. Permitidas: []", ...}

# VISUALIZADOR nao pode alterar
VIS_TOKEN=$(curl ... test1/123 ...)
curl -X PATCH .../1/status -H "Authorization: Bearer $VIS_TOKEN" -d '{"status":"PAGO"}'
# {"status":403,"message":"Acesso negado para esse recurso.", ...}
```

No log do backend você verá entradas como:
```
[RF07] Pedido id=1 status AGUARDANDO_PAGAMENTO -> PAGO actor=admin obs=null
```

> Frontend do RF07 (botão de alterar status no detalhe do pedido) virá
> junto com **RF06 (Detalhe do pedido)** na Parte 4, aproveitando os
> anexos (RF08) e histórico (RF10) que são criados na Parte 3.

---

## 🚀 Como executar e testar a Parte 2

### Pré-requisitos
- JDK 24 instalado.
- Node.js instalado.

### Terminal 1 — Backend

```powershell
cd C:\Users\Douglas\Documents\UFF\WebAvançado\Trabalho_Hyper\server
.\mvnw.cmd spring-boot:run
```

Aguarde:
```
Successfully applied 6 migrations to schema "PUBLIC"
Started ServerApplication in X seconds
```

### Terminal 2 — Frontend

```powershell
cd C:\Users\Douglas\Documents\UFF\WebAvançado\Trabalho_Hyper\client
npm install   # primeira vez
npm run dev
```

Acesse `http://localhost:5173`.

### Checklist de validação (cumulativo com Parte 1)

| # | Teste | Como | Esperado |
|---|---|---|---|
| 1 | Flyway V6 aplicada | logs do backend | "Migrating schema PUBLIC to version 6 - order add status" |
| 2 | `/admin/users` paginado | `GET` com `page/size/search/active` | `Page<AdminUserDTO>` |
| 3 | `PATCH /admin/users/{id}/active` | body `{active:true}` | 200 + DTO atualizado |
| 4 | `PATCH /admin/users/{id}/roles` | body `{roles:["ROLE_OPERADOR"]}` | 200 + DTO atualizado |
| 5 | Último ADMIN bloqueado | PATCH roles do id=1 sem ADMIN | 400 com mensagem clara |
| 6 | Perfil OPERADOR bloqueado em /admin/users | GET | 403 |
| 7 | Validação de order sem itens | POST /orders com `itens:[]` | 400 + validationErrors |
| 8 | JSON malformado | POST qualquer com corpo quebrado | 400 "Corpo invalido" |
| 9 | Pedido novo nasce `AGUARDANDO_PAGAMENTO` | POST /orders e inspect | `status: "AGUARDANDO_PAGAMENTO"` |
| 10 | Transição inválida | PATCH .../status com salto | 400 + lista transições permitidas |
| 11 | Caminho feliz completo | 4 PATCHs em sequência | todos 200 |
| 12 | VISUALIZADOR bloqueado de /admin/orders | PATCH .../status | 403 |
| 13 | Paginação de pedidos | GET /orders/page?size=5 | `content, totalElements, ...` |
| 14 | UI /admin/users | login como `admin`, menu Admin → Usuários | tabela paginada + Dialog |
| 15 | UI /orders paginada | login + Meus Pedidos | Paginator aparece |

### Credenciais (seed da Parte 1)

| Usuário | Senha | Perfil |
|---|---|---|
| admin | 123 | ROLE_ADMIN |
| test | 123 | ROLE_OPERADOR |
| test1 | 123 | ROLE_VISUALIZADOR |

### URLs úteis

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- H2 Console: `http://localhost:8080/h2-console` (jdbc:h2:mem:pw44s-dev)
- Backend: `http://localhost:8080`
- Frontend: `http://localhost:5173`

---

## 🗺️ Próxima parte

**Parte 3** cobrirá, em ordem:
`RF10 (Histórico de status)` → `RF08+RNF04 (Anexos + validação MIME)` →
`RF07 fecha (regra NF obrigatória na transição EM_SEPARACAO → EM_TRANSPORTE)` →
`RF09 (E-mail via Mailpit + template)`.
