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
