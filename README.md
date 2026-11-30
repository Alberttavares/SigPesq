# SIGPESQ — Sistema de Gestão de Pesquisa Acadêmica

Aplicação full-stack para gerenciamento de projetos de pesquisa acadêmica, participantes, financiamentos, produções científicas e seus respectivos vínculos institucionais.

O projeto foi arquitetado com foco em **SQL primitivo** (ANSI puro no MariaDB, sem `AUTO_INCREMENT`, `ENUM` ou recursos específicos de ORM), persistência via **Spring JDBC (`JdbcTemplate`)** e tipagem estrita no front-end com **Next.js e TypeScript**.

---

## Tecnologias Utilizadas

### Back-end
* **Java 21** & **Spring Boot 3**
* **Spring JDBC (`JdbcTemplate`)** — consultas e comandos SQL nativos com controle transacional explícito (`@Transactional`)
* **Spring Security Crypto** — hashing de senhas com `BCryptPasswordEncoder`
* **Jakarta Bean Validation** — validações customizadas (`@CpfValido` com cálculo de Módulo 11 e `@Pattern` para domínios `CHAR(1)`)
* **Datafaker** — população automática de dados iniciais para desenvolvimento (`DatabaseSeeder` isolado com `@Profile("!test")`)

### Banco de Dados
* **MariaDB** — modelagem relacional em SQL primitivo com integridade controlada na camada de aplicação

### Front-end
* **Next.js** (App Router) & **TypeScript**
* **Tailwind CSS**
* **Axios** — cliente HTTP centralizado (`apiClient`) com injeção de `X-Solicitante-Cpf` e interceptor de sessão

### Testes
* **JUnit 5**, **Mockito**, **MockMvc** e **Spring Boot Test** (`@Transactional` com rollback automático em banco isolado `sigpesq_test`)

---

## Arquitetura e Modelagem do Banco de Dados

O banco de dados é composto por **7 tabelas** (4 entidades principais e 3 tabelas associativas):

| Categoria | Tabela | Chave Primária | Geração de PK |
| :--- | :--- | :--- | :--- |
| **Entidade** | `participante` | `cpf` (`CHAR(11)`) | Natural (CPF limpo) |
| **Entidade** | `projeto` | `codigo` (`VARCHAR`) | Natural |
| **Entidade** | `financiamento` | `id_financiamento` (`INT`) | Manual (`COALESCE(MAX(id), 0) + 1`) |
| **Entidade** | `producao_cientifica` | `id_producao` (`INT`) | Manual (`COALESCE(MAX(id), 0) + 1`) |
| **Associativa** | `vinculo_participacao_projeto` | `(codigo_projeto, cpf_participante)` | Composta |
| **Associativa** | `vinculo_financiamento_projeto` | `id_vinculo_financiamento` (`INT`) | Manual (`COALESCE(MAX(id), 0) + 1`) |
| **Associativa** | `vinculo_participante_producao` | `(cpf_participante, id_producao)` | Composta |

### Padrões de SQL Primitivo Adotados

1. **Domínios em `CHAR(1)`:**
   Todos os campos categóricos utilizam códigos de 1 caractere validados por `CHECK` no banco, `@Pattern` nos DTOs e dicionários de exibição no front-end:
   * **`participante.tipo`:** `D` (Administrador), `P` (Docente), `A` (Discente), `T` (Técnico)
   * **`projeto.situacao`:** `E` (Em andamento), `C` (Concluído), `K` (Cancelado)
   * **`vinculo_financiamento_projeto.tipo_apoio`:** `T` (Total), `P` (Parcial)
   * **`ativo` (todas as 7 tabelas):** `S` (Ativo), `N` (Excluído logicamente)

2. **Soft Delete (`ativo CHAR(1) NOT NULL DEFAULT 'S'`):**
   * Nenhuma remoção executa `DELETE` físico; os repositórios executam `UPDATE <tabela> SET ativo = 'N' WHERE <chave> = ? AND ativo = 'S'`.
   * Todas as consultas de listagem, busca, `JOIN`s, login e validação de solicitante filtram `ativo = 'S'`.
   * Nas tabelas de PK sequencial manual, o cálculo `COALESCE(MAX(id_...), 0) + 1` considera todos os registros (inclusive `ativo = 'N'`) para impedir colisão de chave primária.
   * Nas tabelas de PK natural ou composta, reinserir um registro previamente desativado (`ativo = 'N'`) reativa a linha existente via `UPDATE ... SET ativo = 'S'`.

3. **Valores Monetários em `FLOAT`:**
   * `financiamento.valor_total` (`FLOAT NOT NULL`) e `vinculo_financiamento_projeto.valor_apoio` (`FLOAT NULL DEFAULT NULL`) são mapeados como `Double` no Java, utilizando `rs.getObject("valor_apoio", Double.class)` nos `RowMapper`s para preservar valores `NULL`.

---

## Regras de Negócio e Segurança

