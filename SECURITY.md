# Security Policy

## Supported Versions

| Version | Supported |
|---|---|
| `main` (v1.x) | :white_check_mark: |

## Security Architecture Highlights

- **Authentication & Authorization**: Stateless JWT access tokens + rotating refresh tokens with device/session tracking (`Active Sessions`), BCrypt password hashing, and Gateway + Service-level RBAC (`ROLE_ADMIN` on `/api/v1/admin/**`).
- **Gateway Hardening**: Security response headers (`Content-Security-Policy`, `Strict-Transport-Security`, `X-Frame-Options`, `X-Content-Type-Options`) and distributed Redis rate limiting.
- **Payment Integrity**: HMAC-SHA512 verification for VNPay callbacks, idempotency keys (`X-Idempotency-Key`) to prevent double-charge or webhook replay, and `SettlementOutbox` durability.
- **Upload & PII Protection**: Magic-byte validation (`PNG`, `JPEG`, `GIF`, `WEBP`) on product image uploads and PII masking (`PiiMaskingUtil`) in application logs.
- **CI Security Gates**: Automated secret scanning via **Gitleaks** and container vulnerability scanning via **Trivy** on every push/PR.

## Reporting a Vulnerability

If you discover a security vulnerability, please **do not** open a public issue. Report it privately to the repository maintainer with reproduction steps and impact details so it can be patched promptly.

