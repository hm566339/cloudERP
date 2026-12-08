# Project Microservices Inventory

**Repository:** `d:\final2\finalcode1\finalcode1\deploy-project`  
**Orchestration:** `docker-compose.yml` (Docker bridge network `erp-network`, PostgreSQL 16 `erp-db`, RabbitMQ 3.13 `erp-rabbitmq`)  
**API Ingress:** Host Nginx -> `gateway-service:8080` (`/api/*`) and `frontend:3001` (`/erp/`)

---

## 1. Complete Microservices & Application Inventory

| # | Service / App | Directory | Container Name | Port | Tech Stack | Database (`db/init.sql`) | Migration / Schema Tool |
|---|---|---|---|---|---|---|---|
| 1 | **Auth / SSO Service** | `ERP_System/` | `erp-auth-service` | `8090` | Java 17, Spring Boot 4.0.3, Spring Security, JPA, JJWT 0.13.0, MapStruct 1.5.5, Mail, Cloudinary, Razorpay | `sso` (`erp_auth` local) | Flyway (`V2`–`V19`) + Hibernate `update` |
| 2 | **API Gateway** | `gateway_service/` | `erp-gateway-service` | `8080` | Java 17, Spring Boot 4.0.6, Spring Cloud Gateway WebFlux (2025.1.1), JJWT 0.13.0 | None (stateless) | Dynamic routes from `auth-service` |
| 3 | **Account Service** | `account-main/` | `erp-account-service` | `8080` (`8081` internal ref) | Java 17, Spring Boot 4.0.6, Spring Security, JPA, OpenFeign, RabbitMQ AMQP, Apache POI 5.2.5, OpenPDF, Flying Saucer, ZXing, Mail | `account` (`accounting` local) | Flyway (`V1_1`–`V1_50`, baseline `1.39`) + Hibernate `update` |
| 4 | **Sales & CRM Service** | `sales-crm/` | `erp-sales-crm` | `8086` | Java 17, Spring Boot 4.1.0, Spring Security, JPA, RestClient, JJWT 0.12.5, MapStruct 1.6.3 | `crm_db` | Flyway 11.14.1 (`V1`–`V10`) + Hibernate `update` |
| 5 | **Inventory Service** | `inventory/` | `erp-inventory-service` | `8082` | Java 17, Spring Boot 4.1.0, Spring Security, JPA, RestClient, JJWT 0.12.5, MapStruct 1.6.3 | `inventory` | Flyway (`V5`–`V12`) + `schema_updated.dbml` + Hibernate `update` |
| 6 | **Workflow Service** | `workflow-service/` | `erp-workflow-service` | `8083` | Java 17, Spring Boot 4.0.6, Spring Security, JPA, RestClient, JJWT 0.13.0, MapStruct 1.6.3 | `workflow_db` | Flyway (`V1`–`V14`) + `workflow_schema.dbml` + Hibernate `validate` |
| 7 | **Communication Service** | `communication-service/` | `erp-communication-service` | `8084` | Java 17, Spring Boot 4.0.6, WebSocket (STOMP), RabbitMQ AMQP, Spring Retry, Thymeleaf, JavaMail, JJWT 0.13.0 | `communication_db` | Flyway (`V1`–`V5`) + Hibernate `validate` |
| 8 | **Manufacturing Service** | `manufacturing/` | `erp-manufacturing-service` | `8085` | Java 17, Spring Boot 4.1.1, Spring Security, JPA, OpenFeign (`feign-hc5`), JJWT 0.13.0, MapStruct 1.6.3 | `manufacturing` | Flyway (`V1_1`–`V1_2`) + `manufacturing.dbml` + Hibernate `update` |
| 9 | **Frontend Client** | `ERP/` | `erp-frontend` | `3001` | React 18.2, Vite 8.1.4, Tailwind CSS 3.4.19, Redux Toolkit / RTK Query, Recharts, React Hook Form + Yup, STOMP.js | N/A | N/A |
| 10 | **Local Print Service** | `local-print-service/` | Standalone Node | Local | Node.js, Express 5.2.1, Multer 2.2.0, `pdf-to-printer` 5.8.0 | N/A | N/A |
| 11 | **F2 Integration Harness** | `f2-integration/` | `f2-integration-postgres` | `55432` | PostgreSQL 16 test container (`accounting_test`, `manufacturing_test`) | `accounting_test`, `manufacturing_test` | SQL verification scripts |

---

## 2. Authentication, Gateway & Security Architecture

### Gateway (`gateway_service`)
- **Route Discovery:** `RouteProviderService` calls `GET /api/sso/module-routes/internal/routes` on `auth-service` via `WebClient`.
- **JWT Validation (`JwtAuthenticationFilter`, order `-100`):**
  - Verifies RS256 JWT signature using `keys/public_key.pem`.
  - Extracts JWT from `Authorization: Bearer <token>` header or cookies (`ACCESS_TOKEN`, `access_token`, `auth_token`).
  - Rejects `token_type=refresh`.
  - Forwards identity & tenant context headers downstream:
    - `X-USER-ID`, `X-COMPANY-CODE`, `X-COMPANY-ID`, `X-ORGANIZATION-ID`, `X-USERNAME`, `X-ROLES`, `X-SCOPE`.
