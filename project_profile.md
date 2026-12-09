# project_profile.md

## 技术栈
- 后端：Java 8 + Maven 3.9（沙箱默认 JDK 即 1.8.0_504，无需设 JAVA_HOME）
- 前端：Node 22 + npm 10（沙箱内置）
- 切 JDK 17：export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64

## 沙箱验证能力边界
| 事项 | 可验证 | 命令 |
|---|---|---|
| Java 后端编译 | 是 | mvn -q -DskipTests compile |
| Java 单测 | 是 | mvn -q test |
| 前端依赖安装 | 是 | npm ci |
| 前端构建 | 是 | npm run build |
| 微信小程序（WXML/WXS） | **否** | 沙箱无微信开发者工具 |
| 真机联调 / 后端运行时 | **否** | 沙箱不部署服务 |

## 验收口径
- 上表标「是」的项：必须附命令执行结果，失败可打回。
- 上表标「否」的项：**禁止**以"未编译/未运行/未测试"为由打回，只能给静态审查意见。

## 可修改范围
- （按需求填写；未填写时默认：仅允许修改需求明确指出的文件）

## 依赖与环境说明
沙箱的 $HOME 由平台按会话注入，Maven 与 npm 依赖不跨需求复用。
首次编译出现大量 Downloading 输出、耗时较长属预期现象，不视为故障，
也不得据此判定环境不可用。
