# ELADMIN Admin System · JPA Edition

English | [简体中文](README.md) · [Backend guide](eladmin/README.en.md) · [Frontend guide](eladmin-web/README.en.md)

[![Apache 2.0](https://img.shields.io/badge/license-Apache%20License%202.0-blue.svg)](https://github.com/elunez/eladmin/blob/master/LICENSE)
[![Gitee stars](https://gitee.com/elunez/eladmin/badge/star.svg?theme=white)](https://gitee.com/elunez/eladmin)
[![GitHub stars](https://img.shields.io/github/stars/elunez/eladmin.svg?style=social&label=Stars)](https://github.com/elunez/eladmin)
[![GitHub forks](https://img.shields.io/github/forks/elunez/eladmin.svg?style=social&label=Fork)](https://github.com/elunez/eladmin)

ELADMIN is an admin system built with Spring Boot and Vue 3. This edition uses Spring Data JPA for data access and includes user and permission management, monitoring, scheduled jobs, and code generation for both the backend and frontend.

[Documentation](https://eladmin.vip/en/) · [Desktop demo (MyBatis-Plus)](https://eladmin.vip/demo/) · [Mobile demo](https://eladmin.vip/app-demo)

Sign in to the demo as `admin` with the password `123456`. The user interface, seed data, and source comments are in Chinese.

## Choose a version

The quick start below covers `master`. For JDK 8, use `jdk8-vue3`. The legacy `jdk8-vue2` branch receives essential security fixes only.

| Branch | JDK | Spring Boot | Frontend | ELADMIN MP | ELADMIN JPA | JPA source |
| --- | --- | --- | --- | --- | --- | --- |
| `master` | 17+ | 4.1.4 | Vue 3 | 3.0.0 | 4.0.0 | [GitHub](https://github.com/elunez/eladmin/tree/master) · [Gitee](https://gitee.com/elunez/eladmin/tree/master) |
| `jdk8-vue3` | 8 | 2.7.18 | Vue 3 | [2.2.2](https://github.com/elunez/eladmin-mp/releases/tag/v2.2.2) | [3.2.2](https://github.com/elunez/eladmin/releases/tag/v3.2.2) | [GitHub](https://github.com/elunez/eladmin/tree/jdk8-vue3) · [Gitee](https://gitee.com/elunez/eladmin/tree/jdk8-vue3) |
| `jdk8-vue2` | 8 | 2.7.18 | Vue 2 | 2.1.1 | 3.1.1 | [GitHub](https://github.com/elunez/eladmin/tree/jdk8-vue2) · [Gitee](https://gitee.com/elunez/eladmin/tree/jdk8-vue2) |

## Quick start

You need JDK 17+, Maven, MySQL 8.0+, Redis, Node.js 20+, and npm 10+. For MariaDB 10.6+, [configure the Hibernate dialect](eladmin/README.en.md#database-dialect) before starting the backend.

### 1. Initialize the database

Create and select a new MySQL database named `eladmin`, then import [eladmin.sql](sql/eladmin.sql). For Quartz clustering, also import [quartz.sql](sql/quartz.sql).

> **Do not rerun the initialization scripts on an existing database.** Both scripts drop and recreate tables. Before upgrading, back up your data and apply the relevant [upgrade scripts](sql/upgrade/).

### 2. Start the backend

Import [eladmin/pom.xml](eladmin/pom.xml) into your IDE. The default profile is `dev`. Configure MySQL in [application-dev.yml](eladmin/eladmin-server/src/main/resources/config/application-dev.yml) and check the Redis connection in [application.yml](eladmin/eladmin-server/src/main/resources/config/application.yml). Redis defaults to database `0`.

Run [EladminApplication](eladmin/eladmin-server/src/main/java/vip/eladmin/EladminApplication.java). The backend listens on port `8000` by default. Open [Knife4j 5.0.0](http://localhost:8000/doc.html) to browse the API.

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
| [eladmin/](eladmin/README.en.md) | Spring Boot 4.1.4, Spring Data JPA, Spring Security, JWT, and Redis |
| [eladmin-web/](eladmin-web/README.en.md) | Vue 3, Vite, Element Plus, and Pinia |
| [sql/](sql/) | Initialization scripts for application and Quartz tables, plus database upgrades |

## Features

- **Administration** covers users, roles, departments, positions, menus, and dictionaries. Assign menus, API permissions, and department-level data access by role.
- **Authentication and monitoring** include JWT sessions, online user management, single-session limits, API rate limiting, operation and exception logs, SQL monitoring, and server metrics.
- **Development and scheduling** include CRUD code generation for both the backend and frontend, reusable table and dictionary components, Quartz jobs, and execution logs.
- **Integrations** include local storage, S3-compatible object storage, email, and Alipay.

## Mobile console

The companion [eladmin-app](https://github.com/elunez/eladmin-app) uses uni-app, Vue 3, TypeScript, Vite, and Pinia. It runs on the web, iOS, Android, and WeChat Mini Programs. Use it to manage users and sessions, monitor servers and Redis, review logs, control scheduled jobs, and receive live notifications.

For this edition, set `VITE_APP_BACKEND_MODE=jpa` in the mobile app. The first page uses `page=0`. See the [mobile guide](https://eladmin.vip/en/pages/050101/).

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
| Mobile console | [GitHub](https://github.com/elunez/eladmin-app) · [Gitee](https://gitee.com/elunez/eladmin-app) |

## Support the project

[Donate](https://eladmin.vip/pages/030101/) (Chinese page)

## Credits

- Front-end template · [PanJiaChen](https://github.com/PanJiaChen/vue-element-admin)
- Generic CRUD components · [Moxun](https://github.com/moxun1639)
- Anonymous endpoints and Redis rate limiting · [j.yao.SUSE](https://github.com/everhopingandwaiting)
- Annotation-based generic queries · [d15801543974](https://github.com/d15801543974)
