# ELADMIN 后台管理系统 · JPA 版

[English](README.en.md) | 简体中文 · [后端开发](eladmin/README.md) · [前端开发](eladmin-web/README.md)

[![Apache 2.0](https://img.shields.io/badge/license-Apache%20License%202.0-blue.svg)](https://github.com/elunez/eladmin/blob/master/LICENSE)
[![Gitee stars](https://gitee.com/elunez/eladmin/badge/star.svg?theme=white)](https://gitee.com/elunez/eladmin)
[![GitHub stars](https://img.shields.io/github/stars/elunez/eladmin.svg?style=social&label=Stars)](https://github.com/elunez/eladmin)
[![GitHub forks](https://img.shields.io/github/forks/elunez/eladmin.svg?style=social&label=Fork)](https://github.com/elunez/eladmin)

ELADMIN 是一套基于 Spring Boot、Spring Data JPA 和 Vue 3 的后台管理系统，提供用户与权限管理、系统监控、定时任务和前后端代码生成等功能。

[开发文档](https://eladmin.vip) · [桌面端演示（MyBatis-Plus 版）](https://eladmin.vip/demo/) · [移动端演示](https://eladmin.vip/app-demo)

演示账号为 `admin`，密码为 `123456`。

## 版本选择

下方快速开始适用于 `master`。使用 JDK 8 时，推荐选择 `jdk8-vue3`。旧版 `jdk8-vue2` 仅接收必要的安全修复。

| 分支 | JDK | Spring Boot | 前端 | ELADMIN MP | ELADMIN JPA | JPA 版源码 |
| --- | --- | --- | --- | --- | --- | --- |
| `master` | 17+ | 4.1.4 | Vue 3 | 3.0.0 | 4.0.0 | [GitHub](https://github.com/elunez/eladmin/tree/master) · [Gitee](https://gitee.com/elunez/eladmin/tree/master) |
| `jdk8-vue3` | 8 | 2.7.18 | Vue 3 | [2.2.2](https://github.com/elunez/eladmin-mp/releases/tag/v2.2.2) | [3.2.2](https://github.com/elunez/eladmin/releases/tag/v3.2.2) | [GitHub](https://github.com/elunez/eladmin/tree/jdk8-vue3) · [Gitee](https://gitee.com/elunez/eladmin/tree/jdk8-vue3) |
| `jdk8-vue2` | 8 | 2.7.18 | Vue 2 | 2.1.1 | 3.1.1 | [GitHub](https://github.com/elunez/eladmin/tree/jdk8-vue2) · [Gitee](https://gitee.com/elunez/eladmin/tree/jdk8-vue2) |

## 快速开始

准备 JDK 17+、Maven、MySQL 8.0+、Redis、Node.js 20+ 和 npm 10+。使用 MariaDB 10.6+ 时，请先[配置 Hibernate 方言](eladmin/README.md#数据库方言)。

### 1. 初始化数据库

新建并选中 MySQL 数据库 `eladmin`，导入 [eladmin.sql](sql/eladmin.sql)。如需启用 Quartz 集群，再导入 [quartz.sql](sql/quartz.sql)。

> **已有数据库请勿重跑初始化脚本。** 两个脚本都会删除并重建相关表。升级前请先备份，再按需执行[增量脚本](sql/upgrade/)。

### 2. 启动后端

在 IDE 中导入 [eladmin/pom.xml](eladmin/pom.xml)。默认使用 `dev` 环境，在 [application-dev.yml](eladmin/eladmin-server/src/main/resources/config/application-dev.yml) 中配置 MySQL，在 [application.yml](eladmin/eladmin-server/src/main/resources/config/application.yml) 中核对 Redis 连接（默认使用 `0` 号库）。

运行 [EladminApplication](eladmin/eladmin-server/src/main/java/vip/eladmin/EladminApplication.java)。后端默认监听 `8000` 端口，可通过 [Knife4j 5.0.0](http://localhost:8000/doc.html) 查看接口文档。

### 3. 启动前端

从仓库根目录执行以下命令。

```bash
cd eladmin-web
npm install
npm run dev
```

打开[管理后台](http://localhost:8013/)。接口地址和生产构建方式见[前端开发](eladmin-web/README.md)。

## 目录结构

| 目录 | 技术与用途 |
| --- | --- |
| [eladmin/](eladmin/README.md) | Spring Boot 4.1.4、Spring Data JPA、Spring Security、JWT 和 Redis |
| [eladmin-web/](eladmin-web/README.md) | Vue 3、Vite、Element Plus 和 Pinia |
| [sql/](sql/) | 业务表、Quartz 表的初始化脚本和版本升级脚本 |

## 主要功能

- **系统管理**支持用户、角色、部门、岗位、菜单和数据字典，可按角色分配菜单、接口权限和部门数据权限。
- **认证与监控**支持 JWT 会话、在线用户管理、单账号登录限制和接口限流，可查看操作日志、异常日志、SQL 和服务器运行情况。
- **开发与调度**提供前后端 CRUD 代码生成、通用表格和字典组件，支持 Quartz 定时任务与执行日志。
- **工具集成**包括本地存储、S3 兼容对象存储、邮件和支付宝支付。

## 移动端

配套的 [eladmin-app](https://github.com/elunez/eladmin-app) 基于 uni-app、Vue 3、TypeScript、Vite 和 Pinia，支持 H5、iOS、Android 和微信小程序。可在移动端管理用户和在线会话、查看服务与 Redis 监控、审计日志、控制定时任务并接收实时通知。

对接 JPA 版时，在移动端设置 `VITE_APP_BACKEND_MODE=jpa`，分页请求从 `page=0` 开始。 详见[移动端文档](https://eladmin.vip/pages/050101/)。

## 生产环境 JWT 密钥

启用 `prod` 前，请生成并妥善保存 `JWT_BASE64_SECRET`。以下命令生成一次密钥，并在当前终端中设置环境变量。

```bash
export JWT_BASE64_SECRET="$(openssl rand -base64 64 | tr -d '\n')"
```

密钥为空、Base64 格式无效或解码后不足 64 字节时，应用会拒绝启动。同一部署的所有实例和容器应使用相同的密钥，重启时也要复用。更换密钥后用户需重新登录。`dev` 的默认密钥仅供本地开发。

## 生产环境 Druid 监控台

生产环境默认关闭 Druid 监控台。如需开启，请设置 `DRUID_STAT_VIEW_ENABLED=true`，并配置 `DRUID_STAT_VIEW_USERNAME` 和 `DRUID_STAT_VIEW_PASSWORD`。启用后缺少任一凭据，应用会拒绝启动。

## 项目源码

| 版本 | 仓库 |
| --- | --- |
| JPA | [GitHub](https://github.com/elunez/eladmin) · [Gitee](https://gitee.com/elunez/eladmin) |
| MyBatis-Plus | [GitHub](https://github.com/elunez/eladmin-mp) · [Gitee](https://gitee.com/elunez/eladmin-mp) |
| 移动端 | [GitHub](https://github.com/elunez/eladmin-app) · [Gitee](https://gitee.com/elunez/eladmin-app) |

## 项目支持

<a href="https://bwh81.net/aff.php?aff=70876">
  <img src="https://eladmin.vip/images/banner/bwg.jpeg" width="435" alt="帮瓦工 VPS">
</a>

帮瓦工优惠码为 `BWHCGLUKKB`，折扣为 6.81%。[VPS 介绍](https://bwhstock.in/)

[项目捐赠](https://eladmin.vip/pages/030101/)

## 鸣谢

- 前端模板 [PanJiaChen](https://github.com/PanJiaChen/vue-element-admin)
- 通用 CRUD 组件 [Moxun](https://github.com/moxun1639)
- 匿名接口与 Redis 限流 [j.yao.SUSE](https://github.com/everhopingandwaiting)
- 基于注解的通用查询 [d15801543974](https://github.com/d15801543974)

QQ 交流群 `891137268`、`947578238`、`659622532`
