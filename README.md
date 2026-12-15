# The Ledger Service

A thread-safe financial transaction ledger built with Spring Boot that handles concurrent money transfers, maintains account consistency, and ensures idempotent operations across distributed systems.

## What This Does

The Ledger Service provides a robust, scalable backend for multi-user financial applications. It manages user accounts, handles concurrent money transfers between accounts, and guarantees data consistency even under high concurrency; preventing race conditions, duplicate transactions, and insufficient fund scenarios.

**Key Outcomes:**

- **Zero Race Conditions**: Pessimistic locking + distributed idempotency keys prevent duplicate transactions
- **Strict Data Consistency**: ACID transactions with automatic rollback on insufficient funds
- **Audit Trail**: Complete transaction history with sender/receiver tracking
- **Resilient**: Built-in retry logic with exponential backoff for transient failures
- **Containerized**: Docker support, Spring Security, and comprehensive validation

---

## Architecture

### Request Flow

```
HTTP Request (REST API)
    ↓
Controllers (Route & Validate DTO)
    ↓
Service Layer (Business Logic & Persistence Decisions)
    ├─ Idempotency Key Check (Prevent Duplicate Requests)
    ├─ Authorization Check (User/Account Ownership)
    ├─ Business Validation (Sufficient Funds, Valid Operations)
    └─ Transaction Execution (ACID-Compliant)
    ↓
Repository Layer (Database Persistence)
    ├─ Pessimistic Locking (for write operations)
    └─ Standard Queries (for reads)
    ↓
HTTP Response (DTO)
```

### Service Responsibilities

| Service | Responsibility |
|---------|---|
| **UserService** | User lifecycle (create, read, update, delete) |
| **AccountService** | Account management, balance tracking, name updates |
| **TransactionService** | Money transfers, concurrent transaction handling, transaction history |

**Data Transfer Objects (DTOs):**

- Input DTOs: `CreationDTO`, `PatchDTO` (validated, deserialized from HTTP request body)
- Output DTOs: `ResponseDTO` (serialized back to client)
- Mappers: Convert between DTOs ↔ Domain Entities

### Persistence & Concurrency Model

#### Consistency Strategy

- **Pessimistic Locking**: Write operations lock accounts to prevent concurrent modifications
- **ACID Transactions**: All multi-step operations (money transfers) wrapped in database transactions
- **Distributed Idempotency**: Idempotency keys expire after 24 hours, preventing unintended retries

#### Concurrency Control

**Write Operations (Account Modifications, Money Transfers):**

```java
@Transactional
@Retryable(retryFor = { PessimisticLockingFailureException.class }, maxAttempts = 3)
```

- Lock accounts involved before modification
- Retry up to 3 times with exponential backoff (50ms → 150ms)
- Rollback on business rule violation (e.g., insufficient funds)

**Read Operations:**

- No locking required
- Snapshot isolation from committed data

#### Idempotency Mechanism

- Client sends `Idempotency-Key` header with every write request
- Service stores key with 24-hour expiration
- Duplicate requests with same key are rejected within 24 hours
- Expired keys are automatically cleaned up

#### Money Transfer Process

1. Validate idempotency key (reject if duplicate)
2. Acquire pessimistic lock on sender & receiver accounts
3. Validate sender has sufficient balance
4. Debit sender, credit receiver (in single transaction)
5. Record transaction for audit
6. Store idempotency key
7. Return response

---

## Features

- **RESTful API** for user, account, and transaction management
- **Concurrent Money Transfers** with strict consistency guarantees
- **Idempotent Operations** via distributed idempotency keys
- **Comprehensive Input Validation** using Jakarta Bean Validation
- **Transaction Retry Logic** with exponential backoff
- **Exception Handling** with domain-specific error responses
- **Docker Support** for containerized deployment
- **H2 Database** (dev) / Production-ready for PostgreSQL/MySQL

---

## Quick Start

### Prerequisites

- Java 21+
- Gradle 8+
- Docker (optional)

### Build

```bash
cd backend
./gradlew clean build
```

### Run Locally

```bash
./gradlew bootRun
```

Server starts on `http://localhost:8080`

### Run in Docker

```bash
export DB_PASSWORD="your-database-password"

# Build and run Docker image
docker build -t ledger-service .
docker run --rm \
  --add-host=host.docker.internal:host-gateway \
  -e DB_HOST=host.docker.internal \
  -e DB_PASSWORD="$DB_PASSWORD" \
  -p 8080:8080 \
  ledger-service
```

---

## 📡 API Overview

### Authentication, Authorization, and CSRF

