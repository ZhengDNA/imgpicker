# IMGPICKER

从服务器上浏览图片，删除不想要的图片。

只有一个jar包，干净无依赖。

## 前端

环境（仅供参考）:

- node v22.14.0
- npm/npx 10.9.2

装好依赖后 build:

```shell
cd frontend
npx vite build
```

## 后端

前端打包会直接打到后端的静态目录里。

环境:

- jdk 17
- maven 3.9.6

运行:

```shell
cd backend
mvn spring-boot:run
```

build:
```shell
cd backend
mvn package
```

部署脚本:

需要按实际情况修改脚本中的 JAVA_BIN 变量。linux 版本的我已经修改过。

- windows: [restart.bat](backend/restart.bat)
- linux: [restart.sh](backend/restart.sh)

