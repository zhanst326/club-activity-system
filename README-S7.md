# S7 报名与签到（MOD-04）
适用基线 S6 / v0.7.0；无需数据库迁移或新增依赖。先提交 S6，停止前后端，再将本包合并到项目根目录。保留数据库和前期代码。

## 文件与执行
- 正式代码 7 个 Java 文件（其中 SecurityConfig 覆盖）；测试 3 个 Java 文件全部放在 src/test/java。
- 前端新增 api/participation.js、views/ParticipationView.vue；覆盖 router/index.js、views/ActivityView.vue、views/WorkbenchView.vue。
- 保持 MySQL80 运行，IDEA Terminal 设置 DB_PASSWORD 与原 ACTIVITY_CODE_KEY。
- `mvn clean test "-Dtest=ParticipationIntegrationTest,ParticipationTransactionTest,CheckAttemptLimiterTest"`，预计 13 项。
- `mvn clean verify`，若前6阶段46项测试完整保留，预计59项。
- 前端 `npm.cmd run test:unit -- --run`（或 `npm.cmd exec -- vitest run`），`npm.cmd run build`，再分别启动前后端。

## 接口
IF-18 POST /api/activities/{id}/registrations；IF-19 POST /api/registrations/{id}/cancel（报名记录 ID）；IF-20 GET /api/activities/{id}/registrations 与 /export；IF-21 POST /api/activities/{id}/quota-requests 与 POST /api/quota-requests/{id}/decision；IF-22 POST /api/activities/{id}/checkins，负责人读取码沿用 S6；IF-23 GET /api/activities/{id}/checkin-summary 与 POST /api/activities/{id}/close；IF-24 由 CreditRecognitionService 在结项事务中执行。补充 GET /api/activities/{id}/participation、/api/registrations/mine、/api/quota-requests、/api/quota-requests/mine。

## 验收
本地时间统一 Asia/Shanghai。报名及签到采用左闭右开窗口。已报名活动 19 可在报名窗口内用于测试，若未开放不要直接改数据库；另建测试活动。使用三种模拟角色登录，验证报名、取消、重报、名单与CSV、名额审批、正确签到、结项及积分生成。测试不会要求修改系统时钟；专项测试使用自建相对时间样本。

## 工程约定与限制
报名/取消/签到/名额审批/结项按活动行锁串行化；名额批准再通过原 VenueService 校验容量。基础认定只对有效签到且有效报名者生成批准积分（包括0分），认定消息与结项同事务。结项后仍保留有效报名和签到历史，取消活动沿用 S6 接口。签到每账号每分钟最多5次请求，单 JVM 内存限速、重启重置，不适合多实例部署。CSV 防公式注入并使用 UTF-8 BOM。重复结项返回原汇总，禁止重复计分。积分查询与纠错在 S8 实现。

专项 MVC 测试10项在测试事务回滚；限速单元测试1项；独立事务测试2项使用真实提交和独立连接，结束时按新建样本ID清理。若异常中断，可检查标题 S7_TX_ 开头的测试样本，勿删除真实业务记录。独立事务测试将消息服务模拟，以专注并发及故障回滚；实际通知在 MVC 测试中检查。所有测试仅用于本地模拟数据库。

本包仅静态验证，未在用户的 Maven、MySQL、Vue 环境执行编译或测试。
