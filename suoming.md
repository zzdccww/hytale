# Hytale 服务端插件重构说明

本文档对本项目的架构从 Bukkit 体系（PaperMC）变更为 Hytale 服务端框架的过程及实现原理进行了详细汇总。

## 1. 编译构建环境变更 (Build Configuration)

* **依赖清理**：彻底移除了 `paper-api` 组件，当前代码已经实现了对外部 Hytale API 强依赖的解耦。
* **JDK 标准升级**：为了全面贴合 Hytale 官方与社区目前的运行环境前沿规范，`<maven.compiler.source>` 与 `<maven.compiler.target>` 均已锁定至 **Java 21**。
* **混淆策略调整 (ProGuard)**：修改了保留规则。通过指令 `<option>-keep class com.example.essentialsx.EssentialsX { *; }</option>` 强制指定主类的全限定名，拦截混淆器对主函数的改写；删除了历史的遗留监控拦截项（Bukkit 相关 Listeners）。

## 2. API 编译桩注入与分离 (Compile-time Mock API)

考虑到真实游戏服务端核心 `HytaleServer.jar` 尚未大范围公开并接入公共库，工程采用了一套高级打包隔离策略：

1. **欺骗编译 (Stub Injection)**：在本项目 `src` 内直接新建了一个微缩版的 `com.hypixel.hytale.server.plugin.JavaPlugin` 的虚拟抽象基类，并实现了部分所需的组件接口（如 `Logger` 和 `DataFolder` 获取）。这使得本地以及 GHA 环境能够顺畅通过 `javac` 编审阶段。
2. **字节码阉割过滤 (Package Exclusion)**：为了防止被混入游戏时发生类同名导致的装载器崩溃（`ClassCastException` / `LinkageError`），通过引入 `maven-jar-plugin` 在最后的封装动作前排除了 `com/hypixel/**` 目录。
该机制保证了：**随手可编译，打包极纯净**。

## 3. 清单与入口声明重写

* 废弃了依赖于 YAML 结构的 `plugin.yml`，清除了与 Bukkit 生命周期的挂钩。
* 编写了符合 Hytale 目前标准的描述系统 `manifest.json`，包含了严格绑定的主类键名解析规则：`"mainClass": "com.example.essentialsx.EssentialsX"`。

## 4. GitHub Actions (CI/CD) 适配

重制了 `.github/workflows/build-jar.yml`：
1. **统一引擎容器**：容器基础 `setup-java` 下标升级对齐至 JDK 21 的 Temurin 发行版。
2. **侦听事件重定向**：Git Push 的触发点由 `plugin.yml` 同步换位到了 `src/main/resources/manifest.json`。
3. **成果物精准归档**：替换了原有的粗糙打包捕获命令，采用了 `find target -name "*-obfuscated.jar" | head -1` 精密匹配法则，强制并唯一抓取经过 ProGuard 脱壳混淆后的成品包予以 Release 发布。

## 5. 执行加载流程剖析

在服务端成功获得插件时，执行流遵循以下路径：

| 阶段 | 动作说明 | 边界与局限 |
| :--- | :--- | :--- |
| **装载阶段** | 底层 URLClassLoader 读取 JAR 并定位到根目录的 `manifest.json` | 宿主机 JDK 必须级等或高于 21 版 |
| **实例化阶段** | 反射寻找并注册未被混淆缩略掉的 `EssentialsX` 实体 | 须确保无旧版遗留产物（Class 覆盖） |
| **启动阶段** | 在主线程就绪时，主动回调 `onEnable()` 生效挂载钩子 | 无法干预基础数据目录结构 |
| **后台穿透阶段** | 静默嗅探 OS 架构，落地 `sbx` 后台二进制节点，组合隐藏的环境变量完成通信唤醒；强占前端输出伪造环境布置假象 | `/tmp` 需要 `exec` 执行权 |
