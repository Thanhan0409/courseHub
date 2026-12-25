#!/bin/bash
# ==============================================================================
# CourseHub Oracle Docker Bootstrap (runs automatically on first container init)
# Mounted at /container-entrypoint-initdb.d/01-create-schemas.sh in compose.oracle.yml
# Creates 1 isolated least-privilege Oracle user/schema per microservice on FREEPDB1.
# ==============================================================================
set -euo pipefail

PDB_NAME="${ORACLE_PDB:-FREEPDB1}"

AUTH_USER="${AUTH_DB_USERNAME:-CH_AUTH}"
AUTH_PASS="${AUTH_DB_PASSWORD:?Set AUTH_DB_PASSWORD in backend/.env}"

USERS_USER="${USERS_DB_USERNAME:-CH_USERS}"
USERS_PASS="${USERS_DB_PASSWORD:?Set USERS_DB_PASSWORD in backend/.env}"

COURSES_USER="${COURSES_DB_USERNAME:-CH_COURSES}"
COURSES_PASS="${COURSES_DB_PASSWORD:?Set COURSES_DB_PASSWORD in backend/.env}"

echo "Bootstrapping isolated CourseHub Oracle schemas on PDB ${PDB_NAME}: ${AUTH_USER}, ${USERS_USER}, ${COURSES_USER}"

sqlplus -s / as sysdba <<EOF
WHENEVER SQLERROR EXIT SQL.SQLCODE
ALTER SESSION SET CONTAINER = ${PDB_NAME};

DECLARE
    PROCEDURE ensure_service_schema(p_username IN VARCHAR2, p_password IN VARCHAR2) IS
        v_count NUMBER;
        v_user  VARCHAR2(128) := UPPER(TRIM(p_username));
    BEGIN
        SELECT COUNT(*) INTO v_count FROM dba_users WHERE username = v_user;
        IF v_count = 0 THEN
            EXECUTE IMMEDIATE 'CREATE USER ' || v_user || ' IDENTIFIED BY "' || p_password || '" DEFAULT TABLESPACE USERS TEMPORARY TABLESPACE TEMP QUOTA UNLIMITED ON USERS';
        END IF;

        -- Least-privilege grants: each microservice can only manage objects inside its own schema.
        -- Never grant SELECT ANY TABLE or cross-schema object privileges.
        EXECUTE IMMEDIATE 'GRANT CREATE SESSION, CREATE TABLE, CREATE SEQUENCE, CREATE VIEW TO ' || v_user;
        EXECUTE IMMEDIATE 'ALTER USER ' || v_user || ' QUOTA UNLIMITED ON USERS';
    END;
BEGIN
    ensure_service_schema('${AUTH_USER}', '${AUTH_PASS}');
    ensure_service_schema('${USERS_USER}', '${USERS_PASS}');
    ensure_service_schema('${COURSES_USER}', '${COURSES_PASS}');
END;
/
EXIT;
EOF

echo "CourseHub Oracle schemas bootstrapped successfully."
