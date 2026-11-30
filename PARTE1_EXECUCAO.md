# Parte 1 — Execução

Entrega de 4 requisitos: **RNF02 (Flyway) → RNF01 (Swagger) → RF02 (Perfis) → RF01
(Autocadastro com ativação)**. Todos validados via cURL contra o backend rodando.

> **Observação sobre o ambiente:** a máquina usa **JDK 24**, incompatível com o
> Lombok 1.18.34 que vem com Spring Boot 3.4.4. Foi necessário pin explícito do
> Lombok `1.18.38` no `pom.xml` (dependência + annotationProcessorPaths) para
> compilar.

---

## 📘 RNF02 — Versionamento de banco com Flyway

### O que foi feito

- Adicionada dependência `org.flywaydb:flyway-core` no `server/pom.xml`.
- `application.yml` reorganizado:
  - `spring.jpa.hibernate.ddl-auto=none` (Flyway é a fonte da verdade do schema).
  - Configurado `spring.flyway.enabled=true`,
    `spring.flyway.locations=classpath:db/migration`,
    `spring.flyway.baseline-on-migrate=true`.
  - H2 Console habilitado no perfil `dev`.
- Criado diretório `server/src/main/resources/db/migration/` com:
  - **V1__initial_schema.sql** — DDL de `tb_user`, `tb_category`, `tb_product`,
    `tb_address`, `tb_forma_pgto`, `tb_order`, `tb_itensorder`.
  - **V2__seed_catalog.sql** — categorias, 20 produtos (drones, smartwatches,
    fones, smartphones), 4 formas de pagamento e 3 usuários de teste
    (`admin`, `test`, `test1`, todos com senha `123`).
- `import.sql` renomeado para `import.sql.bak` para não ser executado
  automaticamente pelo Spring.

### Como testar

1. Subir o backend:
   ```powershell
   cd server
   .\mvnw.cmd spring-boot:run
   ```
2. Observe nos logs de inicialização:
   ```
   Flyway Community Edition ... by Redgate
   Database: jdbc:h2:mem:pw44s-dev (H2 2.3)
   Migrating schema "PUBLIC" to version "1 - initial schema"
   Migrating schema "PUBLIC" to version "2 - seed catalog"
   Successfully applied 2 migrations to schema "PUBLIC"
   ```
3. Acesse o H2 Console (`http://localhost:8080/h2-console`) com:
   - JDBC URL: `jdbc:h2:mem:pw44s-dev`
   - User: `sa`, senha em branco
   - Verifique a tabela `flyway_schema_history` — deve conter V1..V5 após a Parte 1
     inteira estar aplicada.
4. Smoke rápido via cURL:
   ```bash
   curl -s http://localhost:8080/products | head -c 200
   curl -s http://localhost:8080/categories
   ```

---

## 📘 RNF01 — OpenAPI 3.x + Swagger UI

### O que foi feito

- Adicionada dependência
  `org.springdoc:springdoc-openapi-starter-webmvc-ui:2.8.3` (versão compatível
  com Spring Boot 3.4.x — a 2.6.0 inicial falha com
  `ControllerAdviceBean.<init>` por mudança interna de API).
- Criado `config/OpenApiConfig.java` com:
  - Título **"Trabalho Hyper - API"**, versão `1.0.0`, servidor `http://localhost:8080`.
  - `SecurityScheme` tipo `bearer JWT` nomeado `bearerAuth`.
- Liberadas em `WebSecurity` as rotas públicas de documentação:
  `/v3/api-docs/**`, `/swagger-ui/**`, `/swagger-ui.html`.

### Como testar

1. Com o backend no ar, abra no navegador:
   - **Swagger UI:** `http://localhost:8080/swagger-ui.html`
   - **OpenAPI JSON:** `http://localhost:8080/v3/api-docs`
2. No Swagger UI, clique em **Authorize** e cole um JWT obtido via `/login` para
   testar endpoints protegidos direto da interface.
3. Smoke:
   ```bash
   curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/v3/api-docs
   # esperado: 200
   curl -s http://localhost:8080/v3/api-docs | head -c 300
   ```

---

## 📘 RF02 — Autenticação com perfis (ADMIN/OPERADOR/VISUALIZADOR)

### O que foi feito

**Migrations:**
- **V3__user_add_email_active.sql** — adiciona `email VARCHAR(255)` e
  `active BOOLEAN NOT NULL DEFAULT FALSE` em `tb_user`; atualiza os usuários de
  seed para `active = TRUE` e preenche e-mails.
- **V4__user_roles.sql** — cria `tb_user_roles (user_id, role)` e distribui os
  perfis: `admin→ROLE_ADMIN`, `test→ROLE_OPERADOR`, `test1→ROLE_VISUALIZADOR`.

