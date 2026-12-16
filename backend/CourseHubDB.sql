CREATE TABLE "USER_ACCOUNT" (
  "user_id" number PRIMARY KEY,
  "first_name" varchar2(100) NOT NULL,
  "last_name" varchar2(100) NOT NULL,
  "email" varchar2(254) UNIQUE NOT NULL,
  "password_hash" varchar2(255) NOT NULL,
  "is_admin" boolean DEFAULT false NOT NULL,
  "is_teacher" boolean DEFAULT false NOT NULL,
  "status" varchar2(20) NOT NULL,
  "created_at" timestamp NOT NULL,
  "updated_at" timestamp
);

CREATE TABLE "COURSE" (
  "course_id" number PRIMARY KEY,
  "course_name" varchar2(200) NOT NULL,
  "description" clob,
  "price" number NOT NULL,
  "status" varchar2(20) NOT NULL,
  "created_date" timestamp NOT NULL,
  "updated_date" timestamp,
  "teacher_id" number NOT NULL
);

CREATE TABLE "COURSE_THUMBNAIL" (
  "course_id" number PRIMARY KEY,
  "provider" varchar2(30) NOT NULL,
  "provider_asset_id" varchar2(255),
  "provider_public_id" varchar2(255),
  "source_url" varchar2(2000),
  "file_format" varchar2(30),
  "file_size_bytes" number
);

CREATE TABLE "CHAPTER" (
  "chapter_id" number PRIMARY KEY,
  "chapter_name" varchar2(30) NOT NULL,
  "course_id" number NOT NULL
);

CREATE TABLE "LESSON" (
  "lesson_id" number PRIMARY KEY,
  "chapter_id" number NOT NULL,
  "lesson_name" varchar2(200) NOT NULL,
  "display_order" number NOT NULL
);

CREATE TABLE "CATEGORY" (
  "category_id" number PRIMARY KEY,
  "name" varchar2(30) NOT NULL,
  "description" varchar2(100)
);

CREATE TABLE "COURSE_CATEGORY" (
  "course_category_id" number PRIMARY KEY,
  "course_id" number NOT NULL,
  "category_id" number NOT NULL
);

CREATE TABLE "LESSON_RESOURCE" (
  "lesson_resource_id" number PRIMARY KEY,
  "lesson_id" number NOT NULL,
  "media_kind" varchar2(20) NOT NULL,
  "provider" varchar2(30) NOT NULL,
  "provider_asset_id" varchar2(255),
  "provider_public_id" varchar2(255),
  "source_url" varchar2(2000),
  "file_name" varchar2(255),
  "file_format" varchar2(30),
  "file_size_bytes" number
);

CREATE TABLE "COURSE_ORDER" (
  "order_id" number PRIMARY KEY,
  "order_reference" varchar2(100) UNIQUE NOT NULL,
  "student_id" number NOT NULL,
  "course_id" number NOT NULL,
  "amount" number NOT NULL,
  "currency" varchar2(3) DEFAULT 'VND' NOT NULL,
  "status" varchar2(30) NOT NULL,
  "created_at" timestamp NOT NULL,
  "updated_at" timestamp,
  "expires_at" timestamp
);

CREATE TABLE "PAYMENT" (
  "payment_id" number PRIMARY KEY,
  "order_id" number NOT NULL,
  "provider" varchar2(20) NOT NULL,
  "idempotency_key" varchar2(100) UNIQUE NOT NULL,
  "merchant_txn_ref" varchar2(100) UNIQUE NOT NULL,
  "provider_transaction_no" varchar2(30),
  "status" varchar2(20) NOT NULL,
  "created_at" timestamp NOT NULL,
  "updated_at" timestamp,
  "paid_at" timestamp
);

CREATE TABLE "PAYMENT_EVENT" (
  "payment_event_id" number PRIMARY KEY,
  "payment_id" number NOT NULL,
  "event_fingerprint" varchar2(128) UNIQUE NOT NULL,
  "reported_amount" number,
  "provider_response_code" varchar2(10),
  "provider_transaction_status" varchar2(10),
  "signature_valid" char(1) NOT NULL,
  "processing_status" varchar2(20) NOT NULL,
  "received_at" timestamp NOT NULL,
  "processed_at" timestamp
);

