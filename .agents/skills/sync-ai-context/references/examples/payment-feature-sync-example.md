# Example: Syncing `docs/ai-context/` After Implementing a `payment` Feature

This example illustrates how to apply the `sync-ai-context` skill incrementally when a new feature (such as VNPay Payment) is added on a feature branch (e.g., `feat/CH-90-payment-vnpay`).

## 1. Hypothetical Changed Files on Branch
```text
backend/pom.xml
backend/api-gateway/src/main/resources/application.properties
backend/payment/pom.xml
backend/payment/src/main/java/com/coursehub/payment/controller/PaymentController.java
backend/payment/src/main/java/com/coursehub/payment/entity/PaymentEntity.java
backend/payment/src/main/resources/db/migration/V1__create_payments_table.sql
frontend/src/api/paymentApi.ts
frontend/src/dtos/payment.dto.ts
frontend/src/views/student/CheckoutView.vue
frontend/src/router/student-router.ts
```

## 2. Targeted Updates Per Document

- **`docs/ai-context/project-overview.md`**:
  - Add `backend/payment` (`8086`) to *Major Modules* and move it from *Planned* to *Implemented*.
  - Add Flyway version (if added in `backend/payment/pom.xml`) to *Backend Tech Stack*.
- **`docs/ai-context/architecture.md`**:
  - Add `/api/payments/** -> backend/payment (8086)` to the architecture diagram and runtime routing list.
  - Document VNPay redirect + IPN webhook flow if implemented.
- **`docs/ai-context/backend-architecture.md`**:
  - Add section `2.5 backend/payment` detailing packages, request flow (`POST /api/payments` → `PaymentService` → `PaymentRepository` → Oracle DB), and auth rules (Bearer JWT for checkout vs HMAC signature check for VNPay webhook).
- **`docs/ai-context/database-schema.md`**:
  - Document `PAYMENTS` table, primary key, unique `txn_ref` constraint, status column, and `V1__create_payments_table.sql`.
  - Remove outdated statement *"None (0 JPA @Entity classes)"* and replace with accurate per-service counts.
- **`docs/ai-context/api-conventions.md`**:
  - Add `/api/payments/**` Gateway route + Swagger spec `/api/payments/v3/api-docs`.
  - Add `POST /api/payments` and `GET /api/payments/vnpay-ipn` to endpoint table with exact DTO fields and error codes.
- **`docs/ai-context/frontend-architecture.md`**:
  - Add `paymentApi.ts`, `payment.dto.ts`, `CheckoutView.vue`, and `/student/checkout/:courseId` route to folder map, route table, and traced flows.
- **`docs/ai-context/coding-conventions.md`**:
  - Update **only** if a new convention was introduced (e.g., Flyway migration naming `V<n>__<description>.sql`). Otherwise leave untouched.

## 3. What NOT to Do
- Do not rewrite untouched sections (e.g., `backend/auth` or `teacher` mock views).
- Do not document unimplemented gateways (e.g., Stripe/MoMo) as implemented just because an adapter interface exists.
- Do not paste VNPay `VNP_HASH_SECRET` or Oracle credentials from `.env`.
