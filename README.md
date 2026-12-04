# wuwa-server

《鸣潮》的本地/私人服务端（当前3.7版本，可能适配其他版本），使用 **Java 21 + Spring Boot** 重写原 Zig 实现[zigrika](https://github.com/shilonyin/zigrika)。
协议、KCP 网关、登录、配置下发、玩家数据与 GM 管理面板均由本项目独立实现，运行时不依赖 Zig。

当前版本：`0.1.0-SNAPSHOT`

- HTTP：登录 `10001`、配置 `5500`、管理面板 `8800`
- 游戏网关：UDP/KCP `13100`
- 数据库：PostgreSQL（jOOQ + Flyway 自动迁移）

## 运行

### 1. 准备

- JDK 21
- PostgreSQL
- `data/` 目录（**必需**，不随仓库提交，待项目稳定后提供此些文件的压缩包）：
  - `data/BinData/`：3.7 BinData
  - `data/cfg/`：客户端配置 `index/`、`key`、`iv`
- [单击此处下载，当前版本 3.7](https://download.imzako.com/wuwa-server/data.zip)  
在项目根目录创建 `.env`：

```ini
JAVA_HOME=E:\DevEnv\Java\jdk-21.0.12.1
SPRING_DATASOURCE_URL=jdbc:postgresql://127.0.0.1:5432/wuwa
SPRING_DATASOURCE_USERNAME=wuwa
SPRING_DATASOURCE_PASSWORD=你的密码
```

数据目录位置可通过 `application.properties` 的 `wuwa.data-root`（默认 `./data`）调整。

### 2. 构建并启动

```powershell
.\mvnw.cmd -DskipTests package
powershell -ExecutionPolicy Bypass -File .\start.ps1
```

启动后 Flyway 会自动建表/升级数据库，网关日志出现 `GAME_UDP_NATIVE listening ... 13100` 即就绪。

### 3. 注册与登录

1. 打开管理面板 <http://127.0.0.1:8800>，注册账号（会自动创建玩家）。
2. 客户端登录界面使用同一邮箱/密码登录。

### 4. 客户端

- 使用 Helios 启动：`helios_launcher.exe -krqlv=uhd -krpkg=min`
- 登录界面补丁位于 `client-patch/`，构建：

```powershell
.\client-patch\build.ps1
```

产物 `target/client-patch/rr_fixes_100_p.pak`，需要放到客户端
`Client/Content/Paks/rr_fixes_100_p.pak`（覆盖前先关闭游戏）。

## 可玩性
![img_1.png](res/img_1.png)
![img.png](res/img.png)
![img_2.png](res/img_2.png)
![img_3.png](res/img_3.png)

## 已验证可用的功能

传送、背包、邮件、时间、拍照、好友（仅服务端数据）、编队编辑等基础功能可正常使用。

## 已知限制

以下问题来自实际客户端测试（详见 `wuwa.txt`），将会视优先级逐一解决。

**高优先级**

- [ ]  地图不刷怪物、NPC 和 Boss  
~~ - [x] 编队中的成员无法出战 ~~  
- [ ]  点击「飞讯」「索拉指南」「合成」会卡死，只能手动关闭游戏  
- [ ]任务系统受限于地图不刷怪/ NPC，无法正常推进  

**中优先级**

- [ ]  数据坞、声骸图鉴为空；数据融合/数据重构存在异常  
- [ ]  科考摩托的扩展模块、改装任务、外观异常  
- [ ]  万物图鉴黑屏  
- [ ]  长迹伴行存在明显错误  

**低优先级**

- [ ]  共鸣者技能外的部分功能、先约电台未实现  

**其他**

- [ ]  多人联机、攻略站未开启；活动、商城为空属预期  
- [ ]  新注册账号暂未做新手初始化（默认没有角色/武器/声骸/物品）；已有数据库中的玩家数据不受影响  