CREATE TABLE "ENROLLMENT" (
  "enrollment_id" number PRIMARY KEY,
  "student_id" number NOT NULL,
  "course_id" number NOT NULL,
  "order_id" number UNIQUE,
  "status" varchar2(20) NOT NULL,
  "enrolled_at" timestamp NOT NULL,
  "expires_at" timestamp
);

CREATE TABLE "LESSON_PROGRESS" (
  "lesson_progress_id" number PRIMARY KEY,
  "enrollment_id" number NOT NULL,
  "lesson_id" number NOT NULL,
  "status" varchar2(20) NOT NULL,
  "last_position_seconds" number,
  "started_at" timestamp,
  "completed_at" timestamp,
  "updated_at" timestamp NOT NULL
);

CREATE TABLE "COURSE_REVIEW" (
  "course_review_id" number PRIMARY KEY,
  "course_id" number NOT NULL,
  "submitted_by" number NOT NULL,
  "reviewed_by" number,
  "review_status" varchar2(20) NOT NULL,
  "submitted_at" timestamp NOT NULL,
  "reviewed_at" timestamp,
  "review_note" varchar2(1000)
);

CREATE TABLE "QUIZ" (
  "quiz_id" number PRIMARY KEY,
  "created_by" number NOT NULL,
  "course_id" number,
  "lesson_id" number,
  "title" varchar2(200) NOT NULL,
  "description" clob,
  "status" varchar2(20) NOT NULL,
  "max_attempts" number,
  "created_at" timestamp NOT NULL,
  "updated_at" timestamp
);

CREATE TABLE "QUESTION" (
  "question_id" number PRIMARY KEY,
  "quiz_id" number NOT NULL,
  "question_type" varchar2(30) NOT NULL,
  "question_text" clob NOT NULL,
  "explanation" clob NOT NULL
);

CREATE TABLE "QUESTION_OPTION" (
  "option_id" number PRIMARY KEY,
  "question_id" number NOT NULL,
  "option_text" clob NOT NULL,
  "is_correct" boolean NOT NULL,
  "display_order" number NOT NULL
);

CREATE TABLE "QUESTION_TEXT_ANSWER" (
  "text_answer_id" number PRIMARY KEY,
  "question_id" number NOT NULL,
  "accepted_answer" clob NOT NULL
);

CREATE TABLE "QUESTION_NUMERIC_RULE" (
  "question_id" number PRIMARY KEY,
  "correct_value" number NOT NULL,
  "tolerance" number NOT NULL
);

CREATE TABLE "QUESTION_REORDER_ITEM" (
  "reorder_item_id" number PRIMARY KEY,
  "question_id" number NOT NULL,
  "item_text" clob NOT NULL,
  "correct_position" number NOT NULL
);

CREATE TABLE "QUIZ_ATTEMPT" (
  "attempt_id" number PRIMARY KEY,
  "quiz_id" number NOT NULL,
  "student_id" number NOT NULL,
  "attempt_number" number NOT NULL,
  "status" varchar2(20) NOT NULL,
  "started_at" timestamp NOT NULL,
  "last_activity_at" timestamp,
  "expires_at" timestamp,
  "submitted_at" timestamp,
  "correct_count" number,
  "score" number
);

CREATE TABLE "ATTEMPT_ANSWER" (
  "attempt_answer_id" number PRIMARY KEY,
  "attempt_id" number NOT NULL,
  "question_id" number NOT NULL,
  "response_text" clob,
  "response_number" number,
  "is_correct" boolean,
  "answered_at" timestamp
);

CREATE TABLE "ATTEMPT_ANSWER_OPTION" (
  "attempt_answer_id" number NOT NULL,
  "question_id" number NOT NULL,
  "option_id" number NOT NULL,
  PRIMARY KEY ("attempt_answer_id", "option_id")
);

CREATE TABLE "ATTEMPT_REORDER_ITEM" (
  "attempt_answer_id" number NOT NULL,
  "question_id" number NOT NULL,
  "reorder_item_id" number NOT NULL,
  "selected_position" number NOT NULL,
  PRIMARY KEY ("attempt_answer_id", "reorder_item_id")
);

CREATE UNIQUE INDEX ON "COURSE_CATEGORY" ("course_id", "category_id");

CREATE UNIQUE INDEX ON "ENROLLMENT" ("student_id", "course_id");

CREATE UNIQUE INDEX ON "LESSON_PROGRESS" ("enrollment_id", "lesson_id");

