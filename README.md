# ELADMIN 后台管理系统 · JPA 版

[English](README.en.md) | 简体中文

[![Apache 2.0](https://img.shields.io/badge/license-Apache%20License%202.0-blue.svg)](https://github.com/elunez/eladmin/blob/master/LICENSE)
[![Gitee stars](https://gitee.com/elunez/eladmin/badge/star.svg?theme=white)](https://gitee.com/elunez/eladmin)
[![GitHub stars](https://img.shields.io/github/stars/elunez/eladmin.svg?style=social&label=Stars)](https://github.com/elunez/eladmin)
[![GitHub forks](https://img.shields.io/github/forks/elunez/eladmin.svg?style=social&label=Fork)](https://github.com/elunez/eladmin)

ELADMIN 是一个前后端分离的后台管理系统，使用 Spring Boot 4.1.4、Spring Data JPA、Spring Security、JWT、Redis 和 Vue 3（Vite + Element Plus + Pinia）。前后端源码和数据库初始化脚本位于同一仓库。

- 本版源码 [GitHub](https://github.com/elunez/eladmin) · [Gitee](https://gitee.com/elunez/eladmin)
- MyBatis-Plus 版源码 [GitHub](https://github.com/elunez/eladmin-mp) · [Gitee](https://gitee.com/elunez/eladmin-mp)
- 移动端源码 [GitHub](https://github.com/elunez/eladmin-app) · [Gitee](https://gitee.com/elunez/eladmin-app)
- [开发文档](https://eladmin.vip) · [桌面端演示](https://eladmin.vip/demo/) · [移动端演示](https://eladmin.vip/app-demo)

在线演示账号为 `admin`，密码为 `123456`。

> **分支说明**：默认分支 `master` 为 **JDK 8 + Vue 3（Vite + Element Plus + Pinia）**；旧版 **JDK 8 + Vue 2** 代码已冻结归档至 [`jdk8-vue2` 分支](https://github.com/elunez/eladmin/tree/jdk8-vue2)（停止新功能迭代，仅保留历史查阅与必要安全修复）。

## 快速开始

1. 准备 JDK 17+（推荐 JDK 17 / 21 LTS）、Maven、MySQL 和 Redis。导入 [eladmin.sql](sql/eladmin.sql) 初始化数据库，启用 Quartz 集群时再导入 [quartz.sql](sql/quartz.sql)。
2. 在 IDE 中打开 [eladmin/pom.xml](eladmin/pom.xml)。默认启用 `dev` 环境，在 [application-dev.yml](eladmin/eladmin-server/src/main/resources/config/application-dev.yml) 和 [application.yml](eladmin/eladmin-server/src/main/resources/config/application.yml) 中配置 MySQL 和 Redis，再运行 `eladmin-server` 的 [EladminApplication](eladmin/eladmin-server/src/main/java/vip/eladmin/EladminApplication.java)。后端默认端口为 `8000`。
3. 从仓库根目录进入 `eladmin-web`，安装依赖并启动前端。默认访问 `http://localhost:8013`。Node.js 版本和生产构建命令见[前端说明](eladmin-web/README.md)。

   ```bash
   cd eladmin-web
   npm install
   npm run dev
   ```

## 目录结构

| 路径 | 用途 |
| --- | --- |
| [eladmin/](eladmin/README.md) | Maven 后端项目，包含公共、系统、代码生成、定时任务、工具与启动装配模块 |
| [eladmin-web/](eladmin-web/README.md) | Vue 3 前端（Vite + Element Plus + Pinia） |
| [sql/](sql/) | MySQL 初始化和 Quartz 集群脚本 |

## 主要功能

- **系统管理**涵盖用户、角色、部门、岗位、菜单和数据字典。后端按角色生成菜单，支持接口权限和部门数据权限。
- **认证与监控**支持 JWT 会话、在线用户管理、单账号登录限制和接口限流，并提供操作日志、异常日志、Druid SQL 监控和服务器监控。
- **开发与任务调度**提供前后端 CRUD 代码生成、通用表格和字典组件、Quartz 定时任务。
- **工具**包括本地存储、S3 兼容对象存储、邮件和支付宝支付。

## 移动端

配套移动端控制台 [eladmin-app](https://github.com/elunez/eladmin-app) 维护在独立仓库，基于 **uni-app（Vue 3 + TypeScript + Vite + Pinia）** 构建，一套代码覆盖 **H5、iOS & Android App 与微信小程序**。内置工作台与自定义应用中心、服务与 Redis 监控、在线用户强退、日志审计、定时任务管控、用户管理及 WebSocket 实时消息推送；在环境变量中设置 `VITE_APP_BACKEND_MODE=jpa` 即可自动适配本版后端（0-based 分页）。

- [GitHub](https://github.com/elunez/eladmin-app) · [Gitee](https://gitee.com/elunez/eladmin-app) · [移动端文档](https://eladmin.vip/pages/050101/) · [移动端演示](https://eladmin.vip/app-demo)

## 生产环境 JWT 密钥

启用 `prod` 前，设置环境变量 `JWT_BASE64_SECRET`。密钥使用 Base64 编码，解码后至少 64 字节。

```bash
export JWT_BASE64_SECRET="$(openssl rand -base64 64 | tr -d '\n')"
```

密钥缺失、仅含空白、Base64 格式不合法或解码后不足 64 字节时，应用会拒绝启动。请安全保存密钥，在重启、容器和同一部署的多实例间复用。更换密钥后，用户需重新登录。`dev` 环境的默认密钥仅供本地开发。

## 生产环境 Druid 监控台

生产环境默认关闭 Druid 监控台。如需开启，设置 `DRUID_STAT_VIEW_ENABLED=true`，同时通过 `DRUID_STAT_VIEW_USERNAME` 和 `DRUID_STAT_VIEW_PASSWORD` 配置登录凭据。启用时缺少任一凭据，应用会拒绝启动。

## 项目支持

<a href="https://bwh81.net/aff.php?aff=70876">
  <img src="https://eladmin.vip/images/banner/bwg.jpeg" width="435" alt="帮瓦工 VPS">
</a>

帮瓦工优惠码为 `BWHCGLUKKB`，折扣为 6.81%。 [VPS 介绍](https://bwhstock.in/)

[项目捐赠](https://eladmin.vip/pages/030101/)

## 鸣谢

- 前端模板 [PanJiaChen](https://github.com/PanJiaChen/vue-element-admin)
- 通用 CRUD 组件 [Moxun](https://github.com/moxun1639)
- 匿名接口与 Redis 限流 [j.yao.SUSE](https://github.com/everhopingandwaiting)
- 基于注解的通用查询 [d15801543974](https://github.com/d15801543974)

QQ 交流群 `891137268`、`947578238`、`659622532`
