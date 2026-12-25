# CourseHub Database Architecture — Schema-per-Service (1:1)

CourseHub follows the **Schema-per-Service (Database-per-Service)** pattern on a **single Oracle Database Server (`FREEPDB1`)**:

- **1 Microservice = 1 Oracle User / Schema** (least-privilege isolation: no service is granted `SELECT ANY TABLE` or cross-schema object privileges).
- **No cross-schema Foreign Keys**: database `FOREIGN KEY` constraints exist **only within a service's own schema**. References to entities in other services are stored as indexed **logical IDs** and kept consistent via **RabbitMQ** (and Kafka in future streaming features).
- **Autonomous Flyway Migrations**: each active microservice owns its own SQL migration folder (`backend/<service>/src/main/resources/db/migration/`) and its own `flyway_schema_history` table.

---

## System Schema Topology

```mermaid
flowchart TD
    subgraph ORACLE["Single Oracle Database Server (FREEPDB1)"]
        AUTH_DB[("CH_AUTH\n(auth :8081)\nAUTH_ACCOUNT\nAUTH_REFRESH_TOKEN")]
        USERS_DB[("CH_USERS\n(users :8082)\nUSER_PROFILE\nTEACHER_REGISTRATION")]
        COURSES_DB[("CH_COURSES\n(courses :8083)\nCATEGORY, COURSE, COURSE_THUMBNAIL\nCOURSE_CATEGORY, COURSE_REVIEW\nCHAPTER, LESSON, LESSON_RESOURCE")]
        ENROLL_DB[("CH_ENROLLMENTS [Planned]\n(enrollments :8085)\nENROLLMENT, LESSON_PROGRESS")]
        PAY_DB[("CH_PAYMENTS [Planned]\n(payments :8086)\nCOURSE_ORDER, PAYMENT, PAYMENT_EVENT")]
        QUIZ_DB[("CH_QUIZZES [Planned]\n(quizzes :8087)\nQUIZ, QUESTION*, QUIZ_ATTEMPT, ATTEMPT_*")]
    end

    USERS_DB -. "logical user_id (RabbitMQ)" .-> AUTH_DB
    COURSES_DB -. "logical teacher_id / reviewer_id" .-> AUTH_DB
    ENROLL_DB -. "logical student_id / course_id / order_id" .-> COURSES_DB
    PAY_DB -. "logical student_id / course_id" .-> COURSES_DB
    QUIZ_DB -. "logical created_by / course_id / lesson_id" .-> COURSES_DB
```

---

## Per-Service ERD Diagrams (DBML)

Paste any `.dbml` file below directly into [dbdiagram.io](https://dbdiagram.io) to visualize that microservice's isolated schema:

| Status | Microservice | Oracle User / Schema | Tables | DBML File |
| :--- | :--- | :--- | :---: | :--- |
| **Active** | `backend/auth` (`:8081`) | `CH_AUTH` | 2 | [auth.dbml](./auth.dbml) |
| **Active** | `backend/users` (`:8082`) | `CH_USERS` | 2 | [users.dbml](./users.dbml) |
| **Active** | `backend/courses` (`:8083`) | `CH_COURSES` | 8 | [courses.dbml](./courses.dbml) |
| **Planned** | `backend/enrollments` (`:8085`) | `CH_ENROLLMENTS` | 2 | [enrollments.dbml](./enrollments.dbml) |
| **Planned** | `backend/payments` (`:8086`) | `CH_PAYMENTS` | 3 | [payments.dbml](./payments.dbml) |
| **Planned** | `backend/quizzes` (`:8087`) | `CH_QUIZZES` | 10 | [quizzes.dbml](./quizzes.dbml) |

---

## Cross-Service Communication & Data Consistency

- **Active (`auth` ↔ `users`) via RabbitMQ**:
  - `auth.user.registered` (async Topic Exchange + Dead-Letter Queue): when a user registers in `auth`, `users` consumes the event and idempotently upserts `CH_USERS.USER_PROFILE`.
  - `auth.user.get` & `auth.user.promote-teacher` (AMQP RPC via RabbitMQ): `users` lazily backfills missing profiles if needed and synchronously promotes `STUDENT -> TEACHER` in `CH_AUTH` before returning `201 Created`, preventing JWT refresh race conditions.
- **Future Streaming (`analytics`, `search`, video progress heartbeat)**: planned to integrate **Apache Kafka** alongside RabbitMQ.