CREATE UNIQUE INDEX ON "QUESTION_OPTION" ("question_id", "display_order");

CREATE UNIQUE INDEX ON "QUESTION_OPTION" ("option_id", "question_id");

CREATE UNIQUE INDEX ON "QUESTION_REORDER_ITEM" ("reorder_item_id", "question_id");

CREATE UNIQUE INDEX ON "QUESTION_REORDER_ITEM" ("question_id", "correct_position");

CREATE UNIQUE INDEX ON "QUIZ_ATTEMPT" ("quiz_id", "student_id", "attempt_number");

CREATE UNIQUE INDEX ON "ATTEMPT_ANSWER" ("attempt_id", "question_id");

CREATE UNIQUE INDEX ON "ATTEMPT_ANSWER" ("attempt_answer_id", "question_id");

CREATE UNIQUE INDEX ON "ATTEMPT_REORDER_ITEM" ("attempt_answer_id", "selected_position");

COMMENT ON COLUMN "USER_ACCOUNT"."status" IS 'ACTIVE, BANNED';

COMMENT ON COLUMN "COURSE"."status" IS 'DRAFT, PENDING, PUBLISHED, REJECTED, HIDDEN';

COMMENT ON COLUMN "COURSE_THUMBNAIL"."provider" IS 'CLOUDINARY hoặc EXTERNAL';

COMMENT ON COLUMN "LESSON_RESOURCE"."media_kind" IS 'VIDEO hoặc DOCUMENT';

COMMENT ON COLUMN "LESSON_RESOURCE"."provider" IS 'CLOUDINARY, YOUTUBE hoặc EXTERNAL';

COMMENT ON COLUMN "COURSE_ORDER"."status" IS 'PENDING_PAYMENT, PAID, CANCELED, REFUNDED_PARTIAL, REFUNDED_FULL';

COMMENT ON COLUMN "PAYMENT"."provider" IS 'VNPAY';

COMMENT ON COLUMN "PAYMENT"."status" IS 'PENDING, SUCCEEDED, FAILED, CANCELED, EXPIRED';

COMMENT ON COLUMN "PAYMENT_EVENT"."signature_valid" IS 'Y hoặc N';

COMMENT ON COLUMN "PAYMENT_EVENT"."processing_status" IS 'RECEIVED, PROCESSED, REJECTED, ERROR';

COMMENT ON COLUMN "ENROLLMENT"."status" IS 'ACTIVE, REVOKED';

COMMENT ON COLUMN "LESSON_PROGRESS"."status" IS 'IN_PROGRESS, COMPLETED';

COMMENT ON COLUMN "COURSE_REVIEW"."review_status" IS 'PENDING, APPROVED, REJECTED';

COMMENT ON COLUMN "QUIZ"."status" IS 'DRAFT, PUBLISHED, ARCHIVED';

COMMENT ON COLUMN "QUESTION"."question_type" IS 'SINGLE_CHOICE, MULTIPLE_CHOICE, TEXT, REORDER, NUMERIC';

COMMENT ON COLUMN "QUIZ_ATTEMPT"."status" IS 'IN_PROGRESS, SUBMITTED, EXPIRED, ABANDONED';

