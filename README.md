# Acessibilidade no Bairro

> **Rascunho.** Itens marcados como **a definir**, **a confirmar** ou **provisório** ainda podem mudar. Por enquanto só existem a página inicial do front-end e o esqueleto do back-end.

## O problema

Pessoas com deficiência não sabem quais lugares são acessíveis. A dúvida prática é: **"vou conseguir entrar e usar esse lugar, antes de sair de casa?"**

**Público:** pessoas com mobilidade reduzida e suas famílias.

## A proposta

Um mapa colaborativo do bairro, com avaliações de rampas, banheiros e acesso. A informação é detalhada por critério, em vez de uma nota geral.

Referências a estudar: Wheelmap e a etiqueta `wheelchair` do OpenStreetMap.

## Escopo do MVP (30 dias)

### Dentro
- Mapa e lista de lugares
- Cadastro de usuário e login
- Cadastro de lugares
- Avaliações por critério
- Filtros por categoria e critério

### Fora
- Fotos
- Rotas acessíveis
- Aplicativo nativo
- Painel de moderação

## Requisitos funcionais

| ID | Requisito |
|---|---|
| RF01 | Ver os lugares no mapa e em lista, sem login |
| RF02 | Criar conta e entrar |
| RF03 | Cadastrar um lugar (nome, categoria, ponto no mapa) |
| RF04 | Avaliar entrada/rampa, banheiro e circulação interna, com comentário |
| RF05 | Ver o detalhe do lugar, com o resumo das avaliações |
| RF06 | Filtrar por categoria e critério |
| RF07 | Editar ou apagar a própria avaliação |

## Regras de negócio

- **RN01:** cada critério aceita **sim**, **parcial**, **não** ou **não sei**.
- **RN02:** cada usuário tem no máximo uma avaliação por lugar.
- **RN03:** só usuários autenticados cadastram lugares e avaliam.
- **RN04:** só o autor edita ou apaga a sua avaliação.
- **RN05:** a data da visita é exibida, porque a acessibilidade de um lugar pode mudar.

## Requisitos não funcionais

- **Acessibilidade:** meta WCAG 2.2 AA, com uso por teclado e leitor de tela, contraste adequado e nenhum estado indicado só por cor.
- **Privacidade:** não guardar qual deficiência a pessoa tem. É dado de saúde, categoria especial no RGPD.
- **Responsividade:** funcionar bem no celular.
- **Custo:** usar apenas opções gratuitas.
- **Qualidade:** testes automatizados, incluindo os caminhos de falha.

## Tecnologias (proposta, a confirmar)

| Camada | Tecnologia | Motivo |
|---|---|---|
| Back-end | Java 21, Spring Boot, Spring Security | Base sólida para API REST e autenticação |
| Banco de dados | PostgreSQL, Flyway | Banco relacional com esquema versionado |
| Front-end | React, TypeScript | Tipagem e componentes reutilizáveis |
| Mapa | Leaflet, OpenStreetMap | Gratuito e sem chave; exige atribuição e respeito à política de uso dos tiles |
| Testes | JUnit 5, Mockito, Testcontainers | Testes unitários e contra um PostgreSQL real |
| Ambiente e API | Docker Compose, springdoc (OpenAPI) | Ambiente igual para a equipe e contrato documentado |

## Hospedagem (a discutir)

Ainda não está decidido se o projeto será hospedado. Ponto para a reunião de **segunda, 14/12, às 18:30 (horário de Brasília)**.

| Parte | Opção inicial | Atenção no plano gratuito |
|---|---|---|
| Front-end | Vercel | O plano Hobby não faz deploy de repositório **privado** de uma organização do GitHub (relatos na comunidade da Vercel) |
| Back-end | Render | O serviço dorme após 15 minutos sem acesso e leva cerca de 1 minuto para voltar |
| Banco de dados | Neon (PostgreSQL gerenciado) | Conferir os limites atuais do plano gratuito |

### Banco de dados
- **Desenvolvimento:** PostgreSQL em contêiner, com Docker Compose, igual para toda a equipe.
- **Ambiente hospedado:** PostgreSQL no Neon.
- **Esquema:** as mesmas migrações do Flyway são aplicadas nos dois.

Para decidir:
- Vamos hospedar já no MVP ou só rodar localmente no começo?
- O repositório da organização será público ou privado?

## Equipe