**Backend:**
- Novo enum `model/Role.java` com `ROLE_ADMIN`, `ROLE_OPERADOR`, `ROLE_VISUALIZADOR`.
- `model/User.java` reescrito:
  - Campos `email`, `active`.
  - `Set<Role> roles` mapeado com
    `@ElementCollection(fetch=EAGER) @CollectionTable(name="tb_user_roles")`.
  - `getAuthorities()` monta `SimpleGrantedAuthority` a partir de `roles`.
  - `isEnabled()` agora retorna `this.active`.
- `WebSecurity` recebeu `@EnableMethodSecurity` (habilita `@PreAuthorize`).
- `JWTAuthenticationFilter.successfulAuthentication` passa a incluir a claim
  `roles` no JWT (útil para debug via jwt.io).
- `JWTAuthenticationFilter.unsuccessfulAuthentication` reescrito para devolver
  JSON com `status`, `message`, `url`:
  - **403** com mensagem "Conta inativa..." quando `DisabledException`.
  - **401** com "Usuario ou senha invalidos" nos demais casos.
- `ExceptionHandlerAdvice` ganhou handlers para `DisabledException` (403) e
  `AccessDeniedException` (403), padronizando `ApiError`.

**Frontend:**
- `commons/types.ts` ganhou `type Role = "ROLE_ADMIN" | "ROLE_OPERADOR" | "ROLE_VISUALIZADOR"`.
- `AuthContext` expõe `hasRole(role | Role[])` que lê `authenticatedUser.authorities`.
- `RequireAuth` aceita prop opcional `roles?: Role[]` — se o usuário não tiver
  nenhum dos papéis, redireciona para `/`.

### Como testar

1. Backend rodando.
2. Login dos três perfis de seed:
   ```bash
   curl -s -X POST http://localhost:8080/login \
     -H "Content-Type: application/json" \
     -d '{"username":"admin","password":"123"}'
   # user.authorities deve ser [{authority:"ROLE_ADMIN"}]

   curl -s -X POST http://localhost:8080/login \
     -H "Content-Type: application/json" \
     -d '{"username":"test","password":"123"}'
   # [{authority:"ROLE_OPERADOR"}]

   curl -s -X POST http://localhost:8080/login \
     -H "Content-Type: application/json" \
     -d '{"username":"test1","password":"123"}'
   # [{authority:"ROLE_VISUALIZADOR"}]
   ```