The API supports HTTP Basic authentication and Spring Security form login. All API routes require authentication except `GET /` and `GET /index.html`.

- Routes under `/admin` require the `ADMIN` role.
- User detail and account reads allow the owner or an admin; listing all users requires the `ADMIN` role.
- User and account changes are limited to the owner unless the route is under `/admin`.
- Money transfers are limited to the account owner. Transaction reads allow the owner or an admin.
- CSRF protection is enabled. State-changing requests (`POST`, `PUT`, `PATCH`, and `DELETE`) must include a valid CSRF token associated with the current session, normally in the `X-CSRF-TOKEN` header. Authentication alone does not satisfy this requirement.

The backend does not currently expose an API endpoint for obtaining a CSRF token. Browser-client token handling is planned with the frontend integration.

### User Management

| Endpoint | Method | Purpose |
|----------|--------|---------|
| `/admin` | GET | List all users (admin) |
| `/admin` | POST | Create a user (admin; requires `Idempotency-Key`) |
| `/users/{username}` | GET | Get user details (owner or admin) |
| `/admin/{username}` | PUT | Replace a user (admin) |
| `/users/{username}` | PATCH | Partially update the authenticated user (requires `Idempotency-Key`) |
| `/admin/{username}` | DELETE | Delete a user (admin) |

### Account Management

| Endpoint | Method | Purpose |
|----------|--------|---------|
| `/accounts/{username}` | GET | List accounts (owner or admin) |
| `/accounts/{username}` | POST | Create an account for the authenticated user (requires `Idempotency-Key`) |
| `/accounts/{username}/{accountId}` | GET | Get account details (owner or admin) |
| `/accounts/{username}/{accountId}` | PATCH | Update account name (owner; requires `Idempotency-Key`) |
| `/admin/{accountId}/remove` | DELETE | Delete an account (admin) |

### Transaction Management

| Endpoint | Method | Purpose |
|----------|--------|---------|
| `/transactions/{username}/{accountId}/money-transfer` | POST | Transfer money from the specified account (owner; requires `Idempotency-Key`) |
| `/transactions/{username}/{accountId}` | GET | List account transactions (owner or admin) |
| `/transactions/{username}/{accountId}/{transactionId}` | GET | Get transaction details (owner or admin) |

All state-changing requests also require a CSRF token as described above.

---

## Testing

Run the full test suite:

```bash
./gradlew test
```

Test coverage includes:

- Unit tests for services and mappers
- Integration tests for API endpoints
- Concurrency tests for race condition prevention

---

## 📦 Project Structure

```
backend/
├── src/
│   ├── main/java/com/github/wcordor/ledger/
│   │   ├── LedgerApplication.java          # Spring Boot entry point
│   │   ├── controller/
│   │   │   ├── UserController.java         # User endpoints
│   │   │   ├── AccountController.java      # Account endpoints
│   │   │   └── TransactionController.java  # Transaction endpoints
│   │   ├── service/                        # Business logic
│   │   ├── repository/                     # Data access (JPA)
│   │   ├── entity/                         # Domain models
│   │   ├── dtos/                           # Request/response DTOs
│   │   ├── mapper/                         # DTO ↔ Entity conversion
│   │   ├── advice/                         # Global exception handlers
│   │   └── exception/                      # Custom exceptions
│   ├── resources/
│   │   └── application.properties          # Spring Boot config
│   └── test/                               # Unit & integration tests
├── build.gradle.kts                        # Gradle build definition
└── Dockerfile                              # Container image definition
```

---

## Key Design Decisions

### Why DTOs?

DTOs provide a clean separation between external API contracts and internal domain models. They enable:

- Validation at the boundary
- Independent evolution of API and domain
- Protection of sensitive fields (e.g., internal IDs)

### Why Pessimistic Locking?

For financial applications, pessimistic locking prevents race conditions more reliably than optimistic approaches:

- Guaranteed consistency of account balances
- No retry loops due to conflicts
- Predictable performance under high contention

### Why Idempotency Keys?

HTTP operations can fail after commit (network partition). Idempotency keys allow safe retries:

- Client sends same key on retry
- Service detects duplicate, returns cached response
- Prevents double-charging users

### Why Retry Logic?

Under high concurrency, pessimistic locks occasionally timeout. Exponential backoff allows transient failures to resolve:

- 50ms first retry, up to 150ms max delay
- 3 total attempts
- Automatic transaction rollback on business rule violations

---

## License

See [LICENSE](./LICENSE) for details.

---

## Development

Built with Spring Boot 4.x and Java 21.

For issues, questions, or contributions, see the [BUG_LOG.md](./BUG_LOG.md) for known issues and workarounds.
