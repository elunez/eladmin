# ELADMIN Admin System · JPA Edition

English | [简体中文](README.md) · [Backend guide](eladmin/README.en.md) · [Frontend guide](eladmin-web/README.en.md)

[![Apache 2.0](https://img.shields.io/badge/license-Apache%20License%202.0-blue.svg)](https://github.com/elunez/eladmin/blob/master/LICENSE)
[![Gitee stars](https://gitee.com/elunez/eladmin/badge/star.svg?theme=white)](https://gitee.com/elunez/eladmin)
[![GitHub stars](https://img.shields.io/github/stars/elunez/eladmin.svg?style=social&label=Stars)](https://github.com/elunez/eladmin)
[![GitHub forks](https://img.shields.io/github/forks/elunez/eladmin.svg?style=social&label=Fork)](https://github.com/elunez/eladmin)

ELADMIN is an admin system built with Spring Boot and Vue 2. This edition uses Spring Data JPA for data access and includes user and permission management, monitoring, scheduled jobs, and code generation for both the backend and frontend.

[Documentation](https://eladmin.vip/en/) · [Desktop demo (MyBatis-Plus)](https://eladmin.vip/demo/)

Sign in to the demo as `admin` with the password `123456`. The user interface, seed data, and source comments are in Chinese.

## Quick start

You need JDK 8, Maven, MySQL, Redis, Node.js 22+, and npm 10+.

### 1. Initialize the database

Create and select a new MySQL database named `eladmin`, then import [eladmin.sql](sql/eladmin.sql). For Quartz clustering, also import [quartz.sql](sql/quartz.sql).

> **Do not rerun the initialization scripts on an existing database.** Both scripts drop and recreate tables. Before upgrading, back up your data and apply the relevant [upgrade scripts](sql/upgrade/).

### 2. Start the backend

Import [eladmin/pom.xml](eladmin/pom.xml) into your IDE. The default profile is `dev`. Configure MySQL in [application-dev.yml](eladmin/eladmin-server/src/main/resources/config/application-dev.yml) and check the Redis connection in [application.yml](eladmin/eladmin-server/src/main/resources/config/application.yml). Redis defaults to database `0`.

Run [EladminApplication](eladmin/eladmin-server/src/main/java/vip/eladmin/EladminApplication.java). The backend listens on port `8000` by default. Open [Knife4j](http://localhost:8000/doc.html) to browse the API.

### 3. Start the frontend

Run these commands from the repository root.

```bash
cd eladmin-web
npm install
npm run dev
```

Open the [admin console](http://localhost:8013/). See the [frontend guide](eladmin-web/README.en.md) for API settings and production builds.

## Project layout

| Directory | Technologies and contents |
| --- | --- |
| [eladmin/](eladmin/README.en.md) | Spring Boot 2.7.18, Spring Data JPA, Spring Security, JWT, and Redis |
| [eladmin-web/](eladmin-web/README.en.md) | Vue 2.7, Vue CLI, Element UI, and Vuex |
| [sql/](sql/) | Initialization scripts for application and Quartz tables, plus database upgrades |

## Features

- **Administration** covers users, roles, departments, positions, menus, and dictionaries. Assign menus, API permissions, and department-level data access by role.
- **Authentication and monitoring** include JWT sessions, online user management, single-session limits, API rate limiting, operation and exception logs, SQL monitoring, and server metrics.
- **Development and scheduling** include CRUD code generation for both the backend and frontend, reusable table and dictionary components, Quartz jobs, and execution logs.
- **Integrations** include local storage, S3-compatible object storage, email, and Alipay.

## JWT secret in production

Before enabling `prod`, generate and securely store `JWT_BASE64_SECRET`. Run this command once to generate the secret and export it in the current shell.

```bash
export JWT_BASE64_SECRET="$(openssl rand -base64 64 | tr -d '\n')"
```

The application refuses to start if the value is missing, blank, invalid Base64, or shorter than 64 bytes after decoding. Reuse the secret across restarts, containers, and instances in the same deployment. Rotating it requires users to sign in again. Use the default `dev` secret only for local development.

## Druid console in production

The Druid console is disabled by default in production. To enable it, set `DRUID_STAT_VIEW_ENABLED=true` and supply both `DRUID_STAT_VIEW_USERNAME` and `DRUID_STAT_VIEW_PASSWORD`. With the console enabled, the application refuses to start if either credential is missing.

## Source code

| Edition | Repositories |
| --- | --- |
| JPA | [GitHub](https://github.com/elunez/eladmin) · [Gitee](https://gitee.com/elunez/eladmin) |
| MyBatis-Plus | [GitHub](https://github.com/elunez/eladmin-mp) · [Gitee](https://gitee.com/elunez/eladmin-mp) |

This Vue 2 edition is maintained for reference and essential security fixes only.

## Support the project

[Donate](https://eladmin.vip/pages/030101/) (Chinese page)

## Credits

- Front-end template · [PanJiaChen](https://github.com/PanJiaChen/vue-element-admin)
- Generic CRUD components · [Moxun](https://github.com/moxun1639)
- Anonymous endpoints and Redis rate limiting · [j.yao.SUSE](https://github.com/everhopingandwaiting)
- Annotation-based generic queries · [d15801543974](https://github.com/d15801543974)
