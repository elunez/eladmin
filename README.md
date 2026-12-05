# ELADMIN 后台管理系统 · JPA 版

[![Apache 2.0](https://img.shields.io/badge/license-Apache%20License%202.0-blue.svg)](https://github.com/elunez/eladmin/blob/master/LICENSE)
[![Gitee stars](https://gitee.com/elunez/eladmin/badge/star.svg?theme=white)](https://gitee.com/elunez/eladmin)
[![GitHub stars](https://img.shields.io/github/stars/elunez/eladmin.svg?style=social&label=Stars)](https://github.com/elunez/eladmin)
[![GitHub forks](https://img.shields.io/github/forks/elunez/eladmin.svg?style=social&label=Fork)](https://github.com/elunez/eladmin)

ELADMIN 是一个前后端分离的后台管理系统，使用 Spring Boot 2.7.18、Spring Data JPA、Spring Security、JWT、Redis 和 Vue 2。前后端源码和数据库初始化脚本位于同一仓库。

- 本版源码 [GitHub](https://github.com/elunez/eladmin) · [Gitee](https://gitee.com/elunez/eladmin)
- MyBatis-Plus 版源码 [GitHub](https://github.com/elunez/eladmin-mp) · [Gitee](https://gitee.com/elunez/eladmin-mp)
- [开发文档](https://eladmin.vip) · [在线演示（MyBatis-Plus 版）](https://eladmin.vip/demo/)

在线演示账号为 `admin`，密码为 `123456`。

## 快速开始

1. 准备 JDK 8、Maven、MySQL 和 Redis。导入 [eladmin.sql](sql/eladmin.sql) 初始化数据库，启用 Quartz 集群时再导入 [quartz.sql](sql/quartz.sql)。
2. 在 IDE 中打开 [eladmin/pom.xml](eladmin/pom.xml)。默认启用 `dev` 环境，在 [application-dev.yml](eladmin/eladmin-system/src/main/resources/config/application-dev.yml) 和 [application.yml](eladmin/eladmin-system/src/main/resources/config/application.yml) 中配置 MySQL 和 Redis，再运行 `eladmin-system` 的 [AppRun](eladmin/eladmin-system/src/main/java/me/zhengjie/AppRun.java)。后端默认端口为 `8000`。
3. 从仓库根目录进入 `eladmin-web`，安装依赖并启动前端。默认访问 `http://localhost:8013`。Node.js 版本和生产构建命令见[前端说明](eladmin-web/README.md)。

   ```bash
   cd eladmin-web
   npm install
   npm run dev
   ```

## 目录结构

| 路径 | 用途 |
| --- | --- |
| [eladmin/](eladmin/README.md) | Maven 后端项目，包含系统、公共、日志、工具和代码生成模块 |
| [eladmin-web/](eladmin-web/README.md) | Vue 前端 |
| [sql/](sql/) | MySQL 初始化和 Quartz 集群脚本 |

## 主要功能

- **系统管理**涵盖用户、角色、部门、岗位、菜单和数据字典。后端按角色生成菜单，支持接口权限和部门数据权限。
- **认证与监控**支持 JWT 会话、在线用户管理、单账号登录限制和接口限流，并提供操作日志、异常日志、Druid SQL 监控和服务器监控。
- **开发与运维**提供前后端 CRUD 代码生成、通用表格和字典组件、Quartz 定时任务、远程应用部署。
- **工具**包括本地存储、S3 兼容对象存储、邮件和支付宝支付。

## 生产环境 JWT 密钥

启用 `prod` 前，设置环境变量 `JWT_BASE64_SECRET`。密钥使用 Base64 编码，解码后至少 64 字节。

```bash
export JWT_BASE64_SECRET="$(openssl rand -base64 64 | tr -d '\n')"
```

密钥缺失、仅含空白、Base64 格式不合法或解码后不足 64 字节时，应用会拒绝启动。请安全保存密钥，在重启、容器和同一部署的多实例间复用。更换密钥后，用户需重新登录。`dev` 环境的默认密钥仅供本地开发。

## 生产环境 Druid 监控台

生产环境默认关闭 Druid 监控台。如需开启，设置 `DRUID_STAT_VIEW_ENABLED=true`，同时通过 `DRUID_STAT_VIEW_USERNAME` 和 `DRUID_STAT_VIEW_PASSWORD` 配置登录凭据。启用时缺少任一凭据，应用会拒绝启动。

## 生产环境数据库运维连接目标

生产环境默认禁用「运维管理 → 数据库管理」的连接能力，不影响系统自身数据源。如需启用，请设置环境变量 `JDBC_MAINTENANCE_ALLOWED_TARGETS`（对应 `application-prod.yml` 中的 `maintenance.jdbc.allowed-targets`），多个规则用逗号分隔，支持 `IP:端口`、`CIDR:端口`、`[IPv6]:端口` 和 `域名:端口`（例如 `192.168.10.0/24:3306,db.internal:3306`）。`dev` 环境默认仅放行本机 `127.0.0.1:3306` 和 `localhost:3306`。详细说明见[后端说明](eladmin/README.md#数据库运维连接目标)。

## 项目支持

<a href="https://bwh81.net/aff.php?aff=70876">
  <img src="https://eladmin.vip/images/banner/bwg.jpeg" width="435" alt="帮瓦工 VPS">
</a>

帮瓦工优惠码为 `BWHCGLUKKB`，折扣为 6.81%。 [VPS 介绍](https://bwhstock.in/)

[项目捐赠](https://eladmin.vip/pages/030101/)

## 鸣谢

- 前端模板 [PanJiaChen](https://github.com/PanJiaChen/vue-element-admin)
- 通用 CRUD 组件 [Moxun](https://github.com/moxun1639)
- 后端运维功能 [zhy6599](https://gitee.com/zhy6599)
- 匿名接口与 Redis 限流 [j.yao.SUSE](https://github.com/everhopingandwaiting)
- 基于注解的通用查询 [d15801543974](https://github.com/d15801543974)

QQ 交流群 `891137268`、`947578238`、`659622532`
