# PulseSocial — Full-Stack Social Media Platform & DevOps Pipeline

[![CI/CD Pipeline](https://github.com/sindhanur-jagadeesh/social-media-ci-cd/actions/workflows/docker-build.yml/badge.svg?branch=main)](https://github.com/sindhanur-jagadeesh/social-media-ci-cd/actions/workflows/docker-build.yml)

A full-stack social media web application combining a **Spring Boot 3.2 (Java 17)** REST API, a **React 18 + Vite 5 + Tailwind CSS** frontend, and **MySQL 8.0**, packaged and automated with **Docker**, **Kubernetes**, **Ansible**, and **GitHub Actions CI/CD**.

> **Status note:** All local checks and the live GitHub Actions `CI/CD Pipeline` (Run `#8`, commit `3b2945b`) passed: backend tests & JaCoCo, frontend tests & build, Docker Compose/K8s/Ansible validation, and multi-stage Docker image builds. The app is **not publicly deployed**.

---

## Screenshots (Live Docker Compose Stack)

| Login | Home Feed (Client-Side Demo Posts) |
| :---: | :---: |
| ![Login Page](docs/screenshots/login.png) | ![Home Feed](docs/screenshots/home-feed.png) |

| Direct Messaging (MySQL-Persisted) | Profile |
| :---: | :---: |
| ![Messages](docs/screenshots/messages.png) | ![Profile](docs/screenshots/profile.png) |

| OpenAPI 3 / Swagger UI |
| :---: |
| ![Swagger UI](docs/screenshots/swagger-ui.png) |

---

## Problem Statement & Overview

Many portfolio full-stack repositories demonstrate basic CRUD screens while leaving IDE metadata in Git, hardcoding credentials, skipping automated tests, and publishing unvalidated container images. This project preserves a lightweight full-stack social media codebase and demonstrates how to engineer it cleanly across the application and delivery layers:

- **Backend security & reliability**: Stateless JWT authentication, BCrypt hashing, DTO-based validation & responses (preventing password exposure and mass assignment), centralized error handling, transaction boundaries, database indexes, and OpenAPI 3 / Swagger UI documentation.
- **Frontend consistency**: Unified environment-aware API client (`/api` via Vite dev proxy or Nginx reverse proxy), client/server validation alignment, optimistic message rollback on failure, and automated Vitest tests.
- **Reproducible delivery**: Multi-stage non-root Docker builds, Docker Compose with healthchecks and internal networking, Kustomize-managed Kubernetes manifests (ConfigMap, Secret template, StatefulSet + PVC, probes, resource limits), parameterized Ansible playbooks, and gated GitHub Actions CI/CD.

---

## Implemented Features (Verified)

### Backend-Persisted (Spring Boot + MySQL / H2 in tests)
- **Authentication**: User registration (`POST /api/auth/signup`), login with JWT issuance (`POST /api/auth/login`), and current session lookup (`GET /api/auth/me`).
- **User Profiles & Discovery**: List active users, lookup by ID or email, search by username/display name, and update authenticated user's profile (`PUT /api/users/profile`).
- **Follow Graph**: Idempotent follow/unfollow endpoints with self-follow prevention and persisted follower counts.
- **Direct Messaging**: Send messages (with optional base64 media metadata), fetch conversation history, list conversation summaries with unread counts, list unread messages, and mark received messages as read (enforcing recipient ownership).
- **Observability & API Docs**: Spring Boot Actuator health probes (`/actuator/health`, `/liveness`, `/readiness`) and OpenAPI 3 / Swagger UI (`/swagger-ui.html`, `/v3/api-docs`).

### Frontend-Only Demo State (Not Persisted to Backend)
- **Feed Posts, Likes, Bookmarks & Notifications**: Currently maintained in client-side React state with seeded demo accounts/posts. There is no `/api/posts` backend endpoint in this stack.
- **Voice/Video Call & Emoji Buttons**: Present visually in the messaging UI and explicitly disabled as unimplemented stubs.
- **Settings Tabs**: Profile editing persists to `PUT /api/users/profile`; Notifications, Privacy, and Appearance preferences are local UI state only.

---

## Technology Stack (Verified Versions)

| Layer | Technology | Version |
| --- | --- | --- |
| Backend Runtime | Java (OpenJDK / Eclipse Temurin) | 17 (compiled with JDK 21 targeting release 17) |
| Backend Framework | Spring Boot (`web`, `data-jpa`, `security`, `validation`, `actuator`) | 3.2.1 |
| Auth / JWT | `io.jsonwebtoken:jjwt-*` (HS256) | 0.11.5 |
| API Docs | `springdoc-openapi-starter-webmvc-ui` | 2.3.0 |
| Database | MySQL (`mysql-connector-j`) / H2 (tests) | 8.0 / managed by Boot 3.2.1 |
| Backend Build & Coverage | Apache Maven / JaCoCo | 3.9.x / 0.8.11 |
| Frontend Framework | React / React DOM | 18.3.1 |
| Frontend Tooling | Vite / Tailwind CSS / Lucide React | 5.4.2 / 3.4.1 / 0.344.0 |
| Frontend Testing | Vitest / Testing Library React / jsdom | 2.1.9 / 16.x / 25.x |
| Containers | Docker / Nginx Unprivileged / Node / Temurin | Compose v2 / 1.27-alpine / 20-alpine / 17-jre-alpine |
| Orchestration & Automation | Kubernetes (Kustomize) / Ansible / GitHub Actions | `apps/v1` + `v1` / `ansible-core` / Actions v3–v6 |

---

## Architecture Diagrams

### Application Architecture

```mermaid
flowchart LR
    Browser["Browser (React 18 + Vite)"] -->|"/api/* (Bearer JWT)"| Proxy["Vite Dev Proxy / Nginx :8080"]
    Proxy --> API["Spring Boot API :8081"]
    API --> Security["JwtAuthenticationFilter + SecurityConfig"]
    Security --> Controllers["REST Controllers (Auth, Users, Messages)"]
    Controllers --> Services["Service Layer (@Transactional)"]
    Services --> Repos["Spring Data JPA Repositories"]
    Repos --> DB[("MySQL 8.0 (s_m)")]
    API --> Actuator["/actuator/health & /swagger-ui.html"]
```

### CI/CD Pipeline

```mermaid
flowchart TD
    Trigger["PR / Push to main / Tag v*"] --> BE["backend-test (JDK 17, mvn verify, JaCoCo)"]
    Trigger --> FE["frontend-test-build (Node 20, npm ci, test, build)"]
    Trigger --> Infra["infra-validate (Compose config, Kustomize + kubeconform, Ansible syntax-check)"]
    BE --> Gate{"All checks pass?"}
    FE --> Gate
    Infra --> Gate
    Gate -->|Yes| Build["docker-build-push (Buildx + GHA cache)"]
    Build -->|"Pull Request"| NoPush["Build verified only (push: false)"]
    Build -->|"Push to main / v* tag + secrets"| Push["Push to Docker Hub (sha-*, latest, semver)"]
```

### Docker Compose Architecture

```mermaid
flowchart LR
    User["Host :3000"] --> FE["frontend (nginx-unprivileged :8080)"]
    FE -->|"/api/*"| BE["backend (Temurin 17 :8081)"]
    HostAPI["Host :8081"] --> BE
    BE -->|"app-net :3306"| DB[("db (mysql:8.0)")]
    DB --- Vol[("mysql_data volume")]
```

### Kubernetes Architecture (`namespace: social-media`)

```mermaid
flowchart TD
    NodePort["NodePort :30003"] --> FESvc["Service: frontend (80 -> 8080)"]
    FESvc --> FEDep["Deployment: frontend (non-root nginx :8080)"]
    FEDep -->|"/api/*"| BESvc["Service: backend (ClusterIP :8081)"]
    BESvc --> BEDep["Deployment: backend (non-root Temurin :8081)"]
    BEDep -->|"envFrom"| CM["ConfigMap: app-config"]
    BEDep -->|"secretKeyRef"| Sec["Secret: app-secrets"]
    BEDep -->|":3306"| DBSvc["Service: mysql (ClusterIP :3306)"]
    DBSvc --> DBSts["StatefulSet: mysql (mysql:8.0)"]
    DBSts --> PVC[("PVC: mysql-data (1Gi)")]
```

### Ansible Provisioning Workflow

```mermaid
flowchart LR
    Check["Verify kubectl & required secrets"] --> NS["Apply Namespace"]
    NS --> Sec["Create/Update app-secrets (no_log)"]
    Sec --> CM["Apply ConfigMap"]
    CM --> MySQL["Apply MySQL StatefulSet & wait"]
    MySQL --> BE["Apply Backend Deployment & wait"]
    BE --> FE["Apply Frontend Deployment & wait"]
```

### Database Design

```mermaid
erDiagram
    USERS {
        bigint id PK
        varchar(20) username UK
        varchar(100) display_name
        varchar(255) email UK
        varchar(255) password
        longtext avatar
        varchar(500) bio
        varchar(255) location
        varchar(255) website
        varchar(255) birth_date
        varchar(255) profession
        int followers
        datetime join_date
        datetime last_modified
        boolean active
    }
    USER_FOLLOWING {
        bigint user_id FK
        bigint following_user_id
    }
    MESSAGES {
        bigint id PK
        varchar(255) sender_email
        varchar(255) recipient_email
        varchar(1000) content
        datetime timestamp
        boolean is_read
        boolean deleted
        longtext media_data
        varchar(255) media_type
        varchar(255) media_filename
    }
    USERS ||--o{ USER_FOLLOWING : follows
    USERS ||--o{ MESSAGES : sends_or_receives
```

---

## Backend API Documentation

When the backend is running locally:
- **Swagger UI**: `http://localhost:8081/swagger-ui.html`
- **OpenAPI 3 JSON**: `http://localhost:8081/v3/api-docs`
- **Health Probes**: `http://localhost:8081/actuator/health` (`/liveness`, `/readiness`)

| Method | Endpoint | Auth | Description |
| --- | --- | --- | --- |
| `POST` | `/api/auth/signup` | Public | Register a new account (returns `201`, JWT + `UserResponse`) |
| `POST` | `/api/auth/login` | Public | Authenticate with email/password (returns `200`, JWT + `UserResponse`) |
| `GET` | `/api/auth/me` | Bearer JWT | Get the authenticated user's profile |
| `GET` | `/api/users` | Bearer JWT | List all active users (`PublicUserResponse` — no email/birthDate/internal flags) |
| `GET` | `/api/users/{userId}` | Bearer JWT | Get active user's public profile by numeric ID |
| `GET` | `/api/users/email/{email}` | Bearer JWT | Get active user's public profile by email |
| `GET` | `/api/users/search?query=...` | Bearer JWT | Search active users by username or display name (`PublicUserResponse`) |
| `PUT` | `/api/users/profile` | Bearer JWT | Update authenticated user's profile (`UpdateProfileRequest` → private `UserResponse`) |
| `POST` | `/api/users/follow/{identifier}` | Bearer JWT | Follow by username, ID, or email (deadlock-free pessimistic lock + unique constraint) |
| `DELETE` | `/api/users/follow/{identifier}` | Bearer JWT | Unfollow by username, ID, or email (consistent `COUNT(*)` sync) |
| `POST` | `/api/messages/send` | Bearer JWT | Send a direct message by `recipientId`, `recipientUsername`, or `recipientEmail` (`201 Created`, `MessageResponse`) |
| `GET` | `/api/messages/conversation/{userIdentifier}` | Bearer JWT | Fetch message history by username, ID, or email (`MessageResponse`, no emails exposed) |
| `GET` | `/api/messages/conversations` | Bearer JWT | List conversation summaries (`PublicUserResponse` partner + `MessageResponse` + unread count) |
| `GET` | `/api/messages/unread` | Bearer JWT | List unread messages for current user (`MessageResponse`) |
| `PUT` | `/api/messages/{messageId}/read` | Bearer JWT | Mark received message as read (recipient only; `403` otherwise) |

All errors use a standardized `ApiErrorResponse` JSON format (`timestamp`, `status`, `error`, `message`, `path`, and optional `fieldErrors`).

---

## Required Environment Variables

Copy `.env.example` to `.env` before running Docker Compose:

| Variable | Required | Default / Example | Purpose |
| --- | --- | --- | --- |
| `MYSQL_DATABASE` | No | `s_m` | MySQL database name |
| `MYSQL_USER` | Yes (Docker/K8s) | `app_user` | Non-root DB application user |
| `MYSQL_PASSWORD` | Yes (Docker/K8s) | — | Password for `MYSQL_USER` |
| `MYSQL_ROOT_PASSWORD` | Yes (Docker/K8s) | — | MySQL root password |
| `JWT_SECRET` | Yes | ≥ 32 characters | HS256 JWT signing key (validated on startup) |
| `JWT_EXPIRATION_MS` | No | `86400000` | JWT TTL in milliseconds (24h) |
| `BACKEND_PORT` | No | `8081` | Loopback-bound host port mapped to internal backend container port `8081` |
| `CORS_ALLOWED_ORIGINS` | No | `http://localhost:3000,https://localhost:3000` | Comma-separated allowed browser origins |
| `VITE_API_BASE_URL` | No | `/api` | Frontend API base URL (build-time) |
| `FRONTEND_PORT` | No | `3000` | Loopback-bound host port mapped to internal container port `8080` |

---

## Getting Started

### 1. Local Development

```bash
# Backend (requires MySQL 8.0 running locally)
cd backend
export SPRING_DATASOURCE_USERNAME=app_user
export SPRING_DATASOURCE_PASSWORD=your_password
export JWT_SECRET=replace_with_a_random_secret_at_least_32_characters_long
mvn spring-boot:run

# Frontend (separate terminal; proxies /api -> http://localhost:8081)
cd frontend
npm ci
npm run dev
```

### 2. Docker Compose

```bash
cp .env.example .env
# Edit .env with strong passwords and a 32+ char JWT_SECRET

docker compose --env-file .env config --quiet
docker compose up --build -d

# Verify
docker compose ps
# Frontend: http://localhost:3000
# Backend API / Swagger: http://localhost:8081/swagger-ui.html

# Stop (keeps mysql_data volume)
docker compose down
```

### 3. Kubernetes (Local Cluster, e.g., Minikube / Kind)

**Prerequisites:** A running Kubernetes cluster, `kubectl`, and a StorageClass supporting `ReadWriteOnce` PVCs.

```bash
# 1. Create namespace and Secret imperatively (never commit real secrets)
kubectl apply -f k8s/namespace.yaml
kubectl -n social-media create secret generic app-secrets \
  --from-literal=MYSQL_USER=app_user \
  --from-literal=MYSQL_PASSWORD='replace_with_strong_password' \
  --from-literal=MYSQL_ROOT_PASSWORD='replace_with_strong_root_password' \
  --from-literal=JWT_SECRET='replace_with_random_secret_at_least_32_chars'

# 2. Apply manifests via Kustomize (pinned to verified commit-SHA image tags in k8s/kustomization.yaml)
kubectl apply -k k8s/

# Optional: override image tags without editing manifests
#   cd k8s && kustomize edit set image sindhanurjagadeesh24/socialmedia-backend:sha-<short-sha>
# Or for offline/local clusters (load locally built images instead of pulling):
#   minikube image load sindhanurjagadeesh24/socialmedia-backend:sha-cde835a
#   minikube image load sindhanurjagadeesh24/socialmedia-frontend:sha-cde835a

# 3. Check rollout
kubectl -n social-media rollout status statefulset/mysql
kubectl -n social-media rollout status deployment/backend
kubectl -n social-media rollout status deployment/frontend

# 4. Access frontend
minikube service frontend -n social-media --url
# Or port-forward: kubectl -n social-media port-forward svc/frontend 3000:80

# 5. Cleanup (deletes namespace including PVC data)
kubectl delete namespace social-media
```

### 4. Ansible Provisioning

**Prerequisites:** `ansible-core`, `kubectl`, configured kubeconfig context, and secret environment variables (or Ansible Vault). **Run only against authorized clusters.**

```bash
# Syntax validation
ansible-playbook -i ansible/hosts --syntax-check ansible/deploy.yaml
ansible-playbook -i ansible/hosts --syntax-check ansible/cleanup.yaml

# Execute locally
export MYSQL_USER=app_user
export MYSQL_PASSWORD='replace_with_strong_password'
export MYSQL_ROOT_PASSWORD='replace_with_strong_root_password'
export JWT_SECRET='replace_with_random_secret_at_least_32_chars'
ansible-playbook -i ansible/hosts ansible/deploy.yaml

# Cleanup
ansible-playbook -i ansible/hosts ansible/cleanup.yaml -e delete_namespace=true
```

---

## Testing & Verified Results

Measured directly during this audit:

| Suite | Command | Result |
| --- | --- | --- |
| Backend unit, integration & concurrency tests | `mvn -B verify` | **18 passed**, 0 failed, 0 skipped (includes 4 `UserFollowConcurrencyIntegrationTest` tests) |
| Backend JaCoCo coverage (25 classes) | `backend/target/site/jacoco/jacoco.csv` | **81.4%** instructions (2291/2815), **84.9%** lines (545/642), **80.0%** methods (188/235), **63.0%** branches (97/154) |
| Frontend Vitest unit/component tests | `npm test` | **7 passed**, 0 failed, 0 skipped (2 test files) |
| Frontend production build | `npm run build` | **Succeeded** (0 errors/warnings; `dist/assets/index-*.js` 229.37 kB) |
| Docker Compose validation | `docker compose --env-file .env.example config --quiet` | **Passed** (exit 0) |
| Docker Compose live runtime, MySQL concurrency & persistence | `docker compose -p final-audit up --build -d --wait` (loopback `127.0.0.1:13000`/`18081`) | **Passed** — all 3 containers healthy; 6 simultaneous follow requests against MySQL 8.0 resulted in `followers=6`, `failedJobs=0`, no email/birthDate in public response; persisted across `restart db backend` |
| Kubernetes Kustomize render | `kubectl kustomize k8s/` | **Passed** — pinned `sha-cde835a` tags verified present on Docker Hub |
| Kubernetes schema validation | `kubeconform -strict -summary` | **Passed** — 8/8 rendered Kustomize resources + 1/1 `secret.example.yaml` valid (0 invalid, 0 errors, 0 skipped) |
| Ansible syntax validation | `ansible-playbook --syntax-check` (`ansible-core` in `python:3.12-slim`) | **Passed** — `deploy.yaml` and `cleanup.yaml` (exit 0) |
| GitHub Actions `CI/CD Pipeline` | SHA-pinned `node24` actions | Verified green on `main` (re-check link above for latest run) |

---

## Engineering Decisions & Trade-offs

- **No password mutation on JPA entities**: Replaced `user.setPassword(null)` mutations with immutable `UserResponse` records and `@JsonIgnore` on `User.password`, preventing accidental null overwrites during dirty checking.
- **Database kept internal**: MySQL is not published to the host in Compose by default and uses `ClusterIP` in Kubernetes, accessed only by the backend service.
- **Nginx reverse proxy for `/api/`**: Eliminates hardcoded NodePort/localhost URLs in the frontend bundle so the same built image works in Docker Compose and Kubernetes.
- **StatefulSet for MySQL**: Replaced `Deployment` with `StatefulSet` + `volumeClaimTemplates` so database storage persists across pod restarts.
- **No `latest`-only CI pushes**: GitHub Actions computes `sha-<short>`, semver, and `latest` tags, and never publishes images from pull requests.

---

## Project Structure

```text
social-media-ci-cd/
├── .github/workflows/docker-build.yml   # Gated CI/CD workflow
├── ansible/                             # Parameterized K8s provisioning & cleanup
│   ├── ansible.cfg
│   ├── cleanup.yaml
│   ├── deploy.yaml
│   ├── group_vars/all.yml.example
│   └── hosts
├── backend/                             # Spring Boot 3.2 REST API (Java 17)
│   ├── .dockerignore
│   ├── Dockerfile                       # Multi-stage non-root runtime + healthcheck
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/socialmedia/   # config, controller, dto, exception, model, repository, security, service
│       ├── main/resources/application.yml
│       └── test/                        # JUnit 5 + MockMvc + H2 + JaCoCo
├── frontend/                            # React 18 + Vite 5 + Tailwind CSS
│   ├── .dockerignore
│   ├── .env.example
│   ├── .gitignore
│   ├── Dockerfile                       # Multi-stage non-root nginx-unprivileged
│   ├── nginx.conf                       # SPA fallback + /api/ proxy + security headers
│   ├── package.json & package-lock.json
│   └── src/                             # components, services/api.js, test/
├── k8s/                                 # Kustomize-ready Kubernetes manifests
│   ├── backend.yaml
│   ├── configmap.yaml
│   ├── frontend.yaml
│   ├── kustomization.yaml
│   ├── mysql.yaml
│   ├── namespace.yaml
│   └── secret.example.yaml
├── .env.example
├── .gitignore
├── docker-compose.yml
└── README.md
```

---

## Security Considerations

- Passwords are hashed with BCrypt and never returned in API responses (`UserResponse` DTO + `@JsonIgnore`).
- JWT secret length (≥ 32 bytes) is enforced at startup via `@PostConstruct`; `open-in-view` is disabled.
- `UpdateProfileRequest` blocks mass assignment of sensitive fields (`id`, `password`, `email`, `followers`, `active`).
- Removed `window.open().document.write(...)` DOM XSS sinks in image viewers and plaintext signup payload logging.
- Hardcoded dev credentials (`root`/`root`, `admin`/`admin123`, static JWT key) were removed from current config files and K8s manifests. **Note:** Older commits in Git history still contain those placeholder/dev values (history was intentionally not rewritten).

---

## Known Limitations

- **Kubernetes live pod smoke test pending**: The existing local `minikube` v1.34.0 profile failed to start in this environment (`K8S_APISERVER_MISSING` after expired kubeadm certificates and unreachable `registry.k8s.io` inside the node container). All manifests passed `kubectl kustomize` and `kubeconform -strict`.
- **Posts/Likes/Bookmarks/Notifications are client-side**: Implementing persistent backend CRUD for posts/comments/likes would require new entities, migrations, and endpoints.
- **Database migrations**: Uses `spring.jpa.hibernate.ddl-auto=update`; production systems should adopt Flyway or Liquibase.

---

## Future Roadmap

- Add Flyway database migrations instead of Hibernate `ddl-auto: update`.
- Implement persistent backend APIs for Posts, Comments, Likes, and Notifications.
- Move media uploads from base64 `LONGTEXT` columns to object storage (e.g., S3/MinIO).
- Add rate limiting on `/api/auth/**` and refresh-token support.
- Run container vulnerability scanning (Trivy) in GitHub Actions.

---

## License

No `LICENSE` file is currently included in this repository. All rights reserved by the repository author until an open-source license is added.
