# S12 — Windows 本机部署与交付

## 范围
仅供本机模拟数据课程实训；监听 127.0.0.1:8080。JDK 21、MySQL 8.0；构建另需 Maven 3.9.9、Node/npm、Python 3。运行 JAR 不需要 Node 或 IDEA。不是生产环境部署，不应对公网开放共享演示账号。原数据库 `club_activity` 不重新初始化。

## 源码导入与验证
1. 保存 S11 commit，解压本包至项目根目录（新增文件，不覆盖旧业务源码）。运行 `py -3 .\tools\s12\apply_spa.py`。检查 `git diff`：仅新增 GET/HEAD 页面和静态文件白名单，API 授权、CSRF、默认 denyAll 仍保留。
2. 保留 S11 的独立测试库配置（S11_ISOLATED、S11_EXPECTED_DATABASE、SPRING_DATASOURCE_URL）、DB_PASSWORD 及原 ACTIVITY_CODE_KEY，在 backend 执行 `mvn clean verify`；在 frontend 执行 `npm.cmd run test:unit -- --run` 和 `npm.cmd run build`。测试通过后再打包。不要用正式库运行故障注入测试。
3. 停止 Vite 和旧 Spring Boot 进程，回到项目根目录执行 `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\s12\build-release.ps1`。该 Bypass 只适用于本次子进程。默认输出 D:\ClubActivityRelease\v1.0.0，不覆盖已有目录。打包阶段跳过重复测试，不代表验收通过。
4. 在管理员 PowerShell 确认 MySQL80 Running。进入输出目录执行 `powershell -NoProfile -ExecutionPolicy Bypass -File .\start-release.ps1`，输入 club_app 密码。必须使用原 ACTIVITY_CODE_KEY（Windows 用户环境变量）。不将密码/密钥写入脚本、命令参数或 Git。
5. 在另一个 PowerShell 中执行 `py -3 D:\ClubActivityRelease\v1.0.0\smoke_release.py`，再在项目根目录执行 `py -3 .\tools\s11\http_acceptance.py security`。浏览器访问 http://127.0.0.1:8080/，三角色登录、刷新深层页面、退出、检查业务、导出。确认管理员数据库诊断返回 club_activity。停止服务用 Ctrl+C。
6. 如需重新构建，传入 `-Out D:\ClubActivityRelease\v1.0.0-rc2`；不覆盖上一运行包。源码回归及运行包验证均成功后提交 Git、创建 v1.0.0 标签，使用 git archive 导出已提交源码。实际测试证据单独保存，不伪造测试状态。

## 新机器（仅本地模拟环境）
已有数据库请跳过此项。安装 JDK 21 和 MySQL 8.0；通过 Workbench root 创建空库 `club_activity`（utf8mb4 / utf8mb4_0900_ai_ci），依次运行包内 database/schema.sql、indexes.sql、seed.sql。仅对新空库执行；禁止覆盖既有记录。创建 club_app@localhost 并仅授予 SELECT, INSERT, UPDATE, DELETE。新建空库可生成新 32 字节 AES 密钥；如恢复旧库必须安全迁移对应原密钥。演示账号 ADMIN001 / LEADER001 / STUDENT001 使用课程模拟密码，不在公网使用。按启动步骤运行。

## 交付与限制
保留运行 JAR、启动脚本、数据库初始化脚本、源码 ZIP、需求及设计报告、成果展示报告、AC-01～36 验收矩阵及真实证据。备份、密钥、数据库密码、含身份信息的日志或测试报告不得直接公开提交；按需要脱敏。每日备份调度需有实际运行记录。之前的 100 并发结果只代表实际测试数据规模；报表空数据结果不能替代有数据的性能验证。S12 脚本未在真实 Windows/Maven/MySQL 环境中执行，需按步骤验证。
