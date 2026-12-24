-- ============================================================================
-- CourseHub Oracle Database Schema — V4 Migration
-- 1. Enrich CHAPTER with DISPLAY_ORDER and audit timestamps.
-- 2. Enrich LESSON with DESCRIPTION (VARCHAR2, avoiding LOB overhead),
--    IS_PREVIEW flag, and audit timestamps.
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 1. Chapter Ordering & Audit Timestamps
-- ----------------------------------------------------------------------------
ALTER TABLE CHAPTER ADD (
    DISPLAY_ORDER NUMBER(10, 0) DEFAULT 0 NOT NULL,
    CREATED_AT    TIMESTAMP DEFAULT SYSTIMESTAMP NOT NULL,
    UPDATED_AT    TIMESTAMP DEFAULT SYSTIMESTAMP NOT NULL
);

ALTER TABLE CHAPTER ADD CONSTRAINT CK_CHAPTER_DISPLAY_ORDER
    CHECK (DISPLAY_ORDER >= 0);

COMMENT ON COLUMN CHAPTER.DISPLAY_ORDER IS 'Thu tu hien thi chuong trong khoa hoc (>= 0)';

-- ----------------------------------------------------------------------------
-- 2. Lesson Description, Preview Flag & Audit Timestamps
-- ----------------------------------------------------------------------------
ALTER TABLE LESSON ADD (
    DESCRIPTION VARCHAR2(2000 CHAR),
    IS_PREVIEW  NUMBER(1) DEFAULT 0 NOT NULL,
    CREATED_AT  TIMESTAMP DEFAULT SYSTIMESTAMP NOT NULL,
    UPDATED_AT  TIMESTAMP DEFAULT SYSTIMESTAMP NOT NULL
);

ALTER TABLE LESSON ADD CONSTRAINT CK_LESSON_IS_PREVIEW
    CHECK (IS_PREVIEW IN (0, 1));

COMMENT ON COLUMN LESSON.DESCRIPTION IS 'Noi dung tom tat va muc tieu hoc tap cua bai hoc';
COMMENT ON COLUMN LESSON.IS_PREVIEW IS '0 = chi hoc vien da ghi danh, 1 = cho phep hoc thu mien phi';
