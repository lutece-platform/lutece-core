-- liquibase formatted sql
-- The changesets of 8.1.0. They were first appended to update_db_lutece_core-8.0.1-8.0.2.sql, a file a database created
-- with an 8.0.2 beta never runs. A database that already ran them from that file (same changeset id, other file) skips them:
-- each one is guarded by a precondition on its former id.

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev1.sql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment LUT-33153 : the XSS warning is plain text (written with textContent and escaped by the templates), no more HTML entities nor JavaScript escapes
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM DATABASECHANGELOG WHERE ID = 'update_db_lutece_core-8.0.1-8.0.2-rev36.sql'
UPDATE core_datastore SET entity_value = 'Les caractères < > # " et & sont interdits dans le contenu de votre message.'
WHERE entity_key = 'portal.theme.site_property.xss.xssMsg' AND entity_value LIKE 'Les caract%res &#60;%';

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev2.sql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment LUT-34109 : the parameters are no longer rejected nor rewritten on input; the browser check of the front office forms, which refused < > # " &, is emptied where it still holds its default value
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM DATABASECHANGELOG WHERE ID = 'update_db_lutece_core-8.0.1-8.0.2-rev37.sql'
UPDATE core_datastore SET entity_value = '' WHERE entity_key = 'portal.theme.site_property.xss.xssChars' AND entity_value = '<>#"&';

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev3.sql dbms:!postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment LUT-34109 : decodes, once, the HTML entities the removed input filter (sanitizeFilterMode) wrote into the plain text columns. Columns that hold HTML (templates, htmlblock site properties) are left as they are. Before the upgrade, back up the database; the values concerned are those of these columns matching LIKE '%&%;%' (queries in the ticket). A text in which a < was followed by a letter was cut by the filter at that point: that loss cannot be undone.
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM DATABASECHANGELOG WHERE ID = 'update_db_lutece_core-8.0.1-8.0.2-rev38.sql'
UPDATE core_admin_user SET last_name = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(last_name, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE last_name LIKE '%&%;%';
UPDATE core_admin_user SET first_name = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(first_name, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE first_name LIKE '%&%;%';
UPDATE core_admin_user SET email = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(email, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE email LIKE '%&%;%';
UPDATE core_admin_role SET role_description = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(role_description, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE role_description LIKE '%&%;%';
UPDATE core_admin_workgroup SET workgroup_description = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(workgroup_description, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE workgroup_description LIKE '%&%;%';
UPDATE core_role SET role_description = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(role_description, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE role_description LIKE '%&%;%';
UPDATE core_page SET name = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(name, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE name LIKE '%&%;%';
UPDATE core_page SET description = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(description, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE description LIKE '%&%;%';
UPDATE core_page SET meta_keywords = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(meta_keywords, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE meta_keywords LIKE '%&%;%';
UPDATE core_page SET meta_description = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(meta_description, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE meta_description LIKE '%&%;%';
UPDATE core_portlet SET name = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(name, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE name LIKE '%&%;%';
UPDATE core_admin_mailinglist SET name = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(name, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE name LIKE '%&%;%';
UPDATE core_admin_mailinglist SET description = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(description, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE description LIKE '%&%;%';
UPDATE core_attribute SET title = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(title, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE title LIKE '%&%;%';
UPDATE core_attribute SET help_message = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(help_message, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE help_message LIKE '%&%;%';
UPDATE core_attribute_field SET title = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(title, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE title LIKE '%&%;%';
UPDATE core_attribute_field SET DEFAULT_value = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(DEFAULT_value, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE DEFAULT_value LIKE '%&%;%';
UPDATE core_admin_user_field SET user_field_value = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(user_field_value, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE user_field_value LIKE '%&%;%';
UPDATE core_page_template SET description = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(description, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE description LIKE '%&%;%';
UPDATE core_datastore SET entity_value = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(entity_value, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', '`'), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE (entity_key LIKE 'portal.site.site_property.%' OR entity_key LIKE 'portal.theme.site_property.%') AND entity_key NOT LIKE '%.htmlblock' AND entity_key <> 'portal.theme.site_property.xss.xssMsg' AND entity_value LIKE '%&%;%';

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev3-postgresql.sql dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment LUT-34109 : the same decoding for PostgreSQL, where the rewriting rules of build.properties turn a backquote into a quote : the backquote is written chr(96)
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM DATABASECHANGELOG WHERE ID = 'update_db_lutece_core-8.0.1-8.0.2-rev38.sql'
UPDATE core_admin_user SET last_name = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(last_name, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', chr(96)), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE last_name LIKE '%&%;%';
UPDATE core_admin_user SET first_name = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(first_name, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', chr(96)), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE first_name LIKE '%&%;%';
UPDATE core_admin_user SET email = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(email, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', chr(96)), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE email LIKE '%&%;%';
UPDATE core_admin_role SET role_description = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(role_description, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', chr(96)), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE role_description LIKE '%&%;%';
UPDATE core_admin_workgroup SET workgroup_description = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(workgroup_description, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', chr(96)), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE workgroup_description LIKE '%&%;%';
UPDATE core_role SET role_description = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(role_description, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', chr(96)), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE role_description LIKE '%&%;%';
UPDATE core_page SET name = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(name, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', chr(96)), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE name LIKE '%&%;%';
UPDATE core_page SET description = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(description, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', chr(96)), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE description LIKE '%&%;%';
UPDATE core_page SET meta_keywords = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(meta_keywords, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', chr(96)), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE meta_keywords LIKE '%&%;%';
UPDATE core_page SET meta_description = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(meta_description, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', chr(96)), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE meta_description LIKE '%&%;%';
UPDATE core_portlet SET name = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(name, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', chr(96)), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE name LIKE '%&%;%';
UPDATE core_admin_mailinglist SET name = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(name, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', chr(96)), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE name LIKE '%&%;%';
UPDATE core_admin_mailinglist SET description = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(description, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', chr(96)), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE description LIKE '%&%;%';
UPDATE core_attribute SET title = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(title, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', chr(96)), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE title LIKE '%&%;%';
UPDATE core_attribute SET help_message = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(help_message, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', chr(96)), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE help_message LIKE '%&%;%';
UPDATE core_attribute_field SET title = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(title, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', chr(96)), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE title LIKE '%&%;%';
UPDATE core_attribute_field SET DEFAULT_value = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(DEFAULT_value, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', chr(96)), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE DEFAULT_value LIKE '%&%;%';
UPDATE core_admin_user_field SET user_field_value = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(user_field_value, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', chr(96)), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE user_field_value LIKE '%&%;%';
UPDATE core_page_template SET description = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(description, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', chr(96)), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE description LIKE '%&%;%';
UPDATE core_datastore SET entity_value = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(entity_value, '&#39;', ''''), '&#x27;', ''''), '&#34;', '"'), '&quot;', '"'), '&#96;', chr(96)), '&#61;', '='), '&#64;', '@'), '&#43;', '+'), '&lt;', '<'), '&gt;', '>'), '&amp;', '&') WHERE (entity_key LIKE 'portal.site.site_property.%' OR entity_key LIKE 'portal.theme.site_property.%') AND entity_key NOT LIKE '%.htmlblock' AND entity_key <> 'portal.theme.site_property.xss.xssMsg' AND entity_value LIKE '%&%;%';

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev4.sql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment markdown-text-editor, the front office editor: the textarea posts Markdown, turned into HTML by the BBCode parser service (BBCode is still understood).
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM DATABASECHANGELOG WHERE ID = 'update_db_lutece_core-8.0.1-8.0.2-rev39.sql'
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM core_text_editor WHERE editor_name = 'markdown' AND backOffice = 0
INSERT INTO core_text_editor VALUES ('markdown', 'portal.admindashboard.editors.labelFrontMarkdown', 0);

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev5.sql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment SCEditor is removed from the core: the front office moves to markdown-text-editor. The contents written in BBCode still render.
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM DATABASECHANGELOG WHERE ID = 'update_db_lutece_core-8.0.1-8.0.2-rev40.sql'
UPDATE core_datastore SET entity_value = 'markdown' WHERE entity_key = 'core.frontOffice.defaultEditor' AND entity_value = 'sceeditor';
DELETE FROM core_text_editor WHERE editor_name = 'sceeditor';

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev6.sql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment The front office validation messages written with JavaScript escapes by update_db_lutece_core-8.0.0-8.0.1-rev4.sql (stored without the backslash, caractu00e8res) or by the init script of 8.0.1 (an escape with its backslash): written again in UTF-8. A value changed by the administrator (without escape) is left as it is.
UPDATE core_datastore SET entity_value = 'La valeur doit être supérieure ou égale à {min}.' WHERE entity_key = 'portal.theme.site_property.formvalidation.msg.min' AND entity_value LIKE '%u00%';
UPDATE core_datastore SET entity_value = 'La valeur doit être inférieure ou égale à {max}.' WHERE entity_key = 'portal.theme.site_property.formvalidation.msg.max' AND entity_value LIKE '%u00%';
UPDATE core_datastore SET entity_value = 'Ce champ doit contenir au moins {minlength} caractères.' WHERE entity_key = 'portal.theme.site_property.formvalidation.msg.minlength' AND entity_value LIKE '%u00%';
UPDATE core_datastore SET entity_value = 'Ce champ ne doit pas dépasser {maxlength} caractères.' WHERE entity_key = 'portal.theme.site_property.formvalidation.msg.maxlength' AND entity_value LIKE '%u00%';
UPDATE core_datastore SET entity_value = 'La valeur doit être un multiple de {step}.' WHERE entity_key = 'portal.theme.site_property.formvalidation.msg.step' AND entity_value LIKE '%u00%';
UPDATE core_datastore SET entity_value = 'Veuillez saisir un numéro de téléphone valide.' WHERE entity_key = 'portal.theme.site_property.formvalidation.msg.tel' AND entity_value LIKE '%u00%';
UPDATE core_datastore SET entity_value = 'Veuillez sélectionner un fichier valide.' WHERE entity_key = 'portal.theme.site_property.formvalidation.msg.file' AND entity_value LIKE '%u00%';
UPDATE core_datastore SET entity_value = 'Type de fichier non autorisé. Types acceptés : {accept}.' WHERE entity_key = 'portal.theme.site_property.formvalidation.msg.filetype' AND entity_value LIKE '%u00%';

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev7.sql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment The right of the management of the levels, created by the install script only since 8.0.2-beta-03. The upgrade creates the right without granting it: the administrators give it to the users who need it.
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM core_admin_right WHERE id_right = 'CORE_LEVEL_MANAGEMENT'
INSERT INTO core_admin_right VALUES ('CORE_LEVEL_MANAGEMENT', 'portal.users.adminFeature.level_management.name', 0, NULL, 'portal.users.adminFeature.level_management.description', 1, '', 'SYSTEM', 'ti ti-gavel', NULL, 11, 0);

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev8.sql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment The languages of the translation menu, created by the install script only
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM core_datastore WHERE entity_key = 'portal.theme.site_property.menu.translate.langs.textblock'
INSERT INTO core_datastore VALUES ('portal.theme.site_property.menu.translate.langs.textblock', 'en,es,it,da,nl,de,tr,ko,zh-CN');

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev9.sql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment The search of the translation menu, created by the install script only
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM core_datastore WHERE entity_key = 'portal.theme.site_property.menu.translate.search.checkbox'
INSERT INTO core_datastore VALUES ('portal.theme.site_property.menu.translate.search.checkbox', '1');

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev10.sql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment The Content Security Policy of the pages allows the hosts of the translation script (Google Translate), as the install script does. Only the policy still holding the default value of 8.0.0 and 8.0.1 is changed: a policy changed by the administrator is left as it is.
UPDATE core_admin_security_header SET value = 'default-src ''self'' https://translate.googleapis.com ; script-src ''self'' ''unsafe-inline'' https://translate-pa.googleapis.com https://translate.googleapis.com https://translate.google.com/; style-src ''self'' ''unsafe-inline'' https://www.gstatic.com; img-src ''self'' data: blob: https://translate.google.com/ https://translate.googleapis.com https://translate-pa.googleapis.com https://www.gstatic.com https://fonts.gstatic.com https://www.google.com ; connect-src ''self'' blob: https://translate-pa.googleapis.com https://translate.googleapis.com https://translate.google.com/; object-src ''none''; font-src ''self'' data:;form-action ''self''; frame-ancestors ''self''; upgrade-insecure-requests' WHERE name = 'Content-Security-Policy' AND type = 'page' AND value = 'default-src ''self''; script-src ''self'' ''unsafe-inline''; style-src ''self'' ''unsafe-inline''; img-src ''self'' data: blob:; connect-src ''self'' blob:; object-src ''none''; font-src ''self'' data:;form-action ''self''; frame-ancestors ''self''; upgrade-insecure-requests';

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev11.sql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment The back office site property choosing the display of the vertical menu, created by the install script only
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM core_datastore WHERE entity_key = 'portal.site.site_property.layout.menu.sidebar.select'
INSERT INTO core_datastore VALUES ('portal.site.site_property.layout.menu.sidebar.select', 'default');

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev12.sql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment The options of the display of the vertical menu, created by the install script only
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM core_datastore WHERE entity_key = 'portal.site.site_property.layout.menu.sidebar.select.options'
INSERT INTO core_datastore VALUES ('portal.site.site_property.layout.menu.sidebar.select.options', 'default|folded|folded-hover');

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev13.sql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment The site property that shows or hides the notifications button of the BO header (shown by default)
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM core_datastore WHERE entity_key = 'portal.site.site_property.layout.user.notification.show.checkbox'
INSERT INTO core_datastore VALUES ('portal.site.site_property.layout.user.notification.show.checkbox', '1');

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev14.sql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment The site property that shows or hides the apps button of the BO header, the shortcuts of the user (shown by default)
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM core_datastore WHERE entity_key = 'portal.site.site_property.layout.user.apps.show.checkbox'
INSERT INTO core_datastore VALUES ('portal.site.site_property.layout.user.apps.show.checkbox', '1');

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev15.sql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment The old browser warning (site property bannerBrowserWarning and the bowser library) is removed from the front office
DELETE FROM core_datastore WHERE entity_key = 'portal.theme.site_property.bannerBrowserWarning.checkbox';

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev16.sql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment The failures of an access code lock this access code only; locking an address is optional (0: off)
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM core_datastore WHERE entity_key = 'core.advanced_parameters.access_failures_max_ip'
INSERT INTO core_datastore (entity_key, entity_value) VALUES ('core.advanced_parameters.access_failures_max_ip', '0');

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev17.sql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment The image of an attribute of an administrator is stored, read and removed by defaultDatabaseFileStoreProvider, which only
-- comment knows the files that have its name as origin. The files stored before 7.0.7 have no origin: those referenced by an attribute
-- comment get it, by reference only. No file that already has an origin is changed. Run again, it changes nothing.
UPDATE core_file SET origin = 'defaultDatabaseFileStoreProvider'
WHERE origin IS NULL
  AND id_file IN ( SELECT id_file FROM core_admin_user_field WHERE id_file IS NOT NULL );

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev18.sql dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment LUT-36145 : the value of a security header and its custom values by URL pattern accept 4096 characters (a Content-Security-Policy with the hosts of several services exceeds 1024)
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = database() AND table_name = 'core_admin_security_header' AND column_name = 'value' AND character_maximum_length < 4096
ALTER TABLE core_admin_security_header MODIFY value VARCHAR(4096) NOT NULL;

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev19.sql dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment LUT-36145 : the custom values of a security header by URL pattern accept 4096 characters
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = database() AND table_name = 'core_admin_security_header_config_item' AND column_name = 'header_custom_value' AND character_maximum_length < 4096
ALTER TABLE core_admin_security_header_config_item MODIFY header_custom_value VARCHAR(4096) NULL;

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev18-postgresql.sql dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment LUT-36145 : the same widening for PostgreSQL (ALTER COLUMN ... TYPE, standard SQL)
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'core_admin_security_header' AND column_name = 'value' AND character_maximum_length < 4096
ALTER TABLE core_admin_security_header ALTER COLUMN value TYPE VARCHAR(4096);

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev19-postgresql.sql dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- comment LUT-36145 : the same widening for PostgreSQL
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'core_admin_security_header_config_item' AND column_name = 'header_custom_value' AND character_maximum_length < 4096
ALTER TABLE core_admin_security_header_config_item ALTER COLUMN header_custom_value TYPE VARCHAR(4096);

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev20.sql
-- preconditions onFail:WARN onError:WARN
-- comment LUT-36152 : rev10 updates the Content-Security-Policy of the pages only where it still holds the default value of 8.0.0 and 8.0.1. A policy changed by the administrator is kept, without the hosts of the translation menu (Google Translate) added in 8.1.0: this changeset only warns about it, it changes nothing. Hosts to add in the back office (System > Security headers > Content-Security-Policy): default-src https://translate.googleapis.com ; script-src https://translate-pa.googleapis.com https://translate.googleapis.com https://translate.google.com/ ; style-src https://www.gstatic.com ; img-src https://translate.google.com/ https://translate.googleapis.com https://translate-pa.googleapis.com https://www.gstatic.com https://fonts.gstatic.com https://www.google.com ; connect-src https://translate-pa.googleapis.com https://translate.googleapis.com https://translate.google.com/ . See UPGRADING.md, 8.1.0.
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM core_admin_security_header WHERE name = 'Content-Security-Policy' AND type = 'page' AND is_active = 1 AND ( value NOT LIKE '%https://translate.googleapis.com%' OR value NOT LIKE '%https://translate-pa.googleapis.com%' OR value NOT LIKE '%https://translate.google.com%' OR value NOT LIKE '%https://www.gstatic.com%' OR value NOT LIKE '%https://fonts.gstatic.com%' OR value NOT LIKE '%https://www.google.com%' )
UPDATE core_datastore SET entity_value = entity_value WHERE 1 = 0;

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev21.sql
-- comment LUT-36165 : the upgrade 7.9.9-8.0.0 inserted, when the key was missing, a default e-mail pattern without its backquote (a backslash allowed instead). It is replaced by the default pattern of 8.1.0, where the backquote is written \x60; a pattern changed by the administrator is kept.
UPDATE core_datastore SET entity_value =
/*E*/'^[\\w_.\\-!\\#$\\%\\&''\\*\\+\\/\\=\\?\\^\\x60\\}\\{\\|\\~]+@[\\w_.\\-]+\\.[\\w]+$'
WHERE entity_key = 'core.advanced_parameters.email_pattern' AND entity_value =
/*E*/'^[\\w_.\\-!\\#$\\%\\&''\\*\\+\\/\\=\\?\\^\\\\}\\{\\|\\~]+@[\\w_.\\-]+\\.[\\w]+$';

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev22-postgresql.sql dbms:postgresql
-- comment LUT-36391 : case-insensitive collation (accent sensitive) for the columns that must be compared without case, as the default collation of MariaDB/MySQL does ; a plugin declares such a column with COLLATE lutece_ci in a changeset dbms:postgresql
CREATE COLLATION IF NOT EXISTS lutece_ci (provider = icu, locale = 'und-u-ks-level2', deterministic = false);

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev23-postgresql.sql dbms:postgresql
-- preconditions onFail:CONTINUE onError:HALT
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM ( SELECT 'x' COLLATE lutece_ci AS probe ) p
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM ( SELECT LOWER( access_code ) FROM core_admin_user GROUP BY LOWER( access_code ) HAVING COUNT(*) > 1 ) d
-- comment LUT-36396 : the access code of the administrators is compared without case, as the default collation of MariaDB/MySQL does (collation lutece_ci, changeset rev22). The column is converted only when no two access codes differ only by case: while some do, the changeset is attempted again at each start and the access codes stay compared with case, as before; they are never changed automatically
ALTER TABLE core_admin_user ALTER COLUMN access_code TYPE varchar(100) COLLATE lutece_ci;

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev24-postgresql.sql dbms:postgresql
-- preconditions onFail:MARK_RAN onError:HALT
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM ( SELECT 'x' COLLATE lutece_ci AS probe ) p
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'core_connections_log' AND column_name = 'access_code' AND collation_name = 'lutece_ci'
-- comment LUT-36396 : the failed connections of an access code are counted whatever its case (collation lutece_ci, changeset rev22)
ALTER TABLE core_connections_log ALTER COLUMN access_code TYPE varchar(100) COLLATE lutece_ci;

-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev25.sql dbms:mariadb,mysql
-- preconditions onFail:CONTINUE onError:HALT
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.table_constraints WHERE constraint_schema = database() AND table_name = 'core_admin_user' AND constraint_name = 'uk_core_admin_user_access_code'
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM ( SELECT LOWER( access_code ) FROM core_admin_user GROUP BY LOWER( access_code ) HAVING COUNT(*) > 1 ) d
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM ( SELECT access_code FROM core_admin_user GROUP BY access_code HAVING COUNT(*) > 1 ) d
-- comment LUT-36402 : Two administrators can no longer get the same access code, whatever its case: the check of a free access code and the insert are two requests, two creations made at the same time both passed the check. The constraint is added only when no two access codes are equal without case; while some are, the changeset is attempted again at each start and the access codes stay as they are: they are never changed automatically (compared without case, and with the collation of the column as the constraint compares them: case and accent insensitive by default on MariaDB/MySQL)
ALTER TABLE core_admin_user ADD CONSTRAINT uk_core_admin_user_access_code UNIQUE ( access_code );
-- changeset core:update_db_lutece_core-8.0.2-8.1.0-rev25-postgresql.sql dbms:postgresql
-- preconditions onFail:CONTINUE onError:HALT
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.table_constraints WHERE constraint_schema = current_schema() AND table_name = 'core_admin_user' AND constraint_name = 'uk_core_admin_user_access_code'
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'core_admin_user' AND column_name = 'access_code' AND collation_name = 'lutece_ci'
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM ( SELECT access_code FROM core_admin_user GROUP BY access_code HAVING COUNT(*) > 1 ) d
-- comment LUT-36402 : PostgreSQL twin of the changeset above, added once the column compares the access codes without case (collation lutece_ci, changeset rev23). Two administrators can no longer get the same access code, whatever its case: the check of a free access code and the insert are two requests, two creations made at the same time both passed the check. The constraint is added only when no two access codes are equal without case; while some are, the changeset is attempted again at each start and the access codes stay as they are: they are never changed automatically
ALTER TABLE core_admin_user ADD CONSTRAINT uk_core_admin_user_access_code UNIQUE ( access_code );
