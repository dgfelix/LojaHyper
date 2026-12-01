# Parte 4 — Execução (final)

Entrega de 4 requisitos: **RF04 (Dashboard) → RF05 (Listagem admin) → RF06
(Detalhe do pedido) → RF11 (Logs com appender dedicado)**.

Esta parte **fecha os 16 requisitos obrigatórios** (RF01–RF11 + RNF01–RNF05).

---

## 📘 RF04 — Dashboard (totalizadores + gráfico 12 meses)

### O que foi feito

**Backend**
- DTOs em `dto/DashboardDTO.java`: `StatusTotal`, `MonthRevenue`, `DashboardResponse`.
- `OrderRepository` ganhou queries:
  - `countByStatus()` com `group by o.status`.
  - `sumRevenueByMonth(startDate, excludedStatus)` com `group by year, month`,
    excluindo `CANCELADO`.
- `DashboardService`:
  - **totalsByStatus()** devolve SEMPRE os 6 status (preenche com zero).
  - **revenueByMonth(months)** gera N meses contínuos (default 12, max 24)
    preenchendo zeros quando não há vendas. Label no formato `nov/2026`.
  - **snapshot(months)** combina os dois.
- `DashboardController` em `/admin/dashboard` com
  `@PreAuthorize("hasAnyRole('ADMIN','OPERADOR','VISUALIZADOR')")`:
  - `GET /admin/dashboard` → snapshot.
  - `GET /admin/dashboard/totals-by-status`.
  - `GET /admin/dashboard/revenue-by-month?months=12`.

**Frontend**
- Dependência nova: **`chart.js`** (peer do `<Chart>` do PrimeReact).
- `services/dashboard-service.ts` + tipo `OrderStatus` reutilizado em outras páginas.
- Página `/admin/dashboard` com o mesmo visual escuro das outras telas
  administrativas:
  - 2 cards de destaque (Total de pedidos + Faturamento acumulado).
  - 6 cards por status com ícone e cor dedicados.
  - Gráfico de linha (`Chart type="line"`) com 12 meses, legenda, grid sutil e
    tooltip formatado em compact.
- Menu Admin ganhou item **Dashboard** visível a quem tem qualquer um dos 3 perfis.
- Rota `/admin/dashboard` protegida por `<RequireAuth roles={["ROLE_ADMIN","ROLE_OPERADOR","ROLE_VISUALIZADOR"]}/>`.

### Como testar

```bash
ADMIN_TOKEN=$(curl -s -X POST http://localhost:8080/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"123"}' | grep -oE '"token":"[^"]+' | cut -d'"' -f4)

# Com alguns pedidos criados:
curl -s http://localhost:8080/admin/dashboard \
  -H "Authorization: Bearer $ADMIN_TOKEN"
# -> { totalsByStatus:[6 entradas], revenueByMonth:[12 entradas] }

# Cada endpoint isolado
curl -s http://localhost:8080/admin/dashboard/totals-by-status -H "Authorization: Bearer $ADMIN_TOKEN"
curl -s "http://localhost:8080/admin/dashboard/revenue-by-month?months=6" -H "Authorization: Bearer $ADMIN_TOKEN"
```

UI: login como `admin` → menu **Admin → Dashboard**.

---

## 📘 RF05 — Listagem administrativa de pedidos com filtros

### O que foi feito

**Backend**
- DTO `OrderSummaryDTO { id, date, status, clienteUsername, clienteDisplayName,
  valorFinal, codigoRastreio, totalItens }` com helper `fromEntity`.
- `OrderSpecifications` (um arquivo para todos os filtros):
  - `byStatus(OrderStatus)`
  - `byCliente(String)` → `like` case-insensitive em `username` OU `displayName`
    (usa `Join` em `root.get("user")`).
  - `dateFrom(LocalDateTime)` / `dateTo(LocalDateTime)`.
- `IOrderService.findAllAdmin(status, cliente, dateFrom, dateTo, pageable)`.
- `OrderServiceImpl.findAllAdmin` combina as specifications com `Specification.allOf`.
- `AdminOrderController.GET /admin/orders` (ADMIN/OPERADOR/VISUALIZADOR) com
  parâmetros `status`, `cliente`, `dateFrom`, `dateTo`, `page`, `size`, `sort`.
  Datas em ISO-8601 (`@DateTimeFormat(iso = DATE_TIME)`).

