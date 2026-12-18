# AppliedE

这是 [AppliedE](https://github.com/62832/AppliedE) 的非官方移植版。
KleinBlue_ 于 2026 年 12 月 7 日将原作移植到 Minecraft 1.12.2 / Cleanroom，并调整了代码和资源路径。

## 许可证与署名

- **代码**沿用原作的 [GNU LGPL v3.0](LICENSE)（`LGPL-3.0-only`）。原作者为 90（62832），移植及修改由 KleinBlue_ 完成。
- **来自原作的资源及其改编版本**采用 [CC BY-NC-SA 3.0](https://creativecommons.org/licenses/by-nc-sa/3.0/deed.zh-hans)（署名、非商业性使用、相同方式共享）。本移植版保留了原始 PNG 图像。
- 根据[原作的署名说明](https://github.com/62832/AppliedE#license)，部分美术资源源自 Applied Energistics 2 和 ProjectE，另有部分由 [Sea_Kerman](https://modrinth.com/user/Sea_Kerman) 提供。详见[资源授权说明](ASSETS-LICENSE.md)。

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