3. Cole o `token` em [jwt.io](https://jwt.io) — o payload deve conter a claim
   `"roles": ["ROLE_ADMIN"]` (ou equivalente).
4. No frontend, após login, `authenticatedUser.authorities[0].authority` reflete
   o perfil retornado. (Endpoints administrativos chegarão na Parte 2 — aqui a
   infraestrutura de autorização está pronta.)

---

## 📘 RF01 — Autocadastro com ativação

### O que foi feito

**Migration:**
- **V5__user_activation_token.sql** — `activation_token VARCHAR(100)` e
  `activation_token_expires_at TIMESTAMP` em `tb_user`.

**Backend:**
- `User.java` ganhou `activationToken` e `activationTokenExpiresAt`.
- `UserRepository.findByActivationToken(String)`.
- `UserService.save` reescrito:
  - Usuário nasce `active=false`, `roles=∅`.
  - Gera `activationToken = UUID.randomUUID()` com validade de 24h.
  - **Loga o token** no console (prefixo `[RF01]`) para permitir ativação
    manual enquanto o RF09 (e-mail) ainda não foi implementado.
- `UserService.activate(token)` localiza o usuário, valida expiração, seta
  `active=true` e limpa o token.
- `UserController.POST /users` agora devolve **201 Created** com mensagem
  "Cadastro recebido. Aguarde um administrador ativar seu acesso.".
- `UserController.GET /users/activate?token=...` — endpoint público liberado em
  `WebSecurity`.
- `JWTAuthenticationFilter` detecta `DisabledException` (conta inativa) e
  devolve **403** com mensagem específica.

**Frontend:**
- `IUserRegister` ganhou `email`.
- `pages/register`: novo campo e-mail com `Controller` + validação regex
  (mesmo visual dos demais campos: `Card` + `InputText` + `p-error`).
- Toast pós-cadastro reescrito: "Sua conta foi criada e está aguardando a
  ativação de um administrador. Você receberá acesso após a liberação." (5s).
- `auth-service.login` propaga o `status` e `message` reais do backend em caso
  de falha (antes mascarava tudo como 401 genérico).
- `pages/login` exibe toast `warn` com a mensagem do backend quando `status === 403`
  (conta inativa).

### Como testar

Terminal 1 — backend:
```powershell
cd server
.\mvnw.cmd spring-boot:run
```
Terminal 2 — teste manual via cURL:
```bash
# 1) Cadastro
curl -s -X POST http://localhost:8080/users \
  -H "Content-Type: application/json" \
  -d '{"displayName":"Novo Teste","username":"novoteste","email":"novo@teste.com","password":"Senha1"}' \
  -w "\nHTTP %{http_code}\n"
# esperado: 201 + {"message":"Cadastro recebido..."}

# 2) Login IMEDIATO (conta inativa)
curl -s -X POST http://localhost:8080/login \
  -H "Content-Type: application/json" \
  -d '{"username":"novoteste","password":"Senha1"}' \
  -w "\nHTTP %{http_code}\n"
# esperado: 403 + {"message":"Conta inativa..."}

# 3) Localize o token nos logs do backend. Procure por:
#    [RF01] Novo usuario cadastrado: id=... username=novoteste token=<UUID> ...

# 4) Ative
curl -s "http://localhost:8080/users/activate?token=<UUID-DO-LOG>" \
  -w "\nHTTP %{http_code}\n"
# esperado: 200 + "Conta ativada com sucesso."

# 5) Login funciona agora (sem roles — ADMIN atribuira na Parte 2 / RF03)
curl -s -X POST http://localhost:8080/login \
  -H "Content-Type: application/json" \
  -d '{"username":"novoteste","password":"Senha1"}' \
  -w "\nHTTP %{http_code}\n"
# esperado: 200 + JWT + authorities=[]

# 6) Token invalido
curl -s "http://localhost:8080/users/activate?token=qualquer-coisa" \
  -w "\nHTTP %{http_code}\n"
# esperado: 400 + "Token invalido ou expirado."
```

Teste via UI:
1. Abra `http://localhost:5173/register` (o frontend precisa estar rodando —
   ver seção abaixo).
2. Preencha nome, usuário, **e-mail**, senha. Submeta.
3. Toast verde aparece com a mensagem de aguardar ativação. Após 3s, vai para
   `/login`.
4. Tente entrar com as credenciais recém-cadastradas — toast `warn` mostra
   "Conta inativa. Aguarde um administrador ativar seu acesso.".

---

## 🚀 Passo a passo: executar e testar tudo que foi feito na Parte 1

### Pré-requisitos

- **JDK 24** (sistema já tem instalado).
- **Node.js** (sistema já tem instalado, com `npm`).
- **PowerShell** ou terminal equivalente.

### Terminal 1 — Backend

```powershell
cd C:\Users\Douglas\Documents\UFF\WebAvançado\Trabalho_Hyper\server
.\mvnw.cmd spring-boot:run
```

Aguarde até ver:
```
Successfully applied 5 migrations to schema "PUBLIC"
Started ServerApplication in X seconds
```

### Terminal 2 — Frontend

```powershell
cd C:\Users\Douglas\Documents\UFF\WebAvançado\Trabalho_Hyper\client
npm install   # primeira vez apenas
npm run dev
```

Aguarde:
```
VITE v7.x.x  ready in Xms
➜  Local:   http://localhost:5173/
```

### Checklist de validação

| # | Teste | Como | Esperado |
|---|---|---|---|
| 1 | Flyway subiu schema | logs do backend | 5 migrations aplicadas (V1..V5) |
| 2 | Catálogo público | `GET http://localhost:8080/products` | JSON com 20 produtos |
| 3 | Swagger UI | abra `http://localhost:8080/swagger-ui.html` | página de documentação aparece |
| 4 | Login dos 3 perfis | 3 POSTs em `/login` | `ROLE_ADMIN`, `ROLE_OPERADOR`, `ROLE_VISUALIZADOR` nos authorities |
| 5 | Cadastro público via UI | `http://localhost:5173/register` | toast de "aguardando ativação" |
| 6 | Login negado quando inativo | login com usuário recém-cadastrado | toast `warn` "Conta inativa..." |
| 7 | Ativação | `GET /users/activate?token=<do-log>` | 200 "Conta ativada..." |
| 8 | Login OK após ativar | repetir login | sucesso (sem roles — RF03 cuidará) |

### Credenciais já existentes (seed)

| Usuário | Senha | Perfil |
|---|---|---|
| admin | 123 | `ROLE_ADMIN` |
| test  | 123 | `ROLE_OPERADOR` |
| test1 | 123 | `ROLE_VISUALIZADOR` |

### URLs úteis

- Backend: `http://localhost:8080`
- Frontend: `http://localhost:5173`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- H2 Console: `http://localhost:8080/h2-console`
  - JDBC URL: `jdbc:h2:mem:pw44s-dev` · User: `sa` · senha: em branco

---

## 🗺️ Próxima parte

**Parte 2** cobrirá, em ordem:
`RF03 (Admin de usuários)` → `RNF03 (Validação global)` → `RNF05 (Paginação)` →
`RF07 parcial (status + state machine do pedido, sem ainda a regra da nota
fiscal)`.
