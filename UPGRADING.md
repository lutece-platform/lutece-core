# Upgrading lutece-core

Steps that the upgrade scripts cannot do by themselves. Back up the database before an upgrade.

## 8.1.0

### Content-Security-Policy: hosts of the translation menu

8.1.0 adds a translation menu to the front office (Google Translate). Its script, styles, images and requests come from
these hosts, which the Content-Security-Policy of the pages must allow:

| Directive | Hosts |
|-----------|-------|
| `default-src` | `https://translate.googleapis.com` |
| `script-src` | `https://translate-pa.googleapis.com` `https://translate.googleapis.com` `https://translate.google.com/` |
| `style-src` | `https://www.gstatic.com` |
| `img-src` | `https://translate.google.com/` `https://translate.googleapis.com` `https://translate-pa.googleapis.com` `https://www.gstatic.com` `https://fonts.gstatic.com` `https://www.google.com` |
| `connect-src` | `https://translate-pa.googleapis.com` `https://translate.googleapis.com` `https://translate.google.com/` |

The upgrade script `update_db_lutece_core-8.0.2-8.1.0.sql` (changeset `rev10`) adds them only when the policy still
holds the default value of 8.0.0 and 8.0.1. A policy changed by the administrator is kept as it is, without these hosts:
the translation menu then stays empty or is blocked by the browser (errors `Refused to load ...` in the console).

The changeset `rev20` of the same script warns about it. When an active `Content-Security-Policy` header of type
`page` lacks one of these hosts, the Liquibase log of the upgrade shows:

```
WARNING: Executing ...update_db_lutece_core-8.0.2-8.1.0-rev20.sql... despite precondition failure due to onFail='WARN'
```

The warning is written when the upgrade script runs: Liquibase then records the changeset as run (it changes nothing in
the database), so it is not repeated at the next startups. To check a site later, run the query of the precondition
(`precondition-sql-check` of `rev20`): it returns the number of policies that lack a host.

What to do: in the back office, **System > Security headers**, open the `Content-Security-Policy` header of type
`page`, and add the hosts above to the directives of its value (and to the custom values by URL pattern, if any). A site
that does not use the translation menu (site property `menu.translate.langs` empty or holding the default language only)
can ignore the warning.

### Loggers of the classes and of the daemons
Two loggers are added to the `log4j2.xml` of the core. A site that has its own `log4j2.xml` should declare them too:

| Logger | Level | Content |
|--------|-------|---------|
| `lutece.daemon.<daemon id>` | `info` on `lutece.daemon` | one line per run that handled something: counts, errors, duration. A run with nothing to do is written at `debug` |
| the full name of the class | `info` on `fr.paris.lutece`, or the environment variable `LUTECE_LOG4J_LEVEL` | the messages of the core and of the plugins, which were written on `lutece.application` |

**This declaration is required in a site that has its own `log4j2.xml`**: without it, the warnings are lost and the errors are no longer in
`application.log` nor in `error.log`, because the default level is `error` on the console only:

```xml
<Logger name="fr.paris.lutece" level="info">
    <AppenderRef ref="Application"/>
    <AppenderRef ref="Error"/>
</Logger>
```

With the logging of Open Liberty there is nothing to declare: its default level is `info`. To change the level of a package, use the form
documented by Open Liberty in the `traceSpecification`: `fr.paris.lutece.plugins.<plugin>.*=fine`.

Keep `lutece.application`: `AppLogService` still writes on it, for the plugins that use it. The loggers of one subject do not change: `lutece.init`,
`lutece.daemon`, `lutece.mail`, `lutece.security`, `lutece.securityHeader`, `lutece.accessLogger`, `lutece.adminaccess`, `lutece.cache`, `lutece.mvc`,
`lutece.debug.sql`, `lutece.pool`, `liquibase`. A filter or an alert on `lutece.application` must be completed with `fr.paris.lutece`.

To get the `debug` messages of one plugin with its modules, set the level of its package, `fr.paris.lutece.plugins.<plugin>`; of one class, its full name.
In a new class, following the recommendation of Log4j:

```java
private static final Logger LOGGER = LogManager.getLogger( );
```

Messages that move: the messages `AccountLifeTimeDaemon - ...` and `AnonymizationService - ...` were written at `info` on
`lutece.application`; they are written at `debug` on `lutece.daemon.accountLifeTimeDaemon` and
`lutece.daemon.anonymizationDaemon`, and the counts are in the line of the run. The text shown in the daemons screen of
the back office does not change.

Errors that come back: a daemon that fails at each run (`Could not process Daemon`) and an SMTP server that cannot be
reached are written at `error` the first time, then the 10th, 100th, 1000th time and at least every 15 minutes, with the
number of times on this instance. The other times are written at `debug` without the stack. When it works again, one
line at `info` on `lutece.daemon.<daemon id>` tells how many times it failed. An alert that counts these errors must be
reviewed.

Two failures that left no line are now written the same way, without the message of their exception: a file store that cannot give a file to download
(`error`, one count per provider; a file unknown or refused, response code 4xx, stays at `debug`) and, in plugin-forms, a document that cannot be read
automatically (`warn`). A class of a plugin does the same with `RepeatedErrorLog`.