| Integrante | Time |
|---|---|
| Nicolas ([@AlmeidaSNicolas](https://github.com/AlmeidaSNicolas)) | full stack |
| [@Gustavomrib](https://github.com/Gustavomrib) | full stack |
| [@EvertonMateus129](https://github.com/EvertonMateus129) | front-end |
| [@joaocastro2](https://github.com/joaocastro2) | Back-end |

Cada card tem um código (`FE`, `BE` ou `GERAL`) e a tag do time. Quem é de um time pega os cards do seu time e os gerais; o full stack pega qualquer um. Card novo usa os modelos de issue do repositório.

## Exigências do Accelera Dev

| Item | Situação |
|---|---|
| Template | **A confirmar** |
| Stack obrigatória | **A confirmar** |
| Entregas e prazos | Sem datas determinadas. A equipe trabalha com a meta de **1 mês** |

## Modelo de dados (DER)

Primeira versão, para validar com a equipe.

```mermaid
erDiagram
    USUARIO ||--o{ LUGAR : cadastra
    USUARIO ||--o{ AVALIACAO : faz
    LUGAR ||--o{ AVALIACAO : recebe
    USUARIO {
        bigint id PK
        varchar nome
        varchar email UK
        varchar senha_hash
    }
    LUGAR {
        bigint id PK
        varchar nome
        varchar categoria
        decimal latitude
        decimal longitude
        bigint criado_por_id FK
    }
    AVALIACAO {
        bigint id PK
        bigint usuario_id FK
        bigint lugar_id FK
        varchar entrada
        varchar banheiro
        varchar circulacao
        varchar comentario "opcional"
        date data_visita
    }
```

### Restrições
- `email` é único.
- O par (`usuario_id`, `lugar_id`) é único em `AVALIACAO` (RN02).
- `entrada`, `banheiro` e `circulacao` aceitam só SIM, PARCIAL, NAO ou NAO_SEI (RN01).
- Todos os campos são obrigatórios, menos `comentario`.

### Decisões
- **Critérios como colunas:** são três e fixos no MVP, e o filtro fica mais simples. Se surgirem critérios novos com frequência, vale separar em uma tabela própria.
- **Categoria como texto:** a lista de categorias ainda está **a definir**.
- **Resumo do lugar calculado, não guardado:** evita dados desatualizados. A regra de cálculo, usada também no filtro, está **a definir**.

## Formato de erro da API

Os erros tratados pela API usam o `ProblemDetail` ([RFC 9457](https://www.rfc-editor.org/rfc/rfc9457)), com o tipo de conteúdo `application/problem+json`.

| Campo | Conteúdo |
|---|---|
| `status` | Código HTTP |
| `title` | Nome do status |
| `detail` | Descrição do erro |
| `errors` | Só em erro de validação: lista com `field` e `message` |

Recurso inexistente (404):

```json
{
  "status": 404,
  "title": "Not Found",
  "detail": "Place not found"
}
```

Dados inválidos (400):

```json
{
  "status": 400,
  "title": "Bad Request",
  "detail": "Invalid request content.",
  "errors": [
    { "field": "name", "message": "must not be blank" }
  ]
}
```

Ainda **não** seguem este formato: as respostas 401 e 403 do Spring Security e os erros inesperados (500).

## Estrutura

Monorepo: `frontend/` (React e TypeScript, com Vite) e `backend/` (Java 21 e Spring Boot 4, com Maven).

## Como rodar

Clone o repositório e entre na pasta do projeto:

```bash
git clone https://github.com/acessibilidade-no-bairro/acessibilidade-no-bairro.git
cd acessibilidade-no-bairro
```

Front-end, com Node 22.22.2+, 24.15+ ou 26+:

```bash
cd frontend
npm ci
npm run dev
```

O app abre em http://localhost:5173. Para verificar antes de um PR: `npm test`, `npm run lint` e `npm run build`.

Back-end, com JDK 21 e o Docker aberto:

```bash
cd backend
./mvnw spring-boot:run
```

O Docker Compose sobe o PostgreSQL sozinho e a API abre em http://localhost:8080. Para os testes: `./mvnw verify`.

Por enquanto o Spring Security bloqueia todas as rotas. O usuário é `user` e a senha aparece no log.

## Próximos passos

1. Apresentar a proposta à equipe.
2. Validar requisitos e DER.
3. Confirmar template e stack obrigatória com o Accelera Dev.
4. Definir papéis, divisão do front-end, categorias e regra do resumo.
