# Supercoder engineering conventions

Build the working collaboration foundation: accounts, workspaces, projects, membership, tasks, one-level subtasks, persistent human discussion. Agent execution, sandbox orchestration, Git sync and PR automation are later phases.

## Architecture

- Java 21 and the Spring Boot version pinned in `apps/scplatform/pom.xml`. Verify version-specific APIs rather than copying older Spring examples.
- Modular monolith: `identity`, `collaboration`, `task`. Within each module use `interfaces`, `application`, `domain`, `infrastructure`.
- Domain code has no Spring, HTTP, MyBatis or SQL dependencies. Put invariants on domain models. Applications orchestrate transactions through repository interfaces; MyBatis-Plus adapters own persistence.
- Use separate DOs and BaseMapper interfaces under each module's `infrastructure/data` and `infrastructure/mapper`. Use Lambda Wrappers for simple CRUD and Mapper XML for joins, compound membership keys and row locks. Keep schema changes in Flyway; never expose DOs or Mapper interfaces through controllers.
- Keep nullable-field update strategies explicit. Issue edits use the optimistic lock plugin; acceptance/archive and number allocation still require application transaction and row-lock rules. Pagination plugins do not replace authorization or cursor filtering.
- Query projections may use typed records; do not return arbitrary maps for core business objects. Avoid speculative interfaces, event buses or microservices.
- React + TypeScript strict mode, feature-oriented modules, TanStack Query for server state. Keep shared UI, API client and hooks separate. Never put credentials or authoritative business data in localStorage.
- WSL Docker owns middleware. Default development database is PostgreSQL 16. H2 is test-only. Do not modify unrelated running containers.

## Quality

- Apply the installed `clean-code`, `java-architect`, `spring-boot-engineer`, `architecture-patterns`, `react-expert`, `typescript-pro`, `vercel-react-best-practices`, and `code-reviewer` skills when relevant. Skills provide guidance; this project's stack and authorized scope take precedence over example defaults.
- Prefer clear names, one responsibility per module/component, normal formatting and early returns. Keep behavior visible. Do not compress multiple operations onto one line or add abstraction only to satisfy a pattern.
- Validate mutating DTOs. Keep controllers thin. Use constructor injection, domain exceptions and parameterized SQL.
- Check server-side membership for every resource. Workspace membership does not grant project access. Preserve last-admin, assignment, one-level subtask, explicit parent acceptance, version-conflict and idempotent-message rules.
- Use BCrypt, HttpOnly session cookies and CSRF protection. Do not add default passwords or commit `.env`.
- Test observable business behavior, authorization boundaries and meaningful concurrent cases. Domain tests must run without a database. HTTP tests use isolated H2 by default and can target an isolated PostgreSQL test database.
- Frontend remains dark by default. Body/chat text 16px; compact task headers; preserve right context panel and collapsible subtasks. Provide loading, error and empty states; label inputs accessibly.

## Commands

- Backend: `cd apps/scplatform; ./mvnw.cmd test` and `./mvnw.cmd package`.
- Frontend: `cd apps/scweb; npm ci; npm run lint; npm run build`.
- Middleware from repository root: `./scripts/start-infra.ps1`.
- Start development in separate terminals with `./scripts/start-backend.ps1` and `./scripts/start-web.ps1`.