For a daemon of a plugin (needs lutece-core 8.1.0): call `countHandled( "document(s) archived", n )` and `countFailed( )` during the
run to get the line of the run. A scheduler of daemons other than the one of the core calls `DaemonRunner.run( id, daemon )`.

### Messages that become visible
The `info` messages were written on `lutece.application`, whose level is `warn`: nobody saw them. The ones that remain at `info` are now written. Those
that a visitor, a robot or a daemon can repeat many times go to `debug`: unknown page or XPage, error page, refused or expired file link, line of a CSV
file that cannot be read, workflow action skipped because another one is in progress. No message at `warn` or `error` is removed. These ones also change of
logger or of level:

| Message | Logger | Level |
|---------|--------|-------|
| `DOS Guard: n large request(s) refused since the last message, ...`: at most one line per minute, with the address of the last client | `lutece.security` | `warn` |
| `Portlet action refused: ...`, `Back office session ended: ...`: the user is named by its id | `lutece.security` | `warn` |
| `Authentication module loaded`, `Authentication service loaded`, `Links of the e-mails`, `default locale set to` | `lutece.init` | `info` |
| `Some daemons are still running, trying to interrupt them...` | `lutece.init` | `warn` |
| `The startup of the Lutece services failed: the cache and plugin status are not refreshed from the database` | `lutece.cache` | `warn` |
| attachment or image of a mail not found, theme that cannot be set (`debug` when the list of themes is read), cache of the stylesheets full, XSL rendering not available, alias portlet that shows nothing, deprecated property of the security tokens | the class | `warn` |

Details go to `debug` on the subject loggers: the steps of the cache configuration and each cache (`lutece.cache` keeps one line, `Cache manager ready:
provider ...`, and the number of caches is in the line of the components of `lutece.init`), each new connection of a pool, each mail sent (the daemon gives
the number of mails, a refused mail keeps its error).

A new error, `A collection cannot be converted to a list with the methods ...`, tells why `ReferenceList.convert` returns `null`.

### Messages shown when a file cannot be downloaded
The visitor no longer sees the text of the exception, only a translated message: link expired, access denied, unknown file (response code 4xx) or file that
cannot be downloaded at the moment. A file store provider that has its own message for the visitor gives its i18n key with `getI18nMessageKey( )` of its
`FileServiceException`; before, the text of the exception and the key itself were shown.

### Actions of the administrators in the access log
These actions are now written in the access log (`lutece.accessLogger.BO`), once they are done, with the access code of the administrator and the
identifiers only, never a value: plugin installed or uninstalled and pool changed (`lutece.admin.installPlugin`, `uninstallPlugin`, `modifyPluginPool`),
site properties (`modifySiteProperties`, the names of the keys), daemon started, stopped, run or rescheduled (`startDaemon`, `stopDaemon`, `runDaemon`,
`modifyDaemonInterval`), role created, modified or removed (`createRole`, `modifyRole`, `removeRole`),
administration role created, modified or removed, its permissions, and the users it is given to or withdrawn from (`createAdminRole`, `modifyAdminRole`,
`removeAdminRole`, `addAdminRolePermissions`, `removeAdminRolePermission`, `assignAdminRole`, `unassignAdminRole`), right given to or
withdrawn from a user (`assignRight`, `unassignRight`), workgroup and its users (`createWorkgroup`, `modifyWorkgroup`, `removeWorkgroup`,
`assignWorkgroup`, `unassignWorkgroup`), security header, its configuration and the sources declared by the plugins (`createSecurityHeader`,
`modifySecurityHeader`, `removeSecurityHeader`, `enableSecurityHeader`, `disableSecurityHeader`, `createSecurityHeaderConfigItem`,
`modifySecurityHeaderConfigItem`, `removeSecurityHeaderConfigItem`, `refuseContentSecurityPolicySources`, `allowContentSecurityPolicySources`), page
template (`modifyPageTemplate`, `removePageTemplate`), portlet template (`createPortletTemplate`, `modifyPortletTemplate`, `removePortletTemplate`),
commons of the templates (`activateCommonsInclude`), e-mail of the life of the accounts (`modifyAccountLifeTimeEmail`, the key of its template) and export
of the administrators (`exportAdminUsers`, type `READ`: the number of accounts and what was asked for). A back office screen writes its own actions with
`logAdminAction( ... )` of `AdminFeaturesPageJspBean`.

### Mails in the logs and in the daemons screen
The lines of `lutece.mail`, the errors of the mail daemon and the text of its last run no longer hold the addresses nor the
subject of the mails: `Mail 123 - 2 recipient(s) - Status [ OK ]`. The number is the id of the mail in the queue. The reason given
by the server is kept, the addresses in it are replaced by `[address]`. A script that reads these lines must be reviewed.

### Mails that were lost
Two cases where the mail daemon lost mails are fixed; there is nothing to configure:
* after each batch of `mail.daemon.count` mails (1000 by default), the next mail was taken from the queue and never sent;
* for a mail sent to each recipient apart (`setUniqueRecipientTo( true )`), when the connection to the SMTP server was lost, the
  recipients after the current one never received it. Those already served do not receive it twice.

The mails lost before the upgrade are no longer in the queue: they cannot be sent again.
