-- liquibase formatted sql
-- changeset core:create_db_lutece_core.sql
-- preconditions onFail:MARK_RAN onError:WARN
--
-- Table structure for table core_admin_dashboard
--
DROP TABLE IF EXISTS core_admin_dashboard;
CREATE TABLE core_admin_dashboard (
	dashboard_name varchar(100) NOT NULL,
	dashboard_column int NOT NULL,
	dashboard_order int NOT NULL,
	PRIMARY KEY (dashboard_name)
);

--
-- Table structure for table core_admin_mailinglist
--
DROP TABLE IF EXISTS core_admin_mailinglist;
CREATE TABLE core_admin_mailinglist (
	id_mailinglist int AUTO_INCREMENT NOT NULL,
	name varchar(100) NOT NULL,
	description varchar(255) NOT NULL,
	workgroup varchar(50) NOT NULL,
	PRIMARY KEY (id_mailinglist)
);

--
-- Table structure for table core_admin_mailinglist_filter
--
DROP TABLE IF EXISTS core_admin_mailinglist_filter;
CREATE TABLE core_admin_mailinglist_filter (
	id_mailinglist int default 0 NOT NULL,
	workgroup varchar(50) NOT NULL,
	role varchar(50) NOT NULL,
	PRIMARY KEY (id_mailinglist,workgroup,role)
);

--
-- Table structure for table core_admin_right
--
DROP TABLE IF EXISTS core_admin_right;
CREATE TABLE core_admin_right (
	id_right varchar(255) default '' NOT NULL,
	name varchar(255) default NULL,
	level_right smallint default NULL,
	admin_url varchar(255) default NULL,
	description varchar(255) default NULL,
	is_updatable int default 0 NOT NULL,
	plugin_name varchar(50) default NULL,
	id_feature_group varchar(50) default NULL,
	icon_url varchar(255) default NULL,
	documentation_url varchar(255) default NULL,
	id_order int default NULL,
	is_external_feature SMALLINT default 0,
	PRIMARY KEY (id_right)
);

CREATE INDEX index_right ON core_admin_right (level_right,admin_url);

--
-- Table structure for table core_admin_role
--
DROP TABLE IF EXISTS core_admin_role;
CREATE TABLE core_admin_role (
	role_key varchar(50) default '' NOT NULL,
	role_description varchar(100) default '' NOT NULL,
	PRIMARY KEY (role_key)
);

--
-- Table structure for table core_admin_role_resource
--
DROP TABLE IF EXISTS core_admin_role_resource;
CREATE TABLE core_admin_role_resource (
	rbac_id int AUTO_INCREMENT NOT NULL,
	role_key varchar(50) default '' NOT NULL,
	resource_type varchar(50) default '' NOT NULL,
	resource_id varchar(50) default '' NOT NULL,
	permission varchar(50) default '' NOT NULL,
	PRIMARY KEY (rbac_id)
);

--
-- Table structure for table core_admin_user
--
DROP TABLE IF EXISTS core_admin_user;
CREATE TABLE core_admin_user (
	id_user int AUTO_INCREMENT NOT NULL,
	access_code varchar(100) default '' NOT NULL,
	last_name varchar(100) default '' NOT NULL,
	first_name varchar(100) default '' NOT NULL,
	email varchar(256) default '0' NOT NULL,
	status smallint default 0 NOT NULL,
	password LONG VARCHAR default NULL,
	locale varchar(10) default 'fr' NOT NULL,
	level_user smallint default 0 NOT NULL,
	reset_password smallint default 0 NOT NULL,
	accessibility_mode smallint default 0 NOT NULL,
	password_max_valid_date timestamp NULL,
	account_max_valid_date bigint NULL,
	nb_alerts_sent INTEGER DEFAULT 0 NOT NULL,
	last_login TIMESTAMP DEFAULT '1980-01-01 00:00:00',
	workgroup_key varchar(50) DEFAULT 'all',
	PRIMARY KEY (id_user)
);

--
-- Table structure for table core_admin_user_preferences 
--

