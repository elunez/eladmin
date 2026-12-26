# ELADMIN JPA Backend

English | [简体中文](README.md) · [Project overview](../README.en.md) · [Frontend guide](../eladmin-web/README.en.md)

The backend is a modular Spring Boot 4.1.4 application that uses Spring Data JPA for data access. Maven builds the modules into a single application with `eladmin-server` as its entry point.

## Local development

1. Install JDK 17+ and Maven. Follow the [quick start](../README.en.md#quick-start) to set up MySQL and Redis. For a fresh database, select `eladmin` and import [eladmin.sql](../sql/eladmin.sql). Back up existing databases and use the relevant [upgrade scripts](../sql/upgrade/).
2. Open [pom.xml](pom.xml) in your IDE. The default profile is `dev`. Check MySQL settings in [application-dev.yml](eladmin-server/src/main/resources/config/application-dev.yml) and Redis settings (`spring.data.redis`) in [application.yml](eladmin-server/src/main/resources/config/application.yml). The default Redis database is `0`.
3. Run [EladminApplication](eladmin-server/src/main/java/vip/eladmin/EladminApplication.java). The default port is `8000`. Open the [API docs](http://localhost:8000/doc.html) or start the [frontend](../eladmin-web/README.en.md).

For production, review [application-prod.yml](eladmin-server/src/main/resources/config/application-prod.yml), configure the [JWT secret](../README.en.md#jwt-secret-in-production), and check the [Druid console](../README.en.md#druid-console-in-production) settings. The production database defaults to `eladmin`. Use `DB_NAME` to select a different database.

## Database dialect

The default dialect is `MySQLDialect` for MySQL 8.0+. Hibernate does not read database metadata at startup. For MariaDB 10.6+, check your JDBC connection settings and set `SPRING_JPA_DATABASE_PLATFORM=org.hibernate.dialect.MariaDBDialect` before starting the backend.

## Modules

| Module | Responsibility |
| --- | --- |
| [eladmin-server](eladmin-server/) | Startup and assembly, including `EladminApplication`, `AuthController`, and `MonitorController` |
| [eladmin-common](eladmin-common/) | Shared annotations, [cross-module interfaces](eladmin-common/src/main/java/vip/eladmin/common/api/), logging, rate limiting, exception handling, configuration, and utilities |
| [eladmin-system](eladmin-system/) | Authentication, authorization, users, roles, menus, departments, positions, dictionaries, and operation logs |
| [eladmin-gen](eladmin-modules/eladmin-gen/) | CRUD code generation, preview, and ZIP downloads for both the backend and frontend |
| [eladmin-quartz](eladmin-modules/eladmin-quartz/) | Job registration, scheduling, and execution logs |
| [eladmin-tools](eladmin-modules/eladmin-tools/) | Email, local storage, S3-compatible object storage, and Alipay |

## Pagination and data access

The first page of the user list uses `GET /api/users?page=0&size=10`. The [PageResult](eladmin-common/src/main/java/vip/eladmin/common/model/PageResult.java) response contains the records in `content` and the total count in `totalElements`.

[UserController](eladmin-system/src/main/java/vip/eladmin/system/controller/UserController.java) accepts a `Pageable`. [UserServiceImpl](eladmin-system/src/main/java/vip/eladmin/system/service/impl/UserServiceImpl.java) builds the query predicate with [QueryHelp](eladmin-common/src/main/java/vip/eladmin/common/utils/QueryHelp.java) and passes it to [UserRepository](eladmin-system/src/main/java/vip/eladmin/system/repository/UserRepository.java) for pagination.

## Code generation

You can preview code or download a ZIP before saving a table’s settings. The generator uses the table comment as the API name, falling back to the table name. Save the settings before writing files directly to the project.

| Setting | Default |
| --- | --- |
| Backend module | `eladmin-system` |
| Java package | `vip.eladmin.generated` |
| View directory | `generated/<table_name>` |
| Author | `ELADMIN`, configurable with `generator.default-author` |

- Enter a path relative to `eladmin-web/src/views`. For example, `system/report` produces `system/report/index.vue`. API files go into `eladmin-web/src/api`. For legacy absolute paths, the generator keeps only the part after `src/views`.
- The generator looks for `eladmin` near its working directory and `eladmin-web` alongside it. Set `generator.backend-root` and `generator.frontend-root` to override these locations.
- Select up to 100 tables across pages and click **批量下载** (Batch Download). The ZIP preserves the project layout for both backend and frontend code. Resolve any validation errors or output path conflicts before retrying.

## Tool permissions

| Action | Required permission |
| --- | --- |
| Generate code | `generator:manage` |
| Manage email | `email:manage` |
| Manage Alipay | `alipay:manage` |
| Execute database scripts | `database:execute`, plus `database:list` for access through the UI |

The initialization script defines these permissions. When upgrading, check the menu entries and role assignments. Add `database:execute` as a button under Database Management if missing. Grant it only to roles that run scripts. Users should sign in again after permission changes. Alipay verifies signatures on both synchronous returns and asynchronous notifications.

## Registering scheduled tasks

The scheduler runs only registered methods. [QuartzTasksConfig](eladmin-modules/eladmin-quartz/src/main/java/vip/eladmin/quartz/config/QuartzTasksConfig.java) registers `testTask.run`, `testTask.run1`, and `testTask.run2`. To register a custom no-argument method, declare a [QuartzTaskRegistration](eladmin-modules/eladmin-quartz/src/main/java/vip/eladmin/quartz/task/QuartzTaskRegistration.java) bean in a Spring configuration class.

```java
@Bean
public QuartzTaskRegistration reportTaskRun(ReportTask task) {
    return QuartzTaskRegistration.withoutArguments("reportTask", "run", task::run);
}
```

Use `withStringArgument` for a method that accepts one string. A blank parameter selects the no-argument method. A nonblank parameter selects the string method. Before upgrading, register your existing tasks with the same bean names, method names, and parameter types. At startup, the scheduler skips unregistered tasks and tasks with mismatched arguments.

For clustering, initialize the Quartz tables with [quartz.sql](../sql/quartz.sql) only on a fresh installation. Review [application-quartz.yml](eladmin-server/src/main/resources/config/application-quartz.yml) and activate `dev,quartz` locally or `prod,quartz` in production.

## Session upgrades

When upgrading from the JDK 8 edition, switch all instances together so that old and new versions never share a Redis database. Users must sign in again after the upgrade. Old sessions expire on their own. There is no need to flush Redis.

Session keys combine `online_session:`, the configured `jwt.online-key`, and the session ID. The default format is `online_session:online_token:{sessionId}`. To force a logout, pass the session ID returned by the online user list, which contains only IDs and display information.

## Password length on upgrade

Sign-in and password changes enforce a limit of 72 UTF-8 bytes. Before upgrading, make sure at least one administrator with `user:edit` can sign in within that limit. Users with longer passwords should change them beforehand. That administrator can reset passwords in User Management after the upgrade.

## SMTP credentials

Generate a key once with `openssl rand -base64 16` and set the same `SMTP_CREDENTIAL_KEY` on every instance. `application.yml` maps it to `smtp.credential-key`. Keep it across restarts. Without it, saving SMTP credentials and sending email both fail.

When upgrading from legacy DES credentials or rotating the key, enter and save the SMTP password or authorization code again under **工具管理 → 邮件管理** (Tools → Email Management). Legacy DES credentials are not migrated. The server encrypts saved credentials and returns only non-sensitive settings. Leave the password blank when editing unrelated fields.
