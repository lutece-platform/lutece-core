-- liquibase formatted sql
--
-- Brings a database of the released 8.1.0 to 8.1.1. These changes were first written in update_db_lutece_core-8.0.2-8.1.0.sql, after
-- 8.1.0 was built: a database already at 8.1.0 never runs a script whose target is 8.1.0 or below. The guards mark a change that is
-- already there as ran.
--

-- changeset core:update_db_lutece_core-8.1.0-8.1.1-rev1.sql dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment LUT-36145 : the value of a security header and its custom values by URL pattern accept 4096 characters (a Content-Security-Policy with the hosts of several services exceeds 1024)
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = database() AND table_name = 'core_admin_security_header' AND column_name = 'value' AND character_maximum_length < 4096
-- comment formerly update_db_lutece_core-8.0.2-8.1.0-rev18.sql
ALTER TABLE core_admin_security_header MODIFY value VARCHAR(4096) NOT NULL;

-- changeset core:update_db_lutece_core-8.1.0-8.1.1-rev2.sql dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment LUT-36145 : the custom values of a security header by URL pattern accept 4096 characters
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = database() AND table_name = 'core_admin_security_header_config_item' AND column_name = 'header_custom_value' AND character_maximum_length < 4096
-- comment formerly update_db_lutece_core-8.0.2-8.1.0-rev19.sql
ALTER TABLE core_admin_security_header_config_item MODIFY header_custom_value VARCHAR(4096) NULL;

-- changeset core:update_db_lutece_core-8.1.0-8.1.1-rev1-postgresql.sql dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment LUT-36145 : the same widening for PostgreSQL (ALTER COLUMN ... TYPE, standard SQL)
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'core_admin_security_header' AND column_name = 'value' AND character_maximum_length < 4096
-- comment formerly update_db_lutece_core-8.0.2-8.1.0-rev18-postgresql.sql
ALTER TABLE core_admin_security_header ALTER COLUMN value TYPE VARCHAR(4096);

-- changeset core:update_db_lutece_core-8.1.0-8.1.1-rev2-postgresql.sql dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment LUT-36145 : the same widening for PostgreSQL
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'core_admin_security_header_config_item' AND column_name = 'header_custom_value' AND character_maximum_length < 4096
-- comment formerly update_db_lutece_core-8.0.2-8.1.0-rev19-postgresql.sql
ALTER TABLE core_admin_security_header_config_item ALTER COLUMN header_custom_value TYPE VARCHAR(4096);

-- changeset core:update_db_lutece_core-8.1.0-8.1.1-rev3.sql
-- preconditions onFail:WARN onError:WARN
-- comment LUT-36152 : changeset rev10 of the script 8.0.2-8.1.0 updates the Content-Security-Policy of the pages only where it still holds the default value of 8.0.0 and 8.0.1. A policy changed by the administrator is kept, without the hosts of the translation menu (Google Translate) added in 8.1.0: this changeset only warns about it, it changes nothing. Hosts to add in the back office (System > Security headers > Content-Security-Policy): default-src https://translate.googleapis.com ; script-src https://translate-pa.googleapis.com https://translate.googleapis.com https://translate.google.com/ ; style-src https://www.gstatic.com ; img-src https://translate.google.com/ https://translate.googleapis.com https://translate-pa.googleapis.com https://www.gstatic.com https://fonts.gstatic.com https://www.google.com ; connect-src https://translate-pa.googleapis.com https://translate.googleapis.com https://translate.google.com/ . See UPGRADING.md, 8.1.0.
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM core_admin_security_header WHERE name = 'Content-Security-Policy' AND type = 'page' AND is_active = 1 AND ( value NOT LIKE '%https://translate.googleapis.com%' OR value NOT LIKE '%https://translate-pa.googleapis.com%' OR value NOT LIKE '%https://translate.google.com%' OR value NOT LIKE '%https://www.gstatic.com%' OR value NOT LIKE '%https://fonts.gstatic.com%' OR value NOT LIKE '%https://www.google.com%' )
-- comment formerly update_db_lutece_core-8.0.2-8.1.0-rev20.sql
UPDATE core_datastore SET entity_value = entity_value WHERE 1 = 0;

-- changeset core:update_db_lutece_core-8.1.0-8.1.1-rev4.sql
-- comment formerly update_db_lutece_core-8.0.2-8.1.0-rev21.sql
-- comment LUT-36165 : the upgrade 7.9.9-8.0.0 inserted, when the key was missing, a default e-mail pattern without its backquote (a backslash allowed instead). It is replaced by the default pattern of 8.1.0, where the backquote is written \x60; a pattern changed by the administrator is kept.
UPDATE core_datastore SET entity_value =
/*E*/'^[\\w_.\\-!\\#$\\%\\&''\\*\\+\\/\\=\\?\\^\\x60\\}\\{\\|\\~]+@[\\w_.\\-]+\\.[\\w]+$'
WHERE entity_key = 'core.advanced_parameters.email_pattern' AND entity_value =
/*E*/'^[\\w_.\\-!\\#$\\%\\&''\\*\\+\\/\\=\\?\\^\\\\}\\{\\|\\~]+@[\\w_.\\-]+\\.[\\w]+$';