- **CORS (`CorsConfig`):** Allows configured origins (`https://www.mark2.in`, `https://mark2.in`, `http://localhost:3001`, `http://localhost:3000`) with `allowCredentials=true`.

### Downstream Service Security
- **`ERP_System` (`auth-service`):** Issues RS256 JWTs (`keys/private_key.pem`, 30m access token, 30d refresh token), BCrypt passwords, `JwtAuthenticationFilter -> OrganizationContextFilter -> YamlAuthorizationFilter` (`SsoAuthorizationService` + `config/authorization.yml`).
- **`account-main`, `inventory`, `manufacturing`, `sales-crm`, `workflow-service`:** Stateless Spring Security verifying tokens via `POST /api/sso/token/verify` (or local public key/HMAC), populating `CurrentUserContext` (`userId`, `companyId`, `organizationId`, `roles`), and enforcing fail-closed module/feature RBAC (`SsoAuthorizationManager`).
- **`communication-service`:** `ServiceAuthFilter` supports `X-Service-Token` (constant-time `MessageDigest.isEqual` -> `ROLE_INTERNAL_SERVICE`), Bearer/cookie JWT via `/api/sso/token/verify`, and gateway-forwarded headers.

---

## 3. API Routes Summary by Microservice

- **`ERP_System` (`auth-service`):** `/api/sso/`, `/api/sso/user`, `/api/sso/role`, `/api/sso/permissions/**`, `/api/sso/features`, `/api/sso/module`, `/api/sso/module-routes`, `/api/sso/company`, `/api/sso/company-modules`, `/api/sso/organization/**`, `/api/sso/subscription/**`, `/api/sso/admin/**`, `/api/billing/v1`, `/api/sso/billing/webhook`, `/api/settings`
- **`account-main` (`account-service`):** `/api/account/account-categories`, `/api/account/account-groups`, `/api/account/chart-of-accounts`, `/api/account/fiscal-years`, `/api/account/accounting-periods`, `/api/account/gl/journals`, `/api/account/gl/journal-lines`, `/api/account/budget-headers`, `/api/account/budget-lines`, `/api/account/bank-accounts`, `/api/account/bank-transactions`, `/api/account/customers`, `/api/account/v1/vendors`, `/api/account/v1/sales-invoices`, `/api/account/invoices`, `/api/account/v1/expenses`, `/api/account/v1/expense-requests`, `/api/account/v1/reimbursements`, `/api/account/integration/manufacturing`, `/api/v1/einvoice`, `/api/account/audit-logs`
- **`sales-crm`:** `/api/crm/leads`, `/api/crm/accounts`, `/api/crm/contacts`, `/api/crm/opportunities`, `/api/crm/pipelines`, `/api/crm/quotations`, `/api/crm/activities`, `/api/crm/tasks`, `/api/crm/campaigns`, `/api/crm/attribution`, `/api/crm/communication`, `/api/crm/integrations`, `/api/crm/automation`, `/api/crm/settings`, `/api/crm/dashboard`, `/api/crm/workflows`
- **`inventory`:** `/api/inventory/products`, `/api/inventory/product-categories`, `/api/inventory/product-prices`, `/api/inventory/product-uoms`, `/api/inventory/unit-of-measures`, `/api/inventory/warehouses`, `/api/inventory/warehouse-locations`, `/api/inventory/inventory-stocks`, `/api/inventory/product-batches`, `/api/inventory/product-serials`, `/api/inventory/stock-reservations`, `/api/inventory/stock-movements`, `/api/inventory/stock-transfers`, `/api/inventory/stock-adjustments`, `/api/inventory/opening-stocks`, `/api/inventory/integration/**`, `/api/inventory/workflow/callback`
- **`manufacturing`:** `/api/manufacturing/boms` (`/api/boms`), `/api/manufacturing/production-orders`, `/api/manufacturing/wip`, `/api/manufacturing/workflow/callback`
- **`workflow-service`:** `/api/v1/workflow/transactions`, `/api/v1/workflow/tasks`, `/api/v1/workflow/definitions`, `/api/v1/workflow/attachments`, `/api/v1/workflow/notifications`, `/api/v1/workflow/callbacks`, `/api/v1/workflow/organization-templates`, `/api/v1/workflow/platform-templates`, `/api/v1/workflow/automation/workflows`, `/api/v1/workflow/automation/executions`
- **`communication-service`:** `/api/communication/v1/messages`, `/api/communication/v1/messages/email`, `/api/communication/v1/notifications`, `/api/communication/v1/chat/**`, `/api/communication/v1/webhooks/whatsapp`, `/ws-chat/**`