DROP TABLE IF EXISTS core_admin_user_preferences;
CREATE TABLE core_admin_user_preferences (		
        id_user VARCHAR(100) NOT NULL,
        pref_key VARCHAR(100) NOT NULL,
        pref_value LONG VARCHAR,
        PRIMARY KEY ( id_user , pref_key)  
);

CREATE INDEX index_admin_user_preferences ON core_admin_user_preferences ( id_user );

--
-- Table structure for table core_admin_workgroup 
--
DROP TABLE IF EXISTS core_admin_workgroup;
CREATE TABLE core_admin_workgroup (
	workgroup_key varchar(50) NOT NULL,
	workgroup_description varchar(255) default NULL,
	PRIMARY KEY (workgroup_key)
);

--
-- Table structure for table core_admin_workgroup_user 
--
DROP TABLE IF EXISTS core_admin_workgroup_user;
CREATE TABLE core_admin_workgroup_user (
	workgroup_key varchar(50) NOT NULL,
	id_user int NOT NULL,
	PRIMARY KEY (workgroup_key,id_user)
);

--
-- Table structure for table core_connections_log
--
DROP TABLE IF EXISTS core_connections_log;
CREATE TABLE core_connections_log (
	access_code varchar(100) default NULL,
	ip_address varchar(63) default NULL,
	date_login timestamp default CURRENT_TIMESTAMP NOT NULL,
	login_status int default NULL
);

CREATE INDEX index_connections_log ON core_connections_log (ip_address,date_login);

--
-- Table structure for table core_admin_dashboard
--
DROP TABLE IF EXISTS core_dashboard;
CREATE TABLE core_dashboard (
	dashboard_name varchar(100) NOT NULL,
	dashboard_column int NOT NULL,
	dashboard_order int NOT NULL,
	PRIMARY KEY (dashboard_name)
);

DROP TABLE IF EXISTS core_datastore;
CREATE TABLE core_datastore (		
        entity_key VARCHAR(255) NOT NULL,
        entity_value LONG VARCHAR,
        PRIMARY KEY (entity_key)  
);


--
-- Table structure for table core_feature_group
--
DROP TABLE IF EXISTS core_feature_group;
CREATE TABLE core_feature_group (
	id_feature_group varchar(50) default '' NOT NULL,
	feature_group_description varchar(255) default NULL,
	feature_group_label varchar(100) default NULL,
	feature_group_order int default NULL,
	feature_group_icon varchar(255) default NULL,
	PRIMARY KEY (id_feature_group)
);

--
-- Table structure for table core_file
--
DROP TABLE IF EXISTS core_file;
CREATE TABLE core_file (
	id_file int AUTO_INCREMENT NOT NULL,
	title LONG VARCHAR DEFAULT NULL, 
	id_physical_file INT DEFAULT NULL,  
	file_size  INT DEFAULT NULL,
	mime_type VARCHAR(255) DEFAULT NULL,
	date_creation timestamp default NULL NULL,
	origin VARCHAR(255) DEFAULT NULL,
	PRIMARY KEY (id_file)
);

--
-- Table structure for table core_indexer_action
--
DROP TABLE IF EXISTS core_indexer_action;
CREATE TABLE  core_indexer_action (
  id_action int AUTO_INCREMENT NOT NULL,
  id_document varchar(255) NOT NULL,
  id_task int default 0 NOT NULL,
  indexer_name varchar(255) NOT NULL,
  id_portlet int default 0 NOT NULL,
  PRIMARY KEY (id_action)
);


--
-- Table structure for table core_level_right
--
DROP TABLE IF EXISTS core_level_right;
CREATE TABLE core_level_right (
	id_level smallint NOT NULL,
	name varchar(80) default NULL,
	PRIMARY KEY (id_level)
);


--
-- Table structure for table core_mail_queue
--
DROP TABLE IF EXISTS core_mail_queue;
CREATE TABLE core_mail_queue (
	id_mail_queue int AUTO_INCREMENT NOT NULL,
	is_locked smallint default 0,
	PRIMARY KEY (id_mail_queue)
);

CREATE INDEX is_locked_core_mail_queue ON core_mail_queue (is_locked);

