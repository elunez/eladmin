# ELADMIN-WEB

English | [简体中文](README.md)

This is the **Vue 3 + Vite + Element Plus + Pinia** front end for the [JPA edition](../README.en.md) of ELADMIN. The legacy JDK 8 + Vue 2 version is frozen on the `jdk8-vue2` branch.

The front end lives in `eladmin-web/`. See the [back-end README](../eladmin/README.en.md) for server setup and the [Maven project](../eladmin/pom.xml) for back-end dependencies.

[Project documentation (Chinese)](https://eladmin.vip) · [Online demo (MyBatis-Plus edition)](https://eladmin.vip/demo/)

## Front-End Template

The original template was based on [vue-element-admin](https://github.com/PanJiaChen/vue-element-admin). See the [template guide (Chinese)](https://panjiachen.github.io/vue-element-admin-site/zh/guide/).

## Development and Production Builds

Use Node.js 20 or later (22 LTS recommended) and npm 10 or later. From the repository root, change to `eladmin-web/`. If you use nvm, run `nvm use` there to select Node.js 22.

```bash
# Install dependencies
npm install

# Start the development server at http://localhost:8013
npm run dev

# Build for production
npm run build:prod
```

## Credits

- Open source development licenses for non-commercial use: [JetBrains](https://www.jetbrains.com/)
- Front-end template: [PanJiaChen](https://github.com/PanJiaChen/vue-element-admin)
- Generic CRUD components: [Moxun](https://github.com/moxun1639)
- Anonymous endpoints and Redis rate limiting: [j.yao.SUSE](https://github.com/everhopingandwaiting)
- Annotation-based generic queries: [d15801543974](https://github.com/d15801543974)
