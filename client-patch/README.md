# Java 登录客户端补丁

该目录维护 `rr_fixes_100_p.pak` 的 Java 服务端登录界面覆盖层。游戏内只保留邮箱、密码、登录和注册入口；注册按钮通过系统浏览器打开 `http://127.0.0.1:8800`。

构建：

```powershell
.\client-patch\build.ps1
```

产物：`target/client-patch/rr_fixes_100_p.pak`。

`build.ps1` 使用固定版本的 Terser 压缩登录脚本，并在原补丁中原位替换对应条目、更新条目 SHA-1。该方式保留客户端要求的特殊 V11 索引与封装；校验过 SHA-256 的 `repak 0.2.3` 仅用于读取索引进行验证，不再重新封装 PAK。构建不会自动覆盖游戏目录中的补丁。