* **Validação de CPF (`@CpfValido`):** Remove pontuações e valida tamanho (11 dígitos), rejeição de sequências repetidas e dígitos verificadores (Módulo 11).
* **Coordenação de Projetos (`RN02`):** Apenas participantes ativos com perfil `Docente` (`P`) podem ser atribuídos como coordenadores de um projeto.
* **Autenticação e Controle de Acesso (`X-Solicitante-Cpf`):**
  * O login (`POST /api/auth/login`) valida o CPF ativo (`ativo = 'S'`) e compara a senha via BCrypt.
  * Operações protegidas exigem o cabeçalho `X-Solicitante-Cpf`. Caso o usuário logado seja desativado durante a sessão, a API responde `401 Unauthorized` e o interceptor do front-end encerra a sessão automaticamente.
  * Apenas usuários `Administrador` (`D`) podem cadastrar ou alterar outros administradores.
* **Integridade Referencial Lógica (`@Transactional`):**
  * **Excluir `Participante`:** bloqueado com erro de conflito (`409` / `422`) caso coordene algum projeto ativo; caso contrário, inativa o participante e propaga `ativo = 'N'` para `vinculo_participacao_projeto` e `vinculo_participante_producao`.
  * **Excluir `Projeto`:** propaga `ativo = 'N'` em cascata para `producao_cientifica`, `vinculo_participacao_projeto`, `vinculo_financiamento_projeto` e `vinculo_participante_producao`.
  * **Excluir `Financiamento` ou `ProducaoCientifica`:** inativa em cascata os respectivos vínculos associativos.

---

## Endpoints Principais da API (`/api`)

| Recurso | Base URL | Operações |
| :--- | :--- | :--- |
| **Autenticação** | `/api/auth/login` | `POST` (autenticação por CPF e senha) |
| **Participantes** | `/api/participantes` | `GET`, `POST`, `PUT /{cpf}`, `DELETE /{cpf}` |
| **Projetos** | `/api/projetos` | `GET`, `POST`, `PUT /{codigo}`, `DELETE /{codigo}` |
| **Financiamentos** | `/api/financiamentos` | `GET`, `POST`, `PUT /{id}`, `DELETE /{id}` |
| **Produções Científicas** | `/api/producoes` | `GET`, `POST`, `PUT /{id}`, `DELETE /{id}` |
| **Participação em Projetos** | `/api/vinculos-projeto` | `GET`, `GET /projeto/{codigo}`, `POST`, `PUT /{codigo}/{cpf}`, `DELETE /{codigo}/{cpf}` |
| **Financiamento de Projetos** | `/api/vinculos-financiamento` | `GET`, `POST`, `PUT /{id}`, `DELETE /{id}` |
| **Autoria de Produções** | `/api/vinculos-producao` | `GET`, `POST`, `PUT /{cpf}/{idProducao}`, `DELETE /{cpf}/{idProducao}` |

---

## Como Executar o Projeto

### Pré-requisitos
* **Java 21** e **Maven 3.9+**
* **Node.js 20+** e **npm**
* **MariaDB 10.11+**

### 1. Configurar o Banco de Dados (MariaDB)
Crie os bancos de aplicação (`sigpesq`) e de testes (`sigpesq_test`):

```bash
mariadb -u root -p -e "CREATE DATABASE IF NOT EXISTS sigpesq CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
mariadb -u root -p -e "CREATE DATABASE IF NOT EXISTS sigpesq_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
```

Carregue o DDL em ambos os schemas:

```bash
mariadb -u root -p sigpesq < backend/src/main/resources/schema.sql
mariadb -u root -p sigpesq_test < backend/src/main/resources/schema.sql
```

### 2. Iniciar o Back-end (Spring Boot)
Configure as credenciais do banco em `backend/src/main/resources/application.properties` e inicie a API:

```bash
cd backend
mvn spring-boot:run
```

A API estará disponível em `http://localhost:8080/api`. Na primeira execução, o `DatabaseSeeder` popula dados de exemplo e cria o usuário administrador padrão:
* **CPF:** `11144477735`
* **Senha:** `adminadmin`

### 3. Iniciar o Front-end (Next.js)
Em outro terminal, instale as dependências e suba o servidor de desenvolvimento:

```bash
cd frontend
npm install
npm run dev
```

Acesse `http://localhost:3000`.

---

## Executando os Testes

### Back-end (JUnit 5 + Mockito + Integração MariaDB)
Certifique-se de que o banco `sigpesq_test` esteja criado com o schema atualizado e configurado em `backend/src/test/resources/application-test.properties`:

```bash
cd backend
mvn test -Dspring.profiles.active=test
```

Os testes de integração utilizam `@Transactional` para realizar rollback automático após cada método, mantendo o banco `sigpesq_test` limpo entre execuções.

### Verificação de Build e Tipagem do Front-end

```bash
cd frontend
npx tsc --noEmit
npm run build
```