-- changeset core:update_db_lutece_core-8.1.0-8.1.1-rev5-postgresql.sql dbms:postgresql
-- comment formerly update_db_lutece_core-8.0.2-8.1.0-rev22-postgresql.sql
-- comment LUT-36391 : case-insensitive collation (accent sensitive) for the columns that must be compared without case, as the default collation of MariaDB/MySQL does ; a plugin declares such a column with COLLATE lutece_ci in a changeset dbms:postgresql
CREATE COLLATION IF NOT EXISTS lutece_ci (provider = icu, locale = 'und-u-ks-level2', deterministic = false);

-- changeset core:update_db_lutece_core-8.1.0-8.1.1-rev6-postgresql.sql dbms:postgresql
-- preconditions onFail:CONTINUE onError:HALT onFailMessage:"lutece-core: some administrators have access codes that differ only by case, the column access_code stays compared with case. Remove the duplicates, then run the SQL of the release note of 8.1.1"
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM ( SELECT 'x' COLLATE lutece_ci AS probe ) p
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM ( SELECT LOWER( access_code ) FROM core_admin_user GROUP BY LOWER( access_code ) HAVING COUNT(*) > 1 ) d
-- comment formerly update_db_lutece_core-8.0.2-8.1.0-rev23-postgresql.sql
-- comment LUT-36396 : the access code of the administrators is compared without case, as the default collation of MariaDB/MySQL does (collation lutece_ci, changeset rev5). The column is converted only when no two access codes differ only by case: it is tried once, at the upgrade to 8.1.1: with duplicates, the access codes stay as they are (they are never changed automatically), remove the duplicates then run the SQL of the release note. Until then they stay compared with case
ALTER TABLE core_admin_user ALTER COLUMN access_code TYPE varchar(100) COLLATE lutece_ci;

-- changeset core:update_db_lutece_core-8.1.0-8.1.1-rev7-postgresql.sql dbms:postgresql
-- preconditions onFail:MARK_RAN onError:HALT
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM ( SELECT 'x' COLLATE lutece_ci AS probe ) p
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'core_connections_log' AND column_name = 'access_code' AND collation_name = 'lutece_ci'
-- comment formerly update_db_lutece_core-8.0.2-8.1.0-rev24-postgresql.sql
-- comment LUT-36396 : the failed connections of an access code are counted whatever its case (collation lutece_ci, changeset rev5)
ALTER TABLE core_connections_log ALTER COLUMN access_code TYPE varchar(100) COLLATE lutece_ci;

-- changeset core:update_db_lutece_core-8.1.0-8.1.1-rev8.sql dbms:mariadb,mysql
-- preconditions onFail:CONTINUE onError:HALT onFailMessage:"lutece-core: the constraint uk_core_admin_user_access_code is not added: it exists already, or some administrators share an access code. Remove the duplicates, then run the SQL of the release note of 8.1.1"
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.table_constraints WHERE constraint_schema = database() AND table_name = 'core_admin_user' AND constraint_name = 'uk_core_admin_user_access_code'
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM ( SELECT LOWER( access_code ) FROM core_admin_user GROUP BY LOWER( access_code ) HAVING COUNT(*) > 1 ) d
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM ( SELECT access_code FROM core_admin_user GROUP BY access_code HAVING COUNT(*) > 1 ) d
-- comment formerly update_db_lutece_core-8.0.2-8.1.0-rev25.sql
-- comment LUT-36402 : Two administrators can no longer get the same access code, whatever its case: the check of a free access code and the insert are two requests, two creations made at the same time both passed the check. The constraint is added only when no two access codes are equal without case; it is tried once, at the upgrade to 8.1.1: with duplicates, the access codes stay as they are (they are never changed automatically), remove the duplicates then run the SQL of the release note (compared without case, and with the collation of the column as the constraint compares them: case and accent insensitive by default on MariaDB/MySQL)
ALTER TABLE core_admin_user ADD CONSTRAINT uk_core_admin_user_access_code UNIQUE ( access_code );

-- changeset core:update_db_lutece_core-8.1.0-8.1.1-rev8-postgresql.sql dbms:postgresql
-- preconditions onFail:CONTINUE onError:HALT onFailMessage:"lutece-core: the constraint uk_core_admin_user_access_code is not added: it exists already, or some administrators share an access code. Remove the duplicates, then run the SQL of the release note of 8.1.1"
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.table_constraints WHERE constraint_schema = current_schema() AND table_name = 'core_admin_user' AND constraint_name = 'uk_core_admin_user_access_code'
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'core_admin_user' AND column_name = 'access_code' AND collation_name = 'lutece_ci'
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM ( SELECT access_code FROM core_admin_user GROUP BY access_code HAVING COUNT(*) > 1 ) d
-- comment formerly update_db_lutece_core-8.0.2-8.1.0-rev25-postgresql.sql
-- comment LUT-36402 : PostgreSQL twin of the changeset above, added once the column compares the access codes without case (collation lutece_ci, changeset rev6). Two administrators can no longer get the same access code, whatever its case: the check of a free access code and the insert are two requests, two creations made at the same time both passed the check. The constraint is added only when no two access codes are equal without case; it is tried once, at the upgrade to 8.1.1: with duplicates, the access codes stay as they are (they are never changed automatically), remove the duplicates then run the SQL of the release note
ALTER TABLE core_admin_user ADD CONSTRAINT uk_core_admin_user_access_code UNIQUE ( access_code );
