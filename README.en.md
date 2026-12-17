# ELADMIN Admin System · JPA Edition

[English](README.en.md) | [简体中文](README.md)

[![Apache 2.0](https://img.shields.io/badge/license-Apache%20License%202.0-blue.svg)](https://github.com/elunez/eladmin/blob/master/LICENSE)
[![Gitee stars](https://gitee.com/elunez/eladmin/badge/star.svg?theme=white)](https://gitee.com/elunez/eladmin)
[![GitHub stars](https://img.shields.io/github/stars/elunez/eladmin.svg?style=social&label=Stars)](https://github.com/elunez/eladmin)
[![GitHub forks](https://img.shields.io/github/forks/elunez/eladmin.svg?style=social&label=Fork)](https://github.com/elunez/eladmin)

ELADMIN is an admin system with a separated front end and back end. It uses Spring Boot 2.7.18, Spring Data JPA, Spring Security, JWT, Redis and Vue 3 (Vite + Element Plus + Pinia). The front-end source, back-end source and database initialization scripts all live in this repository.

- This edition: [GitHub](https://github.com/elunez/eladmin) · [Gitee](https://gitee.com/elunez/eladmin)
- MyBatis-Plus edition: [GitHub](https://github.com/elunez/eladmin-mp) · [Gitee](https://gitee.com/elunez/eladmin-mp)
- [Documentation](https://eladmin.vip) (Chinese) · [Online demo](https://eladmin.vip/demo/) (MyBatis-Plus edition)

The demo account is `admin` with the password `123456`.

> **Branches**: the default branch `master` is **JDK 8 + Vue 3 (Vite + Element Plus + Pinia)**. The older **JDK 8 + Vue 2** code is frozen on the [`jdk8-vue2` branch](https://github.com/elunez/eladmin/tree/jdk8-vue2). It gets no new features, and is kept only for reference and necessary security fixes.

> **Note**: the in-app UI, the SQL seed data, the code comments and the linked sub-READMEs ([eladmin/](eladmin/README.md), [eladmin-web/](eladmin-web/README.md)) are in Chinese.

## Quick Start

1. Prepare JDK 8, Maven, MySQL and Redis. Import [eladmin.sql](sql/eladmin.sql) to initialize the database. Import [quartz.sql](sql/quartz.sql) as well if you enable Quartz clustering.
2. Open [eladmin/pom.xml](eladmin/pom.xml) in your IDE. The `dev` profile is active by default. Configure MySQL and Redis in [application-dev.yml](eladmin/eladmin-server/src/main/resources/config/application-dev.yml) and [application.yml](eladmin/eladmin-server/src/main/resources/config/application.yml), then run [EladminApplication](eladmin/eladmin-server/src/main/java/vip/eladmin/EladminApplication.java) in `eladmin-server`. The back end listens on port `8000` by default.
3. From the repository root, go into `eladmin-web`, install the dependencies and start the front end. It is served at `http://localhost:8013` by default. For the required Node.js version and the production build command, see the [front-end README](eladmin-web/README.md) (Chinese).

   ```bash
   cd eladmin-web
   npm install
   npm run dev
   ```

## Project Layout

| Path | Purpose |
| --- | --- |
| [eladmin/](eladmin/README.md) | Maven back-end project: common, system, code generator, scheduled tasks, tools and the application assembly module |
| [eladmin-web/](eladmin-web/README.md) | Vue 3 front end (Vite + Element Plus + Pinia) |
| [sql/](sql/) | MySQL initialization script and Quartz clustering script |

## Features

- **System management** covers users, roles, departments, positions, menus and data dictionaries. The back end builds menus per role, and supports API permissions and department-level data permissions.
- **Authentication and monitoring** include JWT sessions, online-user management, a single-login-per-account limit and API rate limiting. Operation logs, exception logs, Druid SQL monitoring and server monitoring are provided.
- **Development and scheduling** include front-end and back-end CRUD code generation, generic table and dictionary components, and Quartz scheduled tasks.
- **Tools** include local storage, S3-compatible object storage, email and Alipay payment.

## JWT Secret in Production

Before enabling the `prod` profile, set the `JWT_BASE64_SECRET` environment variable. The secret is Base64-encoded and must decode to at least 64 bytes.

```bash
export JWT_BASE64_SECRET="$(openssl rand -base64 64 | tr -d '\n')"
```

The application refuses to start if the secret is missing, blank, not valid Base64, or shorter than 64 bytes after decoding. Store the secret safely and reuse it across restarts, containers and multiple instances of the same deployment. Users have to log in again after the secret is changed. The default secret in the `dev` profile is for local development only.

## Druid Console in Production

The Druid console is disabled in production by default. To enable it, set `DRUID_STAT_VIEW_ENABLED=true` and provide the login credentials through `DRUID_STAT_VIEW_USERNAME` and `DRUID_STAT_VIEW_PASSWORD`. If it is enabled and either credential is missing, the application refuses to start.

## Support the Project

[Donate](https://eladmin.vip/pages/030101/) (Chinese page)

## Credits

- Front-end template: [PanJiaChen](https://github.com/PanJiaChen/vue-element-admin)
- Generic CRUD components: [Moxun](https://github.com/moxun1639)
- Anonymous endpoints and Redis rate limiting: [j.yao.SUSE](https://github.com/everhopingandwaiting)
- Annotation-based generic queries: [d15801543974](https://github.com/d15801543974)