--
-- Table structure for table core_mail_item
--
DROP TABLE IF EXISTS core_mail_item;
CREATE TABLE core_mail_item (
	id_mail_queue int default 0 NOT NULL,
	mail_item long varbinary,
	PRIMARY KEY (id_mail_queue)
);

--
-- Table structure for table core_page
--
DROP TABLE IF EXISTS core_page;
CREATE TABLE core_page (
	id_page int AUTO_INCREMENT NOT NULL,
	id_parent int default 0,
	name varchar(50) default '' NOT NULL,
	description long varchar,
	date_update timestamp default CURRENT_TIMESTAMP NOT NULL,
	status smallint default NULL,
	page_order int default 0,
	id_template int default NULL,
	date_creation timestamp default NULL NULL,
	role varchar(50) default NULL,
	code_theme varchar(80) default NULL,
	node_status smallint default 1 NOT NULL,
	image_content long varbinary,
	mime_type varchar(255) default 'NULL',
	meta_keywords varchar(255) default NULL,
	meta_description varchar(255) default NULL,
	id_authorization_node int default NULL,
	display_date_update smallint default 0 NOT NULL,
	is_manual_date_update smallint default 0 NOT NULL,
	PRIMARY KEY (id_page)
);

CREATE INDEX index_page ON core_page (id_template,id_parent);
CREATE INDEX index_childpage ON core_page (id_parent,page_order);

--
-- Table structure for table core_page_template
--
DROP TABLE IF EXISTS core_page_template;
CREATE TABLE core_page_template (
	id_template int AUTO_INCREMENT NOT NULL,
	description varchar(50) default NULL,
	file_name varchar(100) default NULL,
	picture varchar(50) default NULL,
	PRIMARY KEY (id_template)
);

--
-- Table structure for table core_physical_file
--
DROP TABLE IF EXISTS core_physical_file;
CREATE TABLE core_physical_file (
	id_physical_file int AUTO_INCREMENT NOT NULL,
	file_value LONG VARBINARY,  
	PRIMARY KEY (id_physical_file)
);

--
-- Table structure for table core_portal_component
--
DROP TABLE IF EXISTS core_portal_component;
CREATE TABLE core_portal_component (
	id_portal_component int default 0 NOT NULL,
	name varchar(50) default NULL,
	PRIMARY KEY (id_portal_component)
);

--
-- Table structure for table core_portlet
--
DROP TABLE IF EXISTS core_portlet;
CREATE TABLE core_portlet (
	id_portlet int AUTO_INCREMENT NOT NULL,
	id_portlet_type varchar(50) default NULL,
	id_page int default NULL,
	name varchar(70) default NULL,
	date_update timestamp default CURRENT_TIMESTAMP NOT NULL,
	status smallint default 0 NOT NULL,
	portlet_order int default NULL,
	column_no int default NULL,
	id_style int default NULL,
	accept_alias smallint default NULL,
	date_creation timestamp default NULL NULL,
	display_portlet_title int default 0 NOT NULL,
	role varchar(50) default NULL,
        device_display_flags int default 15 NOT NULL,
	PRIMARY KEY (id_portlet)
);

CREATE INDEX index_portlet ON core_portlet (id_page,id_portlet_type,id_style);

--
-- Table structure for table core_portlet_alias
--
DROP TABLE IF EXISTS core_portlet_alias;
CREATE TABLE core_portlet_alias (
	id_portlet int default 0 NOT NULL,
	id_alias int default 0 NOT NULL,
	PRIMARY KEY (id_portlet,id_alias)
);

--
-- Table structure for table core_portlet_type
--
DROP TABLE IF EXISTS core_portlet_type;
CREATE TABLE core_portlet_type (
	id_portlet_type varchar(50) default '0' NOT NULL,
	name varchar(255) default NULL,
	url_creation varchar(255) default NULL,
	url_update varchar(255) default NULL,
	home_class varchar(255) default NULL,
	plugin_name varchar(50) default NULL,
	url_docreate varchar(255) default NULL,
	create_script varchar(255) default NULL,
	create_specific varchar(255) default NULL,
	create_specific_form varchar(255) default NULL,
	url_domodify varchar(255) default NULL,
	modify_script varchar(255) default NULL,
	modify_specific varchar(255) default NULL,
	modify_specific_form varchar(255) default NULL,
	icon_name varchar(50) default NULL,
	PRIMARY KEY (id_portlet_type)
);

