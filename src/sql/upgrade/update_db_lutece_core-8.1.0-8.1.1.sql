-- liquibase formatted sql
-- changeset core:update_db_lutece_core-8.1.0-8.1.1-rev1.sql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment The translation of the front office pages by Google starts only after a choice of the visitor in the menu. The former behavior (translation without asking, from the language of the browser) is an option, off by default.
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM core_datastore WHERE entity_key = 'portal.theme.site_property.menu.translate.auto.checkbox'
INSERT INTO core_datastore VALUES ('portal.theme.site_property.menu.translate.auto.checkbox', '0');
