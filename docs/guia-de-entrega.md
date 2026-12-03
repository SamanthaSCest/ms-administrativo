# Guia de entrega — Clinical API (ms-administrativo)

## 1. Objetivo e escopo

O Clinical API é o backend de uma plataforma acadêmica de gestão de clínica médica. O repositório organiza os componentes em módulos Maven e serviços independentes, com APIs HTTP/JSON, persistência relacional, autenticação centralizada e mensageria.

Esta documentação descreve o serviço administrativo (`ms-administrativo`) e a infraestrutura compartilhada que ele usa: API Gateway, módulo `common`, Keycloak e RabbitMQ. Ela cobre o que está implementado neste repositório; consulte [Componentes](#3-componentes) antes de assumir funcionalidades para uma demonstração ou implantação.

## 2. Arquitetura

```text
Aplicação cliente
       |
       | HTTP/JSON + Bearer JWT
       v
API Gateway :8080  ---- valida assinatura, validade e emissor do token
       |             ---- não autoriza permissões de negócio
       +---- /administrativo/** ----> ms-administrativo :8081 <---- /integracao (client credentials) ---- serviços consumidores
                                          | PostgreSQL                                                   (ex.: ms-agendamento)
                                          +--> Keycloak (identidade, Admin API)
                                          +--> RabbitMQ (eventos via outbox)

Keycloak :8180 (realm clinical)       RabbitMQ :5672 / painel :15672
```

O `ms-administrativo` é responsável pelos próprios dados. Outros serviços não consultam diretamente as tabelas administrativas: leem os cadastros pelas rotas `/integracao/**`, com chamadas HTTP autenticadas por client credentials. O gateway encaminha as rotas e exige um token válido; as permissões por recurso são aplicadas pelo serviço.

## 3. Componentes

| Módulo | Estado verificado | Responsabilidade / observação |
|---|---|---|
| `common` | Biblioteca implementada | Tipos comuns de erro, `BaseEntity`, utilitário de datas e provedor de token client-credentials. |
| `api-gateway` | Serviço implementado | Rota para o administrativo, validação JWT, log de requisições e health/info. |
| `ms-administrativo` | Serviço implementado | Cadastros e integrações descritos adiante; PostgreSQL, Keycloak e publicação de eventos RabbitMQ. |

Não há frontend neste repositório.

## 4. Tecnologias

| Tecnologia | Uso |
|---|---|
| Java 25 | Versão de compilação definida no Maven raiz. |
| Maven Wrapper / Maven | Build multimódulo; versões e dependências centralizadas no `pom.xml` raiz. |
| Spring Boot 3.5 | Aplicações e APIs REST. |
| Spring MVC, Spring Data JPA e Hibernate | Endpoints HTTP e persistência no serviço administrativo. |
| Flyway | Migrações versionadas; Hibernate está configurado para validar o schema, não criá-lo. |
| PostgreSQL 17 | Banco do `ms-administrativo` e persistência do Keycloak. |
| Spring Cloud Gateway | Roteamento e validação JWT no gateway. |
| Keycloak 26 | Realm `clinical`, emissão de tokens e gerenciamento de usuários, grupos e roles. |
| RabbitMQ 3.13 | Exchange de eventos administrativos. |
| Springdoc / OpenAPI | Contrato versionado e Swagger UI. |
| JUnit 5, Mockito, Spring Boot Test, MockMvc e H2 | Testes unitários e de integração sem bancos externos. |
| Testcontainers | Keycloak real em container no teste de integração com o Keycloak. |
| Docker Compose | Ambiente integrado local; imagens de serviços compiladas por Dockerfiles multi-stage. |

## 5. Funcionalidades implementadas

### 5.1 `ms-administrativo`

O módulo mantém os cadastros administrativos e oferece:

- Usuários de acesso, grupos, autenticação contextual (`/auth/me`) e RBAC.
- Funcionários e médicos, com sincronização de usuários com Keycloak.
- Pacientes, responsáveis legais, endereço, validação de CPF/CNPJ e consentimento LGPD.
- Especialidades, convênios, salas, insumos e procedimentos/exames.
- Vínculos paciente-convênio, custos médicos e disponibilidades/agenda.
- Endpoints de leitura para integração de outros serviços, com CPF mascarado nos resumos.
- Ativação/inativação lógica em entidades suportadas, auditoria, eventos e publicação via outbox.

O modelo de domínio detalhado, regras de negócio, papéis, entidades e eventos está no [README do módulo administrativo](../ms-administrativo/README.md). O modelo visual está em `ms-administrativo/docs/diagrama-classes-v4.pdf` e o fonte editável em `ms-administrativo/docs/diagrama-classes-v4.drawio`.

### 5.2 `api-gateway`

Encaminha `/administrativo/**` para o administrativo, removendo o prefixo antes do encaminhamento. Exige JWT válido nas rotas protegidas. Não decide se o usuário tem permissão para uma operação específica: essa decisão é responsabilidade do administrativo.

### 5.3 `common`

Contém componentes compartilhados pequenos, não regras de negócio: `BaseEntity` (id e datas), exceções HTTP comuns, `ErrorResponse`/`BaseExceptionHandler`, `ClientCredentialsTokenProvider` e utilitário de datas.

## 6. APIs e contratos

O contrato OpenAPI é a referência para payloads, parâmetros, permissões e respostas: [`openapi-administrativo.yaml`](../ms-administrativo/src/main/resources/static/contract/openapi-administrativo.yaml).

| Área | Rotas principais |
|---|---|
| Autenticação e administração de acesso | `/auth/me`, `/usuarios`, `/usuarios/{id}`, `/usuarios/{id}/status`, `/grupos` |
| Pessoas e equipe | `/funcionarios`, `/medicos`, `/pacientes`, `/responsaveis` — CRUD, paginação e buscas descritas no contrato |
| Cadastros de apoio | `/especialidades`, `/convenios`, `/salas`, `/insumos`, `/procedimentos` |
| Operação clínica | `/custos-medicos`, `/custos-medicos/vigente`, `/disponibilidades`, `/disponibilidades/agenda` |
| Vínculos de convênio | `/pacientes/{pacienteId}/convenios` |
| Integração com outros serviços | `/integracao/**` |

As coleções usam paginação Spring (`page`, `size`, `sort`) quando indicado pelo contrato. O contrato também define busca por POST para critérios com dados pessoais e a rota de alteração de status `PATCH /{recurso}/{id}/status`.

Swagger UI: <http://localhost:8081/swagger-ui.html>

O contrato e a interface Swagger também podem ser acessados pelo gateway em `/administrativo/contract/...` e `/administrativo/swagger-ui.html`.

### Respostas de erro

- O `ms-administrativo` retorna `ProblemDetail` (RFC 9457), acrescentando `codigo`; erros de validação incluem `campos`.
- Em geral: 400 validação/requisição inválida, 401 token ausente ou inválido, 403 permissão insuficiente, 404 recurso ausente, 409 conflito, 422 regra de negócio e 503 dependência indisponível. A operação específica e o contrato definem os status possíveis.

## 7. Autenticação e autorização

O realm Keycloak é versionado em [`realm-clinical.json`](../keycloak/realm-clinical.json). No ambiente local, é importado na primeira inicialização do volume do Keycloak. Mudanças posteriores no arquivo não chegam sozinhas a um Keycloak já criado: aplique-as pelo console (`http://localhost:8180`) ou recrie o volume `postgres-keycloak-data`.

- Usuários humanos: funcionários e médicos; o CPF é usado como login. Pacientes são cadastros e não possuem login.
- Autenticação: Keycloak emite JWT; gateway e serviço administrativo validam emissor, assinatura e validade. O administrativo também valida a audiência: o `aud` precisa conter `ms-administrativo`, e um token emitido para outro destino recebe 401. Os clients que chamam a API (`clinical-web` e `ms-agendamento`) têm o mapper `audiencia-ms-administrativo` no realm, que garante o `aud` mesmo para usuário sem roles; um client novo que precise chamar a API precisa do mesmo mapper.
- Chamadas ao Keycloak: o administrativo fala com o Keycloak de forma síncrona (cadastro, alteração e ativação de funcionários e médicos, consulta de grupos), com timeout de 2 s para conectar e 5 s para responder (`KEYCLOAK_CONNECT_TIMEOUT` e `KEYCLOAK_READ_TIMEOUT`). Se o Keycloak estiver fora do ar ou lento, a requisição responde 503 sem gravar nada.
- Autorização: roles do client `ms-administrativo` são atribuídas via grupos, conforme a matriz de acesso no contrato OpenAPI e no README administrativo.
- Serviço para serviço: os serviços consumidores (ex.: `ms-agendamento`) obtêm token via `client_credentials` com o próprio client e chamam as rotas `/integracao` do administrativo com Bearer token. A service account de cada um recebe só as permissões de leitura necessárias.
- O gateway permite endpoints de saúde e documentação e exige autenticação nas demais rotas. CORS preflight `OPTIONS` é público.
- A configuração Compose usa `start-dev` no Keycloak: é apropriada ao desenvolvimento local, não uma configuração pronta para produção.

Nunca versionar `.env`, tokens, senhas ou segredos. Para outros ambientes, fornecer credenciais pelo gestor de segredos/ambiente de execução e revisar hostname, TLS, políticas de senha, CORS e persistência.

## 8. Persistência, migrações e eventos

| Componente | Banco / esquema |
|---|---|
| `ms-administrativo` | PostgreSQL, banco `clinical_administrativo`, host `localhost:5433`. |
| Keycloak | PostgreSQL isolado (`postgres-keycloak`), sem porta publicada no host pelo Compose. |

As migrações Flyway ficam em `ms-administrativo/src/main/resources/db/migration`, com padrão `V<n>__descricao.sql` (V1–V16). Não altere migrações já aplicadas em ambientes persistentes: crie uma nova versão. Volumes Compose preservam dados; `docker compose down -v` remove-os e deve ser usado apenas quando essa perda for intencional.

O administrativo grava eventos na outbox junto à transação de negócio e um publicador os envia ao RabbitMQ, exchange topic `adm.events`. O evento contém envelope versionado, tipo, origem, id agregado e dados de resumo. O detalhe dos tipos e roteamento está no README administrativo.

## 9. Pré-requisitos e configuração local

- JDK 25 disponível (`java -version`).
- Docker Desktop com Compose v2 ativo.
- Git para obter o repositório.

O Maven Wrapper está incluído (`mvnw.cmd` no Windows e `mvnw` em sistemas Unix). O build local deve usar JDK compatível com Java 25.

1. Na raiz, copie `.env.example` para `.env` e substitua todos os valores de exemplo por credenciais locais.
2. Não compartilhe nem faça commit do `.env`.
3. O Compose lê o `.env` automaticamente. Os serviços também podem importá-lo ao executar localmente, conforme o `application.yml`.

As principais variáveis são as credenciais dos bancos, RabbitMQ e Keycloak; segredos dos clients `ms-administrativo` e `ms-agendamento`; e `KEYCLOAK_CLINICAL_ADMIN_PASSWORD`. A lista completa e a finalidade de cada variável estão em [`.env.example`](../.env.example). Não use os valores de exemplo como credenciais reais.

## 10. Compilar, testar e executar

### Build e testes

Na raiz do repositório, no PowerShell:

```powershell
.\mvnw.cmd -pl ms-administrativo -am verify
```

O comando compila o administrativo e os módulos de que ele depende (`common`) e executa os testes. Testes usam H2/mocks conforme os perfis de teste e não dependem de subir os bancos ou o Keycloak pelo Compose. A exceção é o `KeycloakRealIntegrationTest`, que sobe um Keycloak próprio num container (Testcontainers) e por isso precisa do Docker rodando; sem Docker, ele é pulado. O módulo configura JaCoCo para relatório em `ms-administrativo/target/site/jacoco/index.html` e exige cobertura mínima de 70% das linhas no pacote de serviços durante `verify`.

Para validar o reactor inteiro, como faz o CI, use `.\mvnw.cmd clean verify`.

### Ambiente integrado Docker Compose

Para subir o administrativo com o PostgreSQL, o Keycloak e o RabbitMQ:

```powershell
docker compose up -d --build ms-administrativo
docker compose ps
docker compose logs -f ms-administrativo
```

Para acessar pelo gateway, use `docker compose up -d --build api-gateway`. No Compose, o gateway depende de todos os serviços para os quais ele encaminha requisições, então esse comando também sobe os demais serviços do repositório.

Quando o serviço estiver pronto, acesse o Swagger acima. Para parar sem apagar os dados:

```powershell
docker compose down
```

**Atenção:** para apagar também bancos, usuários do Keycloak e demais dados persistidos:

```powershell
docker compose down -v
```

Portas locais padrão: gateway 8080, administrativo 8081, Keycloak 8180, PostgreSQL administrativo 5433, AMQP 5672 e painel RabbitMQ 15672. A porta HTTP do gateway pode ser alterada com `GATEWAY_PORT`.

### Rodar o serviço pela IDE

Suba as dependências no Docker:

```powershell
docker compose up -d postgres-administrativo postgres-keycloak keycloak rabbitmq
```

Em terminais separados, execute:

```powershell
.\mvnw.cmd install -DskipTests
.\mvnw.cmd -pl ms-administrativo spring-boot:run
.\mvnw.cmd -pl api-gateway spring-boot:run
```

O gateway é opcional: o administrativo responde direto em `http://localhost:8081`. O `install` inicial disponibiliza o módulo `common` no repositório Maven local, necessário ao executar um único módulo fora do reactor. O serviço lê credenciais do ambiente ou do `.env`. Para conexões feitas da IDE, as URLs padrão usam `localhost` e as portas publicadas acima.

## 11. Fluxo básico para demonstração

1. Inicie o Compose e obtenha um token do realm `clinical` (para desenvolvimento, o usuário administrador do realm).
2. Autorize no Swagger do administrativo ou envie `Authorization: Bearer <token>`.
3. Cadastre uma especialidade, um médico associado e um paciente.
4. Cadastre um funcionário com cargo e senha; faça login no Keycloak com o CPF e a senha dele e confira os grupos e as permissões em `GET /auth/me`.
5. Cadastre custos e disponibilidades do médico e consulte a agenda resultante e os resumos de `/integracao`.

Os nomes dos campos, corpos de requisição, permissões e status HTTP devem ser obtidos no contrato OpenAPI; não reutilize dados clínicos reais na demonstração.

## 12. Testes e qualidade

- Testes unitários isolam serviços e colaboradores com Mockito.
- Testes de integração do serviço usam Spring Boot Test/MockMvc e banco H2.
- Há testes de segurança (RBAC e gateway), do provedor de token client credentials (`common`) e de validação do contrato OpenAPI.
- Integração real com o Keycloak: o `KeycloakRealIntegrationTest` usa a mesma imagem do Compose e o `realm-clinical.json` (Testcontainers) e cobre login real, roles, validação do `aud`, criação/inativação/remoção de usuários pela Admin API, compensação quando o banco desfaz a transação, client credentials de um serviço consumidor (`ms-agendamento`) e Keycloak travado respondendo 503 dentro do timeout.
- Para testar após alterações, execute `.\mvnw.cmd -pl ms-administrativo -am verify`.
- CI: o GitHub Actions (`.github/workflows/ci.yml`) roda `./mvnw verify` com Java 25 em todo pull request e em todo push na `main`, incluindo os testes com Testcontainers.

Cobertura de testes não substitui verificação operacional de Compose, migrações ou integração real com RabbitMQ.

## 13. Estrutura do repositório

```text
pom.xml                         Parent Maven e lista dos módulos
common/                         Tipos e utilitários compartilhados
api-gateway/                    Gateway reativo, segurança e rotas
ms-administrativo/              Serviço administrativo, migrations, contrato e testes
keycloak/                       Export/import do realm clinical
docker-compose.yml              Infraestrutura local integrada
docs/                           Documentação geral de entrega
```

Os diretórios `target/` são artefatos locais gerados pelo Maven, não fontes de referência.

## 14. Operação e diagnóstico

- Estado dos containers: `docker compose ps`.
- Logs: `docker compose logs -f <servico>`; serviços expõem health em `/actuator/health`.
- O gateway disponibiliza health/info e, conforme sua configuração, dados de rotas do Gateway em Actuator.
- Falha de autenticação: confirme que o Keycloak está saudável, realm `clinical` foi importado e o token tem issuer `http://localhost:8180/realms/clinical`. No administrativo, confirme também que o `aud` do token contém `ms-administrativo` (falta do mapper `audiencia-ms-administrativo` no client usado).
- `ms-administrativo` retorna 503 em cadastro, alteração ou ativação de funcionário/médico quando o Keycloak está fora do ar ou não responde no timeout; verifique `docker compose ps` e os logs do Keycloak.
- Falha de conexão ao banco: confirme credenciais no `.env`, porta e estado dos containers. Mudanças nas credenciais de inicialização não alteram usuários já gravados em volumes existentes.
- As portas host podem estar ocupadas por outros processos; ajuste a publicação no Compose sem alterar as portas internas entre containers.

## 15. Limitações e próximos passos

- Há CI (build e testes no GitHub Actions), mas não há frontend, deploy automatizado (CD), configuração de nuvem ou manifesto Kubernetes neste repositório.
- Para disponibilização fora do ambiente acadêmico local, é necessário preparar configuração de produção, gestão de segredos, TLS, observabilidade, backups, políticas de retenção e validação operacional.
- Atualizações de API devem manter o contrato OpenAPI coerente com implementação e testes.

## 16. Referências do projeto

- [README do módulo administrativo](../ms-administrativo/README.md) — regras detalhadas, entidades, RBAC, LGPD, integrações e eventos.
- [Contrato OpenAPI administrativo](../ms-administrativo/src/main/resources/static/contract/openapi-administrativo.yaml).
- [Diagrama de classes PDF](../ms-administrativo/docs/diagrama-classes-v4.pdf) e [arquivo editável Draw.io](../ms-administrativo/docs/diagrama-classes-v4.drawio).
- [Documento de divisão de tarefas](../ms-administrativo/docs/MS-ADM-divisao-tarefas.pdf).