--
-- Table structure for table core_role
--
DROP TABLE IF EXISTS core_role;
CREATE TABLE core_role (
	role varchar(50) default '' NOT NULL,
	role_description varchar(255) default NULL,
	workgroup_key varchar(50) DEFAULT '' NOT NULL,
	PRIMARY KEY (role)
);

--
-- Table structure for table core_user_preferences 
--

DROP TABLE IF EXISTS core_user_preferences;
CREATE TABLE core_user_preferences (		
        id_user VARCHAR(100) NOT NULL,
        pref_key VARCHAR(100) NOT NULL,
        pref_value LONG VARCHAR,
        PRIMARY KEY ( id_user , pref_key)  
);

CREATE INDEX index_user_preferences ON core_user_preferences ( id_user );

--
-- Table structure for table core_user_right
--
DROP TABLE IF EXISTS core_user_right;
CREATE TABLE core_user_right (
	id_right varchar(255) default '' NOT NULL,
	id_user int default 0 NOT NULL,
	PRIMARY KEY (id_right,id_user)
);

CREATE INDEX index_user_right ON core_user_right (id_user);

--
-- Table structure for table core_user_role
--
DROP TABLE IF EXISTS core_user_role;
CREATE TABLE core_user_role (
	role_key varchar(50) default '' NOT NULL,
	id_user int default 0 NOT NULL,
	PRIMARY KEY (role_key,id_user)
);

--
--
--
DROP TABLE IF EXISTS core_id_generator;
CREATE TABLE core_id_generator (
	class_name varchar(250) default '' NOT NULL,
	current_value int default 0 NOT NULL,
	PRIMARY KEY (class_name)
);

--
-- Table structure for table core_attribute
--
DROP TABLE IF EXISTS core_attribute;
CREATE TABLE core_attribute (
	id_attribute int AUTO_INCREMENT NOT NULL,
	type_class_name VARCHAR(255) DEFAULT NULL,
	title LONG VARCHAR DEFAULT NULL,
	help_message LONG VARCHAR DEFAULT NULL,
	is_mandatory SMALLINT DEFAULT 0,
	is_shown_in_search SMALLINT DEFAULT 0,
	is_shown_in_result_list SMALLINT DEFAULT 0,
	is_field_in_line SMALLINT DEFAULT 0,
	attribute_position INT DEFAULT 0,
	plugin_name VARCHAR(255) DEFAULT NULL,
	anonymize SMALLINT DEFAULT NULL,
	PRIMARY KEY (id_attribute)
);

--
-- Table structure for table core_attribute_field
--
DROP TABLE IF EXISTS core_attribute_field;
CREATE TABLE core_attribute_field (
	id_field INT AUTO_INCREMENT NOT NULL,
	id_attribute INT DEFAULT NULL,
	title VARCHAR(255) DEFAULT NULL,
	DEFAULT_value LONG VARCHAR DEFAULT NULL,
	is_DEFAULT_value SMALLINT DEFAULT 0,
	height INT DEFAULT NULL,
	width INT DEFAULT NULL,
	max_size_enter INT DEFAULT NULL,
	is_multiple SMALLINT DEFAULT 0,
	field_position INT DEFAULT NULL,
	PRIMARY KEY (id_field)
);

--
-- Table structure for table core_admin_user_field
--
DROP TABLE IF EXISTS core_admin_user_field;
CREATE TABLE core_admin_user_field (
	id_user_field INT AUTO_INCREMENT NOT NULL,
	id_user INT DEFAULT NULL,
	id_attribute INT DEFAULT NULL,
	id_field INT DEFAULT NULL,
	id_file INT DEFAULT NULL,
	user_field_value LONG VARCHAR DEFAULT NULL,
	PRIMARY KEY (id_user_field)
);

CREATE INDEX core_admin_user_field_idx_file on core_admin_user_field (id_file);

--
-- Table structure for table core_search_parameter
--
DROP TABLE IF EXISTS core_search_parameter;
CREATE TABLE core_search_parameter (
    parameter_key VARCHAR(100) NOT NULL,
    parameter_value LONG VARCHAR,
    PRIMARY KEY (parameter_key) 
);

