# S11-A 系统验收工具包

本包只添加测试和工具，不覆盖 S0～S10 业务代码，不替换数据库配置。

1. 停止前后端及正在运行的测试；MySQL80 保持 Running。保存 S10 commit/tag v0.11.0，先备份演练。
2. 在项目根目录运行 `py -3 tools/s11/database_check.py backup-restore --out D:\ClubActivityBackups`，输入 root 密码；所有表 same_rows=true 且 all_match=true。恢复到唯一新库，不覆盖 club_activity。文件包含敏感摘要/密文，放在 Git 外，限制访问。记录恢复时间、每日备份机制及 RPO/RTO；单次演练不等于已实现每日备份。原 ACTIVITY_CODE_KEY 单独安全备份。
3. `py -3 tools/s11/database_check.py prepare-test` 创建新的测试库，使用 S1 原始表、索引、种子，仅授予现有 club_app 该新库 DML 权限。记下输出的 TEST_DATABASE 和 SPRING_DATASOURCE_URL。禁止在真实库运行新增并发测试。
4. 在 `backend/src/test/java/com/campus/club/auth/SessionIntegrationTest.java` 中，将唯一 `.andExpect(jsonPath("$.database").value("club_activity"));` 改为 `.andExpect(jsonPath("$.database").value(System.getenv().getOrDefault("S11_EXPECTED_DATABASE", "club_activity")));`。此处仅调整测试对数据库名的断言；如果本地文件不一致，手工查看对应断言，不覆盖整个文件。
5. IDEA Terminal 进入 backend；安全输入 club_app 密码并加载原密钥。设 `$env:S11_ISOLATED='true'`、`$env:S11_EXPECTED_DATABASE` 为新测试库名、`$env:SPRING_DATASOURCE_URL` 为上一步完整 JDBC URL。运行 `mvn clean verify`（含新增两项）。复制 surefire-reports 到独立证据目录。若有失败保留报告，不能跳过。完成后移除上述三个临时变量；确认正常服务再次连接 club_activity，而不是测试库。普通测试运行未设 S11_ISOLATED 时，新并发类将被跳过，这是保护措施。
6. 启动正常后端（端口8080）及前端（5173）。在项目根目录运行 `py -3 tools/s11/http_acceptance.py security`；应用模拟账号统一密码，不是 root 或 club_app。测试会创建/注销测试会话，不修改业务数据。暂停业务写入。运行 `py -3 tools/s11/http_acceptance.py load --workers 100 --rounds 5 --out D:\ClubActivityEvidence\s11-load`。100独立会话，同一模拟学生账号，5轮并发 GET，另测10次报表；登录和预热不计时。仅代表现有本地数据规模的读接口测试，不是生产容量认证，不包含登录、写操作吞吐及浏览器渲染；失败时查看CSV。数据少时仍需独立大规模负载测试。
7. Workbench 打开 `tools/s11/invariants.sql` 执行。16项预期为0；非零必须定位，不得自动删改。运行前端测试和 build，按 docs/AC-01-36验收矩阵.md 完成跨模块演示及人工检查。所有结果以本地运行证据为准。

Python 3 标准库即可，无额外 pip 包。Windows 使用 py -3 或 python。工具仅请求本机 127.0.0.1:8080 和 MySQL 127.0.0.1:3306。数据库工具临时通过子进程环境传递 MYSQL_PWD，不输出密码，不永久设置变量。备份/恢复新库及测试库保留供检查；清理应在确认后单独进行，切勿删除 club_activity。