**Frontend**
- `services/admin-order-service.ts` com `list(params)` tipado.
- Página `/admin/orders`:
  - Barra de filtros no topo: `InputText` (cliente), `Dropdown` (status),
    `Calendar` (de/até), `Button` limpar filtros + atualizar.
  - `DataTable` lazy com paginação + ordenação server-side.
  - Colunas: ID, Data (sortable), Cliente (nome + @username), Status (tag
    colorida), Itens, Valor, Ação (ver detalhe).
- Menu Admin ganhou item **Pedidos**.

### Como testar

```bash
curl -s "http://localhost:8080/admin/orders?status=PAGO&page=0&size=10" \
  -H "Authorization: Bearer $ADMIN_TOKEN"

curl -s "http://localhost:8080/admin/orders?cliente=admin&sort=date,desc" \
  -H "Authorization: Bearer $ADMIN_TOKEN"

curl -s "http://localhost:8080/admin/orders?dateFrom=2026-11-01T00:00:00&dateTo=2026-11-30T23:59:59" \
  -H "Authorization: Bearer $ADMIN_TOKEN"
```

UI: menu **Admin → Pedidos**. Combine filtros, pagine, ordene por coluna.

---

## 📘 RF06 — Detalhe do pedido com abas

### O que foi feito

**Backend**
- DTO `OrderDetailDTO` agregando TUDO do pedido: dados cabeçalho, cliente,
  endereço, itens, anexos (RF08) e histórico (RF10).
- `AdminOrderController.GET /admin/orders/{id}` (ADMIN/OPERADOR/VISUALIZADOR),
  anotado `@Transactional(readOnly = true)` para carregar relações lazy
  (itens, user, address) sem precisar de JOIN FETCH.
- Injeta `OrderAttachmentRepository` e `OrderStatusHistoryRepository` no
  controller para reusar a query ordenada por data.

**Frontend**
- `admin-order-service.ts` estendido com `getDetail`, `uploadAttachment`,
  `downloadAttachment`, `deleteAttachment` (reusam endpoints RF08).
- Página `/admin/orders/:id` com `TabView` do PrimeReact:
  1. **Itens** → 4 `InfoCard`s (Cliente, Endereço, Pagamento, Rastreio opcional)
     + tabela de itens com total por linha.
  2. **Anexos** → upload com `Dropdown` de tipo + `FileUpload` (auto), tabela
     com download e remover (ADMIN). Validação do lado cliente: PDF/JPEG/PNG,
     até 10 MB.
  3. **Histórico** → `Timeline` com transições (tag `prev → new`),
     actor (displayName), timestamp e observação.
- Botão **"Alterar status"** no cabeçalho abre `Dialog` com:
  - `Dropdown` só com as transições permitidas (mapa `NEXT_STATUS` espelha
    `OrderStatusTransition` do backend).
  - Campos opcionais de código de rastreio e observação.
  - **Aviso visual** se escolher `EM_TRANSPORTE` sem anexo PDF de NOTA_FISCAL.
  - Desabilitado quando pedido está em estado final.
- Guards por role:
  - Upload/alterar status → ADMIN ou OPERADOR.
  - Remover anexo → ADMIN.

### Como testar

```bash
curl -s "http://localhost:8080/admin/orders/1" \
  -H "Authorization: Bearer $ADMIN_TOKEN"
# -> payload com itens, address, attachments, history
```

UI:
1. Login como `admin`, menu **Admin → Pedidos**, clique no ícone de olho de uma linha.
2. Navegue entre as abas; carregue um PDF como NOTA_FISCAL; veja aparecer no histórico.
3. Tente alterar para `EM_TRANSPORTE` antes de anexar NF → aviso amarelo no dialog,
   backend retorna 400 se ignorar.

---

## 📘 RF11 — Logs com appender dedicado

### O que foi feito

**`logback-spring.xml`** em `server/src/main/resources/`:
- Herdou `CONSOLE` default do Spring Boot.
- Novo appender `APP_FILE` → `logs/app.log` com rolling diário, retenção 7 dias.
- Novo appender `AUDIT_FILE` → `logs/audit.log` com rolling diário, retenção **30 dias**.
- 4 loggers nomeados roteados **apenas** para `AUDIT_FILE` e `CONSOLE`
  (`additivity=false` para não duplicar no `app.log`):
  - `audit.order` — criação e mudanças de status de pedido.
  - `audit.email` — envios de e-mail (sucesso e falha).
  - `audit.auth`  — cadastro, ativação, login ok/falha.
  - `audit.file`  — uploads e remoções de anexo.