DROP TABLE IF EXISTS core_user_password_history;
CREATE  TABLE core_user_password_history (
  id_user INT NOT NULL ,
  password LONG VARCHAR NOT NULL ,
  date_password_change TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (id_user, date_password_change)
  );
  
DROP TABLE IF EXISTS core_admin_user_anonymize_field;
CREATE  TABLE core_admin_user_anonymize_field (
  field_name VARCHAR(100) NOT NULL ,
  anonymize SMALLINT NOT NULL ,
  PRIMARY KEY (field_name)
  );
  
DROP TABLE IF EXISTS core_template;
CREATE TABLE core_template (
  template_name VARCHAR(100) NOT NULL,
  template_value LONG VARCHAR NULL,
  PRIMARY KEY (template_name)
  );
  
DROP TABLE IF EXISTS core_text_editor;
CREATE TABLE core_text_editor (
  editor_name VARCHAR(255) NOT NULL,
  editor_description VARCHAR(255) NOT NULL,
  backOffice SMALLINT NOT NULL ,
  PRIMARY KEY  (editor_name, backOffice)
);

--
-- Table structure for table core_admin_security_header
--
DROP TABLE IF EXISTS core_admin_security_header;
CREATE TABLE core_admin_security_header (
  id_security_header SMALLINT AUTO_INCREMENT NOT NULL,
  name VARCHAR(60) NOT NULL,
  value VARCHAR(4096) NOT NULL,
  description VARCHAR(1024) DEFAULT NULL,
  type VARCHAR(10) NOT NULL,
  page_category VARCHAR(25) DEFAULT NULL,
  is_active SMALLINT DEFAULT 0,
  PRIMARY KEY  (id_security_header)
);

--
-- Table structure for table core_theme
--
DROP TABLE IF EXISTS core_theme;
CREATE TABLE  core_theme (
  code_theme varchar(25) NOT NULL,
  theme_description varchar(255),
  path_images varchar(255) NOT NULL,
  path_css varchar(255) NOT NULL,
  theme_author varchar(255),
  theme_author_url varchar(255),
  theme_version varchar(255) NOT NULL,
  theme_licence varchar(255) NOT NULL,
  path_js varchar(255) NOT NULL,
  PRIMARY KEY (code_theme)
);

--
-- Table structure for table core_admin_security_header_config_item
--
DROP TABLE IF EXISTS core_admin_security_header_config_item;
CREATE TABLE core_admin_security_header_config_item (
  id_config_item SMALLINT AUTO_INCREMENT NOT NULL,
  id_security_header SMALLINT NOT NULL,
  header_custom_value VARCHAR(4096) NULL,
  url_pattern VARCHAR(1024) NOT NULL,
  PRIMARY KEY  (id_config_item)
);
--
-- FreeMarker template chosen for each portlet (8.0.2). Replaces the XSL styles : 0 means the default template of the portlet type.
--
-- changeset core:create_db_lutece_core.sql-rev1.sql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = database() AND table_name = 'core_portlet' AND column_name = 'id_template'
ALTER TABLE core_portlet ADD COLUMN id_template int default 0 NOT NULL;

--
-- Table structure for table core_portlet_template
-- The FreeMarker templates available to render the portlets of a type. Managed from the back office (CORE_PORTLET_TEMPLATE_MANAGEMENT right).
--
-- changeset core:create_db_lutece_core.sql-rev2.sql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = database() AND table_name = 'core_portlet_template'
CREATE TABLE IF NOT EXISTS core_portlet_template (
	id_template int AUTO_INCREMENT NOT NULL,
	id_portlet_type varchar(50) default NULL,
	description varchar(255) default NULL,
	template_path varchar(255) default NULL,
	PRIMARY KEY (id_template)
);