ALTER TABLE "COURSE" ADD FOREIGN KEY ("teacher_id") REFERENCES "USER_ACCOUNT" ("user_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "CHAPTER" ADD FOREIGN KEY ("course_id") REFERENCES "COURSE" ("course_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "COURSE_THUMBNAIL" ADD FOREIGN KEY ("course_id") REFERENCES "COURSE" ("course_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "LESSON" ADD FOREIGN KEY ("chapter_id") REFERENCES "CHAPTER" ("chapter_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "COURSE_CATEGORY" ADD FOREIGN KEY ("course_id") REFERENCES "COURSE" ("course_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "COURSE_CATEGORY" ADD FOREIGN KEY ("category_id") REFERENCES "CATEGORY" ("category_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "LESSON_RESOURCE" ADD FOREIGN KEY ("lesson_id") REFERENCES "LESSON" ("lesson_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "COURSE_ORDER" ADD FOREIGN KEY ("student_id") REFERENCES "USER_ACCOUNT" ("user_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "COURSE_ORDER" ADD FOREIGN KEY ("course_id") REFERENCES "COURSE" ("course_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "PAYMENT" ADD FOREIGN KEY ("order_id") REFERENCES "COURSE_ORDER" ("order_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "PAYMENT_EVENT" ADD FOREIGN KEY ("payment_id") REFERENCES "PAYMENT" ("payment_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "ENROLLMENT" ADD FOREIGN KEY ("student_id") REFERENCES "USER_ACCOUNT" ("user_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "ENROLLMENT" ADD FOREIGN KEY ("course_id") REFERENCES "COURSE" ("course_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "COURSE_ORDER" ADD FOREIGN KEY ("order_id") REFERENCES "ENROLLMENT" ("order_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "LESSON_PROGRESS" ADD FOREIGN KEY ("enrollment_id") REFERENCES "ENROLLMENT" ("enrollment_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "LESSON_PROGRESS" ADD FOREIGN KEY ("lesson_id") REFERENCES "LESSON" ("lesson_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "COURSE_REVIEW" ADD FOREIGN KEY ("course_id") REFERENCES "COURSE" ("course_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "COURSE_REVIEW" ADD FOREIGN KEY ("submitted_by") REFERENCES "USER_ACCOUNT" ("user_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "COURSE_REVIEW" ADD FOREIGN KEY ("reviewed_by") REFERENCES "USER_ACCOUNT" ("user_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "QUIZ" ADD FOREIGN KEY ("created_by") REFERENCES "USER_ACCOUNT" ("user_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "QUIZ" ADD FOREIGN KEY ("course_id") REFERENCES "COURSE" ("course_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "QUIZ" ADD FOREIGN KEY ("lesson_id") REFERENCES "LESSON" ("lesson_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "QUESTION" ADD FOREIGN KEY ("quiz_id") REFERENCES "QUIZ" ("quiz_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "QUESTION_OPTION" ADD FOREIGN KEY ("question_id") REFERENCES "QUESTION" ("question_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "QUESTION_TEXT_ANSWER" ADD FOREIGN KEY ("question_id") REFERENCES "QUESTION" ("question_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "QUESTION_NUMERIC_RULE" ADD FOREIGN KEY ("question_id") REFERENCES "QUESTION" ("question_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "QUESTION_REORDER_ITEM" ADD FOREIGN KEY ("question_id") REFERENCES "QUESTION" ("question_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "QUIZ_ATTEMPT" ADD FOREIGN KEY ("quiz_id") REFERENCES "QUIZ" ("quiz_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "QUIZ_ATTEMPT" ADD FOREIGN KEY ("student_id") REFERENCES "USER_ACCOUNT" ("user_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "ATTEMPT_ANSWER" ADD FOREIGN KEY ("attempt_id") REFERENCES "QUIZ_ATTEMPT" ("attempt_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "ATTEMPT_ANSWER" ADD FOREIGN KEY ("question_id") REFERENCES "QUESTION" ("question_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "ATTEMPT_ANSWER_OPTION" ADD FOREIGN KEY ("attempt_answer_id") REFERENCES "ATTEMPT_ANSWER" ("attempt_answer_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "ATTEMPT_ANSWER_OPTION" ADD FOREIGN KEY ("option_id") REFERENCES "QUESTION_OPTION" ("option_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "ATTEMPT_REORDER_ITEM" ADD FOREIGN KEY ("attempt_answer_id") REFERENCES "ATTEMPT_ANSWER" ("attempt_answer_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "ATTEMPT_REORDER_ITEM" ADD FOREIGN KEY ("reorder_item_id") REFERENCES "QUESTION_REORDER_ITEM" ("reorder_item_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "ATTEMPT_ANSWER_OPTION" ADD FOREIGN KEY ("attempt_answer_id", "question_id") REFERENCES "ATTEMPT_ANSWER" ("attempt_answer_id", "question_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "ATTEMPT_ANSWER_OPTION" ADD FOREIGN KEY ("option_id", "question_id") REFERENCES "QUESTION_OPTION" ("option_id", "question_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "ATTEMPT_REORDER_ITEM" ADD FOREIGN KEY ("attempt_answer_id", "question_id") REFERENCES "ATTEMPT_ANSWER" ("attempt_answer_id", "question_id") DEFERRABLE INITIALLY IMMEDIATE;

ALTER TABLE "ATTEMPT_REORDER_ITEM" ADD FOREIGN KEY ("reorder_item_id", "question_id") REFERENCES "QUESTION_REORDER_ITEM" ("reorder_item_id", "question_id") DEFERRABLE INITIALLY IMMEDIATE;