- Root logger → `CONSOLE` + `APP_FILE`.

**Instrumentação dos serviços** usando os loggers nomeados em vez de logger de classe:
- `UserService`:
  - `audit.auth` — cadastro, ativação, set-active (RF03), set-roles (RF03).
- `OrderServiceImpl`:
  - `audit.order` — criação de pedido e update-status (com `from → to`, actor,
    rastreio e observação).
- `JWTAuthenticationFilter`:
  - `audit.auth` — login-ok (com roles) e login-fail (reason=disabled ou
    bad-credentials).
- `OrderAttachmentService`:
  - `audit.file` — upload (id, type, orderId, actor, size, filename) e delete.
- `EmailService`:
  - `audit.email` — sent (to, pedido, status) e failed (com stack no logger
    de classe para debug).

### Como testar

```powershell
# limpar logs anteriores e subir
cd server
Remove-Item logs -Recurse -ErrorAction SilentlyContinue
.\mvnw.cmd spring-boot:run
```

Em outro terminal, provoque eventos e inspecione:
```bash
# 1) cadastro + login ok + login fail + atualizacoes
curl -s -X POST http://localhost:8080/users -H "Content-Type: application/json" \
  -d '{"displayName":"Novo","username":"novo1","email":"n@x.com","password":"Senha1"}'
curl -s -X POST http://localhost:8080/login -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"WRONG"}'
ADMIN_TOKEN=$(curl -s -X POST http://localhost:8080/login \
  -H "Content-Type: application/json" -d '{"username":"admin","password":"123"}' \
  | grep -oE '"token":"[^"]+' | cut -d'"' -f4)

# cria e muda pedido
curl -s -X POST http://localhost:8080/addresses -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" -d '{"city":"Ctb","street":"R","cep":"80000000"}'
curl -s -X POST http://localhost:8080/orders -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"formaPgto":"PIX","addressId":1,"desconto":0,"itens":[{"productId":1,"quantity":1}]}'
curl -s -X PATCH http://localhost:8080/admin/orders/1/status -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" -d '{"status":"PAGO"}'

# anexa NF
curl -s -X POST "http://localhost:8080/orders/1/attachments?type=NOTA_FISCAL" \
  -H "Authorization: Bearer $ADMIN_TOKEN" -F "file=@/tmp/fake-nf.pdf"

# 2) inspecionar
cat server/logs/audit.log
# -> ~8 linhas, todas com prefixo [RF01]/[RF02]/[RF07]/[RF08]/[RF09]

# 3) confirmar que audit NAO aparece no app.log
grep -c "audit\." server/logs/app.log
# -> 0
```

Exemplo real da nossa execução:
```
INFO  audit.auth  - [RF01] cadastro id=4 username=novo1 token=... validade=...
WARN  audit.auth  - [RF02] login-fail reason=disabled exception=DisabledException
WARN  audit.auth  - [RF02] login-fail reason=bad-credentials exception=BadCredentialsException
INFO  audit.auth  - [RF02] login-ok username=admin roles=[ROLE_ADMIN]
INFO  audit.order - [RF07] create orderId=1 username=admin total=12999.00 itens=1
INFO  audit.order - [RF07] update-status orderId=1 AGUARDANDO_PAGAMENTO -> PAGO actor=admin rastreio=null obs=null
INFO  audit.file  - [RF08] upload id=1 type=NOTA_FISCAL orderId=1 actor=admin size=325B name=fake-nf.pdf
INFO  audit.email - [RF09] sent to=admin@trabalho-hyper.local pedido=1 status=PAGO
```

---

## 🚀 Executar e testar a Parte 4

```powershell
# Terminal 1 — Mailpit (opcional, só para RF09)
cd C:\Users\Douglas\Documents\UFF\WebAvançado\Trabalho_Hyper
docker compose -f docker-compose.dev.yml up -d

# Terminal 2 — Backend
cd C:\Users\Douglas\Documents\UFF\WebAvançado\Trabalho_Hyper\server
.\mvnw.cmd spring-boot:run

# Terminal 3 — Frontend
cd C:\Users\Douglas\Documents\UFF\WebAvançado\Trabalho_Hyper\client
npm install   # primeira vez (chart.js)
npm run dev
```