--
-- Table structure for tables core_editor_profile and core_editor_profile_target
-- The profiles of the back office rich text editor, and the plugins, roles and workgroups they target. Managed in the "Text editor" tab of the technical settings.
--
-- changeset core:create_db_lutece_core.sql-rev3.sql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = database() AND table_name = 'core_editor_profile'
CREATE TABLE IF NOT EXISTS core_editor_profile (
	id_profile int AUTO_INCREMENT NOT NULL,
	name varchar(100) NOT NULL,
	description varchar(255) default NULL,
	editor_name varchar(255) default NULL,
	config LONG VARCHAR,
	priority int default 0 NOT NULL,
	is_default SMALLINT default 0 NOT NULL,
	PRIMARY KEY (id_profile)
);
-- changeset core:create_db_lutece_core.sql-rev4.sql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = database() AND table_name = 'core_editor_profile_target'
CREATE TABLE IF NOT EXISTS core_editor_profile_target (
	id_profile int NOT NULL,
	target_type varchar(20) NOT NULL,
	target_value varchar(255) NOT NULL,
	PRIMARY KEY (id_profile, target_type, target_value)
);
-- changeset core:create_db_lutece_core.sql-rev5-postgresql.sql dbms:postgresql
-- comment LUT-36391 : case-insensitive collation (accent sensitive) for the columns that must be compared without case, as the default collation of MariaDB/MySQL does ; a plugin declares such a column with COLLATE lutece_ci in a changeset dbms:postgresql
CREATE COLLATION IF NOT EXISTS lutece_ci (provider = icu, locale = 'und-u-ks-level2', deterministic = false);
-- changeset core:create_db_lutece_core.sql-rev6-postgresql.sql dbms:postgresql
-- preconditions onFail:HALT onError:HALT
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM ( SELECT 'x' COLLATE lutece_ci AS probe ) p
-- comment LUT-36396 : the access code of the administrators is compared without case, as the default collation of MariaDB/MySQL does, for the login and the failed connections of an access code (collation lutece_ci, created above)
ALTER TABLE core_admin_user ALTER COLUMN access_code TYPE varchar(100) COLLATE lutece_ci;
ALTER TABLE core_connections_log ALTER COLUMN access_code TYPE varchar(100) COLLATE lutece_ci;
-- changeset core:create_db_lutece_core.sql-rev7.sql dbms:mariadb,mysql
-- preconditions onFail:CONTINUE onError:HALT
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.table_constraints WHERE constraint_schema = database() AND table_name = 'core_admin_user' AND constraint_name = 'uk_core_admin_user_access_code'
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM ( SELECT LOWER( access_code ) FROM core_admin_user GROUP BY LOWER( access_code ) HAVING COUNT(*) > 1 ) d
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM ( SELECT access_code FROM core_admin_user GROUP BY access_code HAVING COUNT(*) > 1 ) d
-- comment LUT-36402 : Two administrators can no longer get the same access code, whatever its case: the check of a free access code and the insert are two requests, two creations made at the same time both passed the check. The constraint is added only when no two access codes are equal without case; while some are, the changeset is attempted again at each start and the access codes stay as they are: they are never changed automatically (compared without case, and with the collation of the column as the constraint compares them: case and accent insensitive by default on MariaDB/MySQL)
ALTER TABLE core_admin_user ADD CONSTRAINT uk_core_admin_user_access_code UNIQUE ( access_code );
-- changeset core:create_db_lutece_core.sql-rev7-postgresql.sql dbms:postgresql
-- preconditions onFail:CONTINUE onError:HALT
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.table_constraints WHERE constraint_schema = current_schema() AND table_name = 'core_admin_user' AND constraint_name = 'uk_core_admin_user_access_code'
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'core_admin_user' AND column_name = 'access_code' AND collation_name = 'lutece_ci'
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM ( SELECT access_code FROM core_admin_user GROUP BY access_code HAVING COUNT(*) > 1 ) d
-- comment LUT-36402 : PostgreSQL twin of the changeset above, added once the column compares the access codes without case (collation lutece_ci, changeset rev6). Two administrators can no longer get the same access code, whatever its case: the check of a free access code and the insert are two requests, two creations made at the same time both passed the check. The constraint is added only when no two access codes are equal without case; while some are, the changeset is attempted again at each start and the access codes stay as they are: they are never changed automatically
ALTER TABLE core_admin_user ADD CONSTRAINT uk_core_admin_user_access_code UNIQUE ( access_code );
