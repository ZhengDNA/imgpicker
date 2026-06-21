# IMGPICKER

从服务器上浏览图片，删除不想要的图片。

运行只需要一个jar包，干净无依赖，如果没有配置文件会自己生成。

***本仓库里的代码由 ai 生成***

<video src="example.mp4"></video>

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

前端打包会直接打到后端的静态目录里，直接访问后端服务就行。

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

配置:

如果当前目录没有 `credentials.json`，系统会生成一个。默认账号是 `admin`，密码 `admin123`，密码使用 `Bcrypt` 加密。可以在页面的管理用户页面可视化配置。

如果当前目录没有 `config.json`，系统会生成一个。可以在页面可视化配置，一般来说看一眼就会。
