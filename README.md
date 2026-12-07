# AppliedE

移植自 [AppliedE](https://github.com/62832/AppliedE)（作者 62832，LGPL-3.0），本仓库于 2026 年将其移植到
Minecraft 1.12.2 / Cleanroom，并做了修改。

## 构建

需要 JDK 25，以及已在 PATH 上的 Git（构建插件用它计算版本号）。

Windows:

```
.\gradlew.bat build
```

Linux / macOS:

```
./gradlew build
```

产物在 `build/libs/appliede-<版本>.jar`。

`build` 会顺带执行单元测试和代码风格检查，想跳过风格检查：

```
.\gradlew.bat build -x checkstyleMain -x checkstyleTest
```
