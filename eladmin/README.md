# ELADMIN JPA 后端

[English](README.en.md) | 简体中文 · [项目首页](../README.md) · [前端开发](../eladmin-web/README.md)

后端采用 Spring Boot 4.1.4 和 Spring Data JPA，按业务拆分为多个 Maven 模块，由 `eladmin-server` 统一启动和部署。

## 本地开发

1. 准备 JDK 17+ 和 Maven，按[快速开始](../README.md#快速开始)配置 MySQL 和 Redis。首次安装时选中新建的 `eladmin` 库，导入 [eladmin.sql](../sql/eladmin.sql)。已有数据库请先备份，再按需执行[增量脚本](../sql/upgrade/)。
2. 在 IDE 中打开 [pom.xml](pom.xml)。默认使用 `dev` 环境，在 [application-dev.yml](eladmin-server/src/main/resources/config/application-dev.yml) 中配置 MySQL，在 [application.yml](eladmin-server/src/main/resources/config/application.yml) 中核对 `spring.data.redis` 下的连接配置，默认使用 `0` 号库。
3. 运行 [EladminApplication](eladmin-server/src/main/java/vip/eladmin/EladminApplication.java)，默认端口为 `8000`。启动后可查看[接口文档](http://localhost:8000/doc.html)，或按[前端说明](../eladmin-web/README.md)启动管理后台。

生产部署前，请检查 [application-prod.yml](eladmin-server/src/main/resources/config/application-prod.yml)，配置 [JWT 密钥](../README.md#生产环境-jwt-密钥) 并核对 [Druid 监控台](../README.md#生产环境-druid-监控台) 设置。生产环境默认连接 `eladmin` 库，使用其他库时通过 `DB_NAME` 指定。

## 数据库方言

默认使用 MySQL 8.0+ 的 `MySQLDialect`。项目关闭了 Hibernate 启动时的数据库元数据探测。使用 MariaDB 10.6+ 时，请核对 JDBC 连接配置，并在启动前设置环境变量 `SPRING_JPA_DATABASE_PLATFORM=org.hibernate.dialect.MariaDBDialect`。

## 模块

| 模块 | 用途 |
| --- | --- |
| [eladmin-server](eladmin-server/) | 应用启动和模块装配，包含 `EladminApplication`、`AuthController` 和 `MonitorController` |
| [eladmin-common](eladmin-common/) | 通用注解、[跨模块接口](eladmin-common/src/main/java/vip/eladmin/common/api/)、日志与限流切面、异常处理、公共配置和工具类 |
| [eladmin-system](eladmin-system/) | 认证鉴权、用户、角色、菜单、部门、岗位、字典和操作日志 |
| [eladmin-gen](eladmin-modules/eladmin-gen/) | 前后端 CRUD 代码生成、预览与 ZIP 下载 |
| [eladmin-quartz](eladmin-modules/eladmin-quartz/) | 定时任务注册、调度与执行日志 |
| [eladmin-tools](eladmin-modules/eladmin-tools/) | 邮件、本地存储、S3 兼容对象存储和支付宝 |

## 分页与数据访问

用户列表第一页的请求为 `GET /api/users?page=0&size=10`。[PageResult](eladmin-common/src/main/java/vip/eladmin/common/model/PageResult.java) 中的 `content` 为当前页数据，`totalElements` 为符合条件的记录总数。

[UserController](eladmin-system/src/main/java/vip/eladmin/system/controller/UserController.java) 接收 `Pageable`。[UserServiceImpl](eladmin-system/src/main/java/vip/eladmin/system/service/impl/UserServiceImpl.java) 使用 [QueryHelp](eladmin-common/src/main/java/vip/eladmin/common/utils/QueryHelp.java) 构造查询条件，再调用 [UserRepository](eladmin-system/src/main/java/vip/eladmin/system/repository/UserRepository.java) 执行分页查询。

## 代码生成目录

未保存配置的表也可以预览代码或下载 ZIP。生成器优先使用表注释作为接口名称，注释为空时使用表名。直接生成到项目目录前，请先保存配置。

| 配置项 | 默认值 |
| --- | --- |
| 后端模块 | `eladmin-system` |
| Java 包名 | `vip.eladmin.generated` |
| 前端视图目录 | `generated/<table_name>` |
| 作者 | `ELADMIN`，可通过 `generator.default-author` 修改 |

- 前端路径相对于 `eladmin-web/src/views`。例如，填写 `system/report` 会生成 `system/report/index.vue`，接口文件写入 `eladmin-web/src/api`。旧配置中的绝对路径仅保留 `src/views` 后的部分。
- 生成器默认在工作目录附近查找 `eladmin` 和同级的 `eladmin-web`。项目位于其他位置时，可设置 `generator.backend-root` 和 `generator.frontend-root`。
- 表列表支持跨页勾选，点击「批量下载」一次最多可导出 100 张表。ZIP 保留前后端项目目录结构。如遇校验失败或输出路径冲突，请按页面提示修正后重试。

## 工具管理权限

| 操作 | 所需权限 |
| --- | --- |
| 代码生成 | `generator:manage` |
| 邮件管理 | `email:manage` |
| 支付宝管理 | `alipay:manage` |
| 执行数据库脚本 | `database:execute`，通过页面执行还需要 `database:list` |

初始化脚本已配置上述权限。升级时，请在菜单管理中核对权限标识和角色授权。如缺少 `database:execute`，在「数据库管理」下添加该按钮权限，仅授予需要执行脚本的角色。用户重新登录后获取新权限。支付宝同步返回和异步通知均会校验回调签名。

## 定时任务注册

调度器只执行已注册的方法。[QuartzTasksConfig](eladmin-modules/eladmin-quartz/src/main/java/vip/eladmin/quartz/config/QuartzTasksConfig.java) 已注册 `testTask.run`、`testTask.run1` 和 `testTask.run2`。自定义无参任务可在 Spring 配置类中声明 [QuartzTaskRegistration](eladmin-modules/eladmin-quartz/src/main/java/vip/eladmin/quartz/task/QuartzTaskRegistration.java) Bean。

```java
@Bean
public QuartzTaskRegistration reportTaskRun(ReportTask task) {
    return QuartzTaskRegistration.withoutArguments("reportTask", "run", task::run);
}
```

接收一个字符串参数的方法使用 `withStringArgument` 注册。参数留空时匹配无参方法，非空时匹配字符串方法。升级前请按原 Bean 名称、方法名称和参数类型注册已有任务。应用启动时会跳过未注册或参数不匹配的任务。

启用集群调度时，新库先导入 [quartz.sql](../sql/quartz.sql)，再核对 [application-quartz.yml](eladmin-server/src/main/resources/config/application-quartz.yml)。本地环境启用 `dev,quartz`，生产环境启用 `prod,quartz`。

## 在线会话升级

从 JDK 8 版升级时，请统一切换所有实例，避免新旧版本同时读写同一 Redis 库。升级后用户需要重新登录。旧会话按原有效期过期，无须清空 Redis。

会话键由 `online_session:`、`jwt.online-key` 和会话标识组成，默认格式为 `online_session:online_token:{sessionId}`。在线用户列表仅返回会话标识和展示信息，强退时使用列表中的会话标识。

## 登录密码升级

登录和改密时，密码最长为 72 个 UTF-8 字节。升级前，请确保至少一名具有 `user:edit` 权限的管理员能使用符合长度要求的密码登录。密码超长的用户应提前改密，升级后也可由该管理员在用户管理中重置密码。

## SMTP 凭据配置

首次启用邮件功能时，用 `openssl rand -base64 16` 生成密钥。所有实例都要使用相同的 `SMTP_CREDENTIAL_KEY`，重启时继续复用。`application.yml` 将其绑定到 `smtp.credential-key`。未配置时，保存 SMTP 凭据和发送邮件都会失败。

旧版 DES 凭据不会自动迁移。从旧版升级或更换密钥后，请在「工具管理 → 邮件管理」重新填写并保存 SMTP 密码或授权码。服务端加密保存凭据，查询时仅返回非敏感字段。之后修改其他配置时，密码栏可留空。
