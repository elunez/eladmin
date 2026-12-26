# ELADMIN JPA 前端

[English](README.en.md) | 简体中文 · [项目首页](../README.md) · [后端开发](../eladmin/README.md)

JPA 版管理后台使用 Vue 2.7、Vue CLI、Element UI 和 Vuex。页面通过 HTTP 接口读写数据，通过 WebSocket 接收实时通知。

[开发文档](https://eladmin.vip) · [在线演示（MyBatis-Plus 版）](https://eladmin.vip/demo/) · [项目源码](https://github.com/elunez/eladmin)

## 本地开发

1. 按[后端开发说明](../eladmin/README.md#本地开发)启动服务。已有可用的后端时，直接配置接口地址即可。
2. 准备 Node.js 22+ 和 npm 10+。[.nvmrc](.nvmrc) 指定 Node.js 22，使用 nvm 时可在 `eladmin-web/` 下运行 `nvm use`。
3. 从仓库根目录执行以下命令。

```bash
cd eladmin-web
npm install
npm run dev
```

打开 [http://localhost:8013](http://localhost:8013/)。默认后端地址为 `http://localhost:8000`。

## 接口与代理

[Vue CLI](vue.config.js) 在开发环境下代理 `/auth` 和 `/api`。登录接口为 `/auth/login`，后端地址请填写服务根地址。[通知组件](src/components/NoticeBell/index.vue) 根据 WebSocket 或后端地址直接连接 `/webSocket/notice`。

| 配置 | 用途 |
| --- | --- |
| `VUE_APP_BASE_API` | [开发环境](.env.development)使用本地后端地址。[生产环境](.env.production)默认为 `/`，前后端使用不同域名时填写浏览器可访问的后端地址。 |
| `VUE_APP_WS_API` | 默认根据接口地址选择 `ws://` 或 `wss://`。使用独立的 WebSocket 服务时，填写带协议的基础地址。 |

开发时可将本机配置写入 `.env.development.local`，修改后重启开发服务器。更换后端 `RSA_PRIVATE_KEY` 时，同步更新 [rsaEncrypt.js](src/utils/rsaEncrypt.js) 中的 `publicKey` 并重新构建。私钥仅保存在服务端。

## 页面与分页

以[用户管理](src/views/system/user/index.vue)为例，第一页请求为 `GET /api/users?page=0&size=10`。分页组件显示第 `1` 页时，[crud.js](src/components/Crud/crud.js) 会在发送请求前将页码减一。[mixins/crud.js](src/mixins/crud.js) 已将页码转换为从 `0` 开始，调用接口时无须再次减一。

- [src/views/](src/views/) 存放业务页面，[src/components/](src/components/) 存放公共组件。
- [src/api/](src/api/) 按模块组织接口，[request.js](src/utils/request.js) 统一处理请求和响应。
- [src/router/](src/router/) 管理路由，[src/store/](src/store/) 管理 Vuex 状态。

## 构建与部署

以下命令均在 `eladmin-web/` 目录下执行。完整脚本见 [package.json](package.json)。

| 命令 | 用途 |
| --- | --- |
| `npm run lint` | 使用 ESLint 检查 `src/` |
| `npm run build:prod` | 将生产构建结果输出到 `dist/` |
| `npm run build:stage` | 使用 `staging` 模式构建 |

同域部署时，将 `dist/` 的内容放到站点根目录，把 `/auth`、`/api`、`/avatar`、`/file` 和 `/webSocket` 转发到后端。为 WebSocket 保留协议升级请求头，前端路由回退到 `index.html`。生产环境变量变更后，请重新构建。

## 项目支持

<a href="https://bwh81.net/aff.php?aff=70876" target="_blank">
<img src="https://eladmin.vip/images/banner/bwg.jpeg" width="435" alt="帮瓦工 VPS">
</a>

帮瓦工优惠码为 `BWHCGLUKKB`，折扣为 6.81%。[VPS 介绍](https://bwhstock.in/)

## 致谢与交流

- [JetBrains](https://www.jetbrains.com/) 提供非商业开源开发授权
- [PanJiaChen](https://github.com/PanJiaChen/vue-element-admin) 提供前端模板及[模板文档](https://panjiachen.github.io/vue-element-admin-site/zh/guide/)
- [Moxun](https://github.com/moxun1639) 提供通用 CRUD 组件
- [j.yao.SUSE](https://github.com/everhopingandwaiting) 贡献匿名接口与 Redis 限流功能
- [d15801543974](https://github.com/d15801543974) 提供基于注解的通用查询

QQ 交流群 `891137268`、`947578238`、`659622532`
