-- ============================================================================
-- CourseHub Oracle Bootstrap Script (Local Oracle DB — Run ONCE as SYS/SYSTEM)
-- Target PDB: FREEPDB1 (or your active Oracle PDB)
--
-- Creates 3 isolated, least-privilege Oracle users/schemas (1:1 per microservice):
--   1. CH_AUTH    -> backend/auth    (port 8081)
--   2. CH_USERS   -> backend/users   (port 8082)
--   3. CH_COURSES -> backend/courses (port 8083)
--
-- IMPORTANT:
--   - Replace the 3 placeholder passwords below to match backend/.env before running,
--     OR generate a filled temporary SQL via .\db-bootstrap\bootstrap-local.ps1.
--   - Each user receives ONLY schema-local DDL/session privileges (NO SELECT ANY TABLE).
-- ============================================================================

-- If connected to CDB$ROOT instead of FREEPDB1, uncomment the next line:
-- ALTER SESSION SET CONTAINER = FREEPDB1;

DECLARE
    PROCEDURE ensure_service_schema(p_username IN VARCHAR2, p_password IN VARCHAR2) IS
        v_count NUMBER;
        v_user  VARCHAR2(128) := UPPER(TRIM(p_username));
    BEGIN
        SELECT COUNT(*) INTO v_count FROM dba_users WHERE username = v_user;
        IF v_count = 0 THEN
            EXECUTE IMMEDIATE
                'CREATE USER ' || v_user ||
                ' IDENTIFIED BY "' || p_password || '"' ||
                ' DEFAULT TABLESPACE USERS TEMPORARY TABLESPACE TEMP QUOTA UNLIMITED ON USERS';
            DBMS_OUTPUT.PUT_LINE('Created schema/user: ' || v_user);
        ELSE
            EXECUTE IMMEDIATE 'ALTER USER ' || v_user || ' IDENTIFIED BY "' || p_password || '"';
            DBMS_OUTPUT.PUT_LINE('Updated existing schema/user: ' || v_user);
        END IF;

        EXECUTE IMMEDIATE 'GRANT CREATE SESSION, CREATE TABLE, CREATE SEQUENCE, CREATE VIEW TO ' || v_user;
        EXECUTE IMMEDIATE 'ALTER USER ' || v_user || ' QUOTA UNLIMITED ON USERS';
    END;
BEGIN
    ensure_service_schema('CH_AUTH',    'CHANGE_ME_AUTH_PASSWORD');
    ensure_service_schema('CH_USERS',   'CHANGE_ME_USERS_PASSWORD');
    ensure_service_schema('CH_COURSES', 'CHANGE_ME_COURSES_PASSWORD');
END;
/
