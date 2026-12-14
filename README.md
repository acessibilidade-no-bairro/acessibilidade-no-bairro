<div align="center">

<img src="docs/assets/banner.png" alt="Acessibilidade no Bairro: can you get in and use it? Check before leaving home. A street with three shops: one with a ramp, one with steps and one with a single step." />

<br />
<br />

<img src="https://img.shields.io/badge/Java%2021-3A1245?style=flat-square&logo=openjdk&logoColor=FFC91F" alt="Java 21" />
<img src="https://img.shields.io/badge/Spring%20Boot%204-3A1245?style=flat-square&logo=springboot&logoColor=FFC91F" alt="Spring Boot 4" />
<img src="https://img.shields.io/badge/PostgreSQL%2018-3A1245?style=flat-square&logo=postgresql&logoColor=FFC91F" alt="PostgreSQL 18" />
<img src="https://img.shields.io/badge/React%2019-3A1245?style=flat-square&logo=react&logoColor=FFC91F" alt="React 19" />
<img src="https://img.shields.io/badge/TypeScript-3A1245?style=flat-square&logo=typescript&logoColor=FFC91F" alt="TypeScript" />
<img src="https://img.shields.io/badge/Vite-3A1245?style=flat-square&logo=vite&logoColor=FFC91F" alt="Vite" />

**[Product](PRODUCT.md)** · **[Requirements](PRODUCT.md#functional-requirements)** · **[How to run](#how-to-run)** · **[How to contribute](#how-to-contribute)** · **[Issues](https://github.com/acessibilidade-no-bairro/acessibilidade-no-bairro/issues)** · **[Board](https://github.com/orgs/acessibilidade-no-bairro/projects/1)**

</div>

## <img src="frontend/public/identidade/logo/simbolo-fundo-claro.svg" width="24" align="center" alt="" /> What it is

A collaborative neighborhood map where people rate how accessible a place is: entrance, restroom and interior circulation, each on its own instead of a single score. It answers one question: **"Will I be able to enter and use this place before leaving home?"**

It is made for people with reduced mobility and their families.

| Page | What it shows | State |
|---|---|---|
| `/` | Landing page, with a filter demo | Done, with sample data |
| `/mapa` | Places on a map and in a list | Under construction |
| `/entrar` | Sign in | Under construction |
| `/criar-conta` | Create an account | Under construction |

> [!IMPORTANT]
> The project is being built. The landing page uses **sample data** and does not talk to the API yet.

## What's here

| Folder | What it is | Stack | State |
|---|---|---|---|
| [`frontend/`](frontend) | Web app | React, TypeScript, Vite | Landing page |
| [`backend/`](backend) | REST API | Java, Spring Boot, PostgreSQL | Skeleton and error handling |
| [`.github/`](.github) | Issue templates and CI | GitHub Actions | Back-end CI only |

The scope, requirements, data model and open decisions are in **[PRODUCT.md](PRODUCT.md)**.

## How to run

```bash
git clone https://github.com/acessibilidade-no-bairro/acessibilidade-no-bairro.git
cd acessibilidade-no-bairro
```

### Front-end

Requires Node 22.22.2+, 24.15+, or 26+.

```bash
cd frontend
npm ci
npm run dev
```

The app opens at http://localhost:5173.

### API

Requires JDK 21 and Docker running.

```bash
cd backend
./mvnw spring-boot:run
```

Docker Compose starts PostgreSQL automatically, and the API opens at http://localhost:8080. To customize the database settings, copy `.env.example` to `.env` in `backend/` and set `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, `DB_HOST`, and `DB_PORT`. Details are in [`backend/README.md`](backend/README.md).

## How to contribute

Work is split into [issues](https://github.com/acessibilidade-no-bairro/acessibilidade-no-bairro/issues), tracked on the [board](https://github.com/orgs/acessibilidade-no-bairro/projects/1). Each card has a code (`FE`, `BE`, or `GERAL`) and a team tag.

| Team | Members | Takes care of |
|---|---|---|
| Full stack | Nicolas ([@AlmeidaSNicolas](https://github.com/AlmeidaSNicolas)), [@Gustavomrib](https://github.com/Gustavomrib) | Any card |
| Front-end | [@EvertonMateus129](https://github.com/EvertonMateus129) | `FE` and general cards |
| Back-end | [@joaocastro2](https://github.com/joaocastro2) | `BE` and general cards |

1. Pick a free card, add yourself to **Assignees** and move it to **Em andamento**.
2. Create one branch for the task and run the [checks](#checks) in the folder you changed.
3. Open one pull request with `Closes #number` and wait for another person to review it. This is a team agreement: GitHub does not enforce it.

New cards use the repository's issue templates.

### Checks

| Folder | Command | What it does |
|---|---|---|
| `frontend/` | `npm test` | Runs the tests |
| `frontend/` | `npm run lint` | Looks for common mistakes |
| `frontend/` | `npm run build` | Checks types and builds into `dist/` |
| `backend/` | `./mvnw verify` | Builds and runs the tests (Docker required) |
