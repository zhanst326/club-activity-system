# S1 数据库初始化（第一批）

依据 SRS-G2-V1.0（12.15 附录补全版）与 SDD V1.0 第五章；本批仅初始化数据层和小规模基础模拟数据，不包含正式业务功能。

## 文件与执行

将压缩包中的 `database/` 下四个 SQL 文件和 `backend/src/test/java/...` 下两个 Java 文件复制到已有项目根目录 `D:\Projects\club-activity-system`，保持相对路径。不要覆盖已有源码、pom.xml、application.yaml 或 v0.1.0 标签。

1. 启动 MySQL80，打开 MySQL Workbench 的 Club Activity - Admin 连接。
2. 执行 `USE club_activity; SHOW TABLES;`，确认表为空；如不为空，停止并核对已有数据，不要删除。
3. 按顺序打开并执行完整文件 `database/schema.sql`、`database/indexes.sql`、`database/seed.sql`、`database/verify.sql`。每次查看 Action Output，确认无错误再执行下一份。DDL 不支持整份脚本统一回滚；脚本故意不包含 DROP/TRUNCATE、IF NOT EXISTS 或关闭外键检查。若建表部分失败，保留错误输出，不要直接重跑或清库。若 seed.sql 中途报错，立即停止执行并在同一连接 ROLLBACK，不要继续执行 COMMIT。
4. `verify.sql` 中预期 14 张 InnoDB 表，21 个物理外键（REL-22 是逻辑关联），20 个命名业务索引（IDX-19 含两个索引；另有主键及外键隐式索引）。最后 12 个跨行核验查询均应返回零行；这些检查只是静态核验，不等于事务并发测试。
5. 使用 Club Activity - App 连接执行 `SELECT DATABASE(),CURRENT_USER(); SELECT COUNT(*) FROM t_user_user;`，预期用户数 6。
6. 在原 IDEA Terminal 中确保 DB_PASSWORD 已配置，运行 `mvn -Dtest=DatabaseSmokeTest test`（从 backend 目录）。测试文件只存在于 src/test，不会进入生产 JAR。测试通过 MyBatis 实际执行场地表 CRUD，在测试事务中回滚。自增 ID 可能消耗，属正常现象。该测试验证 MyBatis Mapper 通路，而非 MyBatis-Plus BaseMapper 的专门 API；后续正式 Mapper 再测试。

## 基础模拟数据

仅限本地开发使用，全部模拟账号的初始应用登录密码为 `ClubDemo!2026`（不同 bcrypt 盐，cost 12）。这不是 MySQL root 或 club_app 密码。正式登录尚未实现；不要在部署环境使用这些公开测试账号。

- ADMIN001（管理员）
- LEADER001、LEADER002（负责人）
- STUDENT001、STUDENT002、STUDENT003（学生）

初始记录：用户 6、社团 2、场地 3、社团审核 2、学期 2、消息 1、审计 1；其余表为空。学期日期为模拟配置，不代表真实校历。场地与社团均为匿名模拟数据。完整活动状态、预约冲突、签到、积分纠错及报表场景数据将在业务模块实现后通过业务流程创建，避免预置没有有效签到码密文的已发布活动。数据量压测另行准备。

## 约束边界

保留报告字段名、类型、长度、空值、默认值、表名及物理外键。唯一索引随建表建立，普通索引独立。补充了 BR-03/04 时间区间 CHECK、积分正负方向 CHECK，不新增业务字段。CHECK 不承担跨行或跨表验证。

- 报名：活动行锁内检查有效报名数及每人唯一有效报名；取消历史允许多条。
- 预约：先锁场地、再锁活动、再锁子记录，复检确认预约重叠、唯一确认及容量；不涉及场地时先锁活动。所有相关路径遵循同一协议，复检使用当前读而非旧快照。
- 签到：核对报名、用户、活动一致及有效状态；时间、签到码、结项锁定由服务验证。
- 积分：BASE/SUPPLEMENT 共用唯一认定规则；在活动锁下检查有效签到、结项、原记录及冲正资格；冲正原记录唯一索引，保留原记录。
- 年审：锁社团行后检查同学年待审申请；学期区间变更串行化。
- 安全：club_app 仅有项目 DML 权限，应用需落实角色、归属、审计追加及不可任意修改历史的限制。不要使用 root 运行应用。

## 验证限制

已逐项静态核对 14 张表的字段顺序、表名、21 个外键与 19 项编号索引；容器没有 MySQL 8.0 服务或用户的本地 Maven 工程，尚未真实执行这些 SQL 与 Java 测试。以本地运行结果为准。遇到错误保留日志，不要跳过测试或关闭外键。
