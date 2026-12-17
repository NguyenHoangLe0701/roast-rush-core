# Contributing to RoastRush

Thank you for your interest in contributing to **RoastRush**!

## Development Workflow

1. Fork the repository and create a feature branch from `main` (e.g., `feat/my-feature` or `fix/my-bugfix`).
2. Follow the **Clean Architecture / DDD** boundaries inside `service/*` (`domain`, `application`, `infrastructure`, `interfaces`).
3. Keep shared DTOs, exceptions, and MDC filters in `service/common-lib`.
4. Verify both Backend and Frontend checks pass before opening a Pull Request:
   ```bash
   # Backend tests
   cd service
   ./mvnw -B test

   # Frontend type-check & production build
   cd ../frontend
   npx tsc --noEmit && npm run build
   ```

## Commit Message Convention

We follow Conventional Commits (e.g., `feat(scope): ...`, `fix(scope): ...`, `chore(scope): ...`, `docs(scope): ...`).

## Pull Request Checklist

- [ ] No secrets, API keys, or `.env` files committed (validated by Gitleaks).
- [ ] All backend unit/integration tests and frontend builds pass.
- [ ] Database schema changes include a new Flyway migration script (`V*__*.sql`).

