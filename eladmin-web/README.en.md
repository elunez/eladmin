# ELADMIN JPA Frontend

English | [简体中文](README.md) · [Project overview](../README.en.md) · [Backend guide](../eladmin/README.en.md)

The JPA admin console uses Vue 3, Vite, Element Plus, and Pinia. It calls the backend over HTTP and receives live notifications over WebSocket.

[Documentation](https://eladmin.vip/en/) · [Online demo (MyBatis-Plus)](https://eladmin.vip/demo/) · [Source code](https://github.com/elunez/eladmin)

## Local development

1. Follow the [backend guide](../eladmin/README.en.md#local-development) to start the server. If you already have a backend running, configure its URL.
2. Use Node.js 20+ and npm 10+. The [.nvmrc](.nvmrc) file selects Node.js 22. If you use nvm, run `nvm use` in `eladmin-web/`.
3. Run these commands from the repository root.

```bash
cd eladmin-web
npm install
npm run dev
```

Open [http://localhost:8013](http://localhost:8013/). The default backend URL is `http://localhost:8000`.

## API and proxy settings

During development, [Vite](vite.config.js) proxies `/auth`, `/api`, `/avatar`, `/file`, and `/webSocket`. Sign-in uses `/auth/login` while business endpoints use `/api/`, so set the backend URL to the server root.

| Setting | Purpose |
| --- | --- |
| `VUE_APP_BASE_API` | The local backend URL in [development](.env.development). The [production](.env.production) default is `/`. If the backend uses a separate domain, set a URL the browser can reach. |
| `VUE_APP_WS_API` | The console derives `ws://` or `wss://` from the API URL. To use a separate WebSocket service, set its base URL including the scheme. |

Use `.env.development.local` for local overrides and restart Vite after editing it. If you change `RSA_PRIVATE_KEY` on the server, update `publicKey` in [rsaEncrypt.js](src/utils/rsaEncrypt.js) and rebuild the frontend. Keep the private key on the server.

## Pages and pagination

For example, [User Management](src/views/system/user/index.vue) requests the first page with `GET /api/users?page=0&size=10`. When the UI displays page `1`, [crud.js](src/components/Crud/crud.js) subtracts one before sending the request. [mixins/crud.js](src/mixins/crud.js) already stores a zero-based page number starting at `0`. Use it directly when calling the API.

- [src/views/](src/views/) contains pages and [src/components/](src/components/) contains shared components.
- [src/api/](src/api/) groups API calls by module. [request.js](src/utils/request.js) handles requests and responses.
- [src/router/](src/router/) defines routes and [src/store/](src/store/) contains the Pinia stores.

## Build and deployment

Run these commands in `eladmin-web/`. See [package.json](package.json) for the full script list.

| Command | Purpose |
| --- | --- |
| `npm run lint` | Run ESLint on `src/` |
| `npm run build:prod` | Write the production build to `dist/` |
| `npm run preview` | Preview the build locally |

For same-origin deployments, serve the contents of `dist/` from the site root and proxy the backend paths listed above. Forward upgrade headers for `/webSocket` and fall back to `index.html` for client-side routes. Rebuild after changing production environment variables.

## Credits and community

- [JetBrains](https://www.jetbrains.com/) for non-commercial open source development licenses
- [PanJiaChen](https://github.com/PanJiaChen/vue-element-admin) for the frontend template and [template guide in Chinese](https://panjiachen.github.io/vue-element-admin-site/zh/guide/)
- [Moxun](https://github.com/moxun1639) for the reusable CRUD components
- [j.yao.SUSE](https://github.com/everhopingandwaiting) for anonymous endpoints and Redis rate limiting
- [d15801543974](https://github.com/d15801543974) for annotation-based queries

QQ groups `891137268`, `947578238`, `659622532`