URLs:
- Backend: `http://localhost:8080`
- Frontend: `http://localhost:5173`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- H2 Console: `http://localhost:8080/h2-console`
- Mailpit: `http://localhost:8025`

Checklist cumulativo (Partes 1–4):

| # | Teste | Esperado |
|---|---|---|
| 1 | Flyway aplica 8 migrations | ok no boot |
| 2 | Swagger UI acessível | 200 em `/swagger-ui.html` |
| 3 | 3 logins de seed carregam perfis diferentes | `ROLE_ADMIN/OPERADOR/VISUALIZADOR` |
| 4 | Cadastro público → inativo → ativação por token | 201 → 403 → 200 |
| 5 | /admin/users paginado + regra último admin | 200 / 400 |
| 6 | Validação de DTOs + handlers | 400 com `validationErrors` |
| 7 | /orders/page + /admin/users paginados | `content`, `totalElements` |
| 8 | PATCH status com transição inválida | 400 mensagem clara |
| 9 | Histórico de status desc por changedAt | 1..N entradas |
| 10 | Upload NOTA_FISCAL JPEG | 400 "deve ser PDF" |
| 11 | Upload NOTA_FISCAL PDF | 201 + storage key |
| 12 | EM_TRANSPORTE sem NF | 400 |
| 13 | EM_TRANSPORTE com NF | 200 |
| 14 | E-mail chega no Mailpit a cada status | HTML renderizado |
| 15 | Dashboard snapshot | 6 status + 12 meses |
| 16 | Listagem admin com filtros | combinações funcionam |
| 17 | Detalhe do pedido com 3 abas | itens + anexos + histórico |
| 18 | Trilha `audit.log` separada de `app.log` | 0 overlap |

Credenciais (seed):

| Usuário | Senha | Perfil |
|---|---|---|
| admin | 123 | `ROLE_ADMIN` |
| test  | 123 | `ROLE_OPERADOR` |
| test1 | 123 | `ROLE_VISUALIZADOR` |

---

## 📁 Arquivos criados/modificados na Parte 4

### Backend — novos
- `dto/DashboardDTO.java`, `dto/OrderSummaryDTO.java`, `dto/OrderDetailDTO.java`
- `repository/OrderSpecifications.java`
- `service/DashboardService.java`
- `controller/DashboardController.java`
- `resources/logback-spring.xml`

### Backend — modificados
- `repository/OrderRepository.java` (queries de dashboard)
- `service/IOrderService.java` + `impl/OrderServiceImpl.java` (findAllAdmin + loggers audit)
- `controller/AdminOrderController.java` (GET list + GET detail)
- `service/UserService.java`, `service/EmailService.java`,
  `service/OrderAttachmentService.java`, `security/JWTAuthenticationFilter.java`
  (loggers `audit.*`)

### Frontend — novos
- `services/dashboard-service.ts`, `services/admin-order-service.ts`
- `pages/admin/dashboard/index.tsx`
- `pages/admin/orders/index.tsx`
- `pages/admin/order-detail/index.tsx`

### Frontend — modificados
- `routes/app-routes/index.tsx` (+3 rotas admin)
- `components/top-menu/index.tsx` (+Dashboard, +Pedidos no submenu Admin)
- `package.json` (+ `chart.js`)

---

## 🏁 Status final — 16/16 requisitos obrigatórios concluídos

| RF | Parte | Status |
|---|---|---|
| RF01 Autocadastro | 1 | ✅ |
| RF02 Login por perfil | 1 | ✅ |
| RF03 Admin usuários | 2 | ✅ |
| **RF04 Dashboard** | **4** | **✅** |
| **RF05 Listagem admin** | **4** | **✅** |
| **RF06 Detalhe** | **4** | **✅** |
| RF07 Status + regra NF | 2+3 | ✅ |
| RF08 Upload anexos | 3 | ✅ |
| RF09 E-mail | 3 | ✅ |
| RF10 Histórico | 3 | ✅ |
| **RF11 Logs dedicados** | **4** | **✅** |
| RNF01 Swagger | 1 | ✅ |
| RNF02 Flyway | 1 | ✅ |
| RNF03 Validação global | 2 | ✅ |
| RNF04 MIME + size | 3 | ✅ |
| RNF05 Paginação servidor | 2 | ✅ |

Pronto para apresentação.
