# ELADMIN JPA 后端

本目录是基于 Spring Boot 2.7.18 和 Spring Data JPA 的 Maven 多模块项目。项目概览和前端运行方式见[仓库 README](../README.md)与[前端 README](../eladmin-web/README.md)。

## 本地开发

1. 准备 JDK 8、Maven、MySQL 和 Redis，在 IDE 中打开本目录的 [pom.xml](pom.xml)。
2. 初始化 MySQL 数据库，使用 [eladmin.sql](../sql/eladmin.sql)。启用 Quartz 集群时，再导入 [quartz.sql](../sql/quartz.sql)。
3. 默认启用 `dev` 环境。按本地环境配置 MySQL 和 Redis，分别见 [application-dev.yml](eladmin-server/src/main/resources/config/application-dev.yml) 和 [application.yml](eladmin-server/src/main/resources/config/application.yml)。
4. 运行 `eladmin-server` 模块的 [EladminApplication](eladmin-server/src/main/java/vip/eladmin/EladminApplication.java)。

启用 `prod` 环境前，按[生产环境 JWT 密钥说明](../README.md#生产环境-jwt-密钥)设置 `JWT_BASE64_SECRET`。

## 代码生成目录

前端路径填写相对于 `eladmin-web/src/views` 的目录，例如 `system/report`。旧配置中的绝对路径只用于提取 `src/views` 下的相对目录。页面生成到该目录的 `index.vue`，API 文件生成到 `eladmin-web/src/api`。ZIP 下载沿用相同的前后端目录结构。

未配置的表可以直接预览和下载 ZIP。生成器默认使用表注释作为接口名称，注释为空时使用表名。后端模块为 `eladmin-system`，Java 包为 `vip.eladmin.generated`，前端视图目录为 `generated/<表名>`。作者默认为 `ELADMIN`，可通过 `generator.default-author` 配置。生成到项目目录前需先保存生成配置。

在表列表中勾选需要导出的表，点击「批量下载」，即可下载包含所有选中表前后端代码的 ZIP。支持跨页选择，每次最多下载 100 张表。遇到生成校验失败或输出路径冲突时，页面会提示原因，修正后可以重新下载。

在线生成默认使用当前工作目录附近的 `eladmin` 后端项目和同级的 `eladmin-web`。项目位于其他位置时，可在服务端配置 `generator.backend-root` 和 `generator.frontend-root`。

## 工具管理权限

代码生成、邮件工具和支付宝工具分别要求 `generator:manage`、`email:manage` 和 `alipay:manage`。初始 SQL 已把这些标识配置在对应菜单上。

升级已有实例时，如需保留非管理员角色的工具访问权限，请在菜单管理中为对应菜单填写权限标识，并保持该菜单对相关角色的授权。受影响的用户重新登录后即可获取权限。支付宝同步返回和异步通知继续使用回调验签。

数据库脚本执行要求 `database:execute`，初始 SQL 已在「数据库管理」下添加该按钮权限。升级已有实例时，可在该菜单下新增权限标识为 `database:execute` 的按钮，并单独授权给需要执行脚本的角色。通过页面执行脚本的角色还需要数据库列表权限 `database:list`，授权后重新登录生效。

## 定时任务注册

定时任务只执行显式注册的方法。内置的 `testTask.run`、`testTask.run1` 和 `testTask.run2` 已在 `QuartzTasksConfig` 注册，已有任务记录可继续使用。

自定义任务请在 Spring 配置中声明一个 `QuartzTaskRegistration` Bean，将原有的 Bean 名称、方法名称绑定到相应的 Spring Bean 方法。例如，可以在自定义配置类中注册一个无参任务。

```java
@Bean
public QuartzTaskRegistration reportTaskRun(ReportTask task) {
    return QuartzTaskRegistration.withoutArguments("reportTask", "run", task::run);
}
```

接收一个字符串参数的方法使用 `withStringArgument` 注册。参数留空时匹配无参任务，填写非空参数时匹配字符串任务。升级时请先注册确认仍需运行的自定义任务，保持原有名称和参数形式即可继续使用。应用启动时会跳过未注册或参数不匹配的任务。

## 在线会话升级

升级全部后端实例后，旧版 Redis 在线会话会失效，用户需要重新登录。旧会话键按原有效期过期，升级无需清空 Redis。在线用户接口仅返回会话标识和展示信息，强退接口接收列表中的会话标识。

## 登录密码升级

登录和改密按 UTF-8 字节计算密码长度，最多允许 72 字节。升级前，请确认至少一位拥有 `user:edit` 权限的管理员能用符合长度要求的密码登录。仍在使用超长密码的账号应在升级前改密。升级后可由该管理员在用户管理中重置密码。

## SMTP 凭据配置

启用邮件功能前，为所有后端实例设置相同的 `SMTP_CREDENTIAL_KEY`。使用 `openssl rand -base64 16` 生成密钥，再通过环境变量注入。公共的 `application.yml` 会将该变量绑定到 `smtp.credential-key`。密钥需要持续保存，应用重启时使用同一个值。未配置密钥时，保存 SMTP 凭据和发送邮件会报错。

升级后，请在「工具管理 → 邮件管理」重新填写并保存 SMTP 密码或授权码。旧 DES 凭据不会迁移。保存后，数据库使用新密钥加密凭据，查询配置时只返回非敏感字段。凭据保存成功后，修改其他配置时可以留空密码栏。更换密钥后需要再次填写并保存 SMTP 密码。

## 数据库运维连接目标

数据库运维只支持 MySQL 和 P6Spy 包装的 MySQL 地址，不支持 DNS SRV。新增、修改、测试连接和执行 SQL 脚本都需要目标命中允许列表。开发环境（`application-dev.yml`）默认仅允许本机 `127.0.0.1:3306` 和 `localhost:3306`；生产环境（`application-prod.yml`）默认留空禁用，升级前请通过环境变量 `JDBC_MAINTENANCE_ALLOWED_TARGETS`（对应 `maintenance.jdbc.allowed-targets`）设置允许列表，多个规则用逗号分隔。系统自身的数据源仍使用原配置。

- IP 或网段加端口，例如 `192.168.10.20:3306`、`192.168.10.0/24:3306`；IPv6 地址使用方括号，例如 `[fd00::20]:3306`、`[fd00::]/64:3306`。
- 域名加端口，例如 `db.internal:3306`、`rm-xxx.mysql.rds.aliyuncs.com:3306`。负载均衡、容灾和主从连接使用到的每个主机和端口都需要配置。
- 建立 TCP 连接前会自动校验实际解析出的 IP，拒绝未指定地址、链路本地地址（含云元数据地址）、组播地址，以及非 `localhost` 域名解析到的回环地址。

已保存的 JDBC 地址可继续使用，连接前会按当前配置重新校验。使用回环地址访问本机数据库时，单独登记对应地址和端口即可。

## 模块

| 模块 | 用途 |
| --- | --- |
| `eladmin-server` | 应用启动与装配入口（`EladminApplication`、`AuthController`、`MonitorController`） |
| `eladmin-common` | 公共底座（通用注解含 `@Log`、SPI 接口、切面、基础类型、全局异常、配置与工具类） |
| `eladmin-system` | 系统核心（认证、用户、角色、菜单、部门、岗位、字典与操作日志） |
| `eladmin-modules/eladmin-gen` | 前后端 CRUD 代码生成 |
| `eladmin-modules/eladmin-quartz` | 定时任务调度与执行日志 |
| `eladmin-modules/eladmin-maint` | 应用与服务器运维部署 |
| `eladmin-modules/eladmin-tools` | 邮件、本地/S3 存储和支付宝 |
