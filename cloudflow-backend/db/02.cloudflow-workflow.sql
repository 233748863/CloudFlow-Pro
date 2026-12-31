-- =========================================================
-- CloudFlow Pro - 工作流引擎与低代码表单核心模块数据库脚本（v2.1 推倒重做版）
-- 架构：26 张核心业务表 + 1 张不可篡改合规审计表 = 27 张表（原 46 张净减 19 张）
-- 编码规范：InnoDB / utf8mb4 / utf8mb4_0900_ai_ci / 多租户 tenant_id / 乐观锁 lock_version
-- =========================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- =========================================================
-- 0. 清理旧版 46 张 wf_* 表及历史触发器（含全部僵尸发布表/双写监控表/碎片表）
-- 注：wf_callback_side_effect 已归位至业务消费侧脚本 03.cloudflow-hr.sql
-- =========================================================
DROP TRIGGER IF EXISTS trg_wf_audit_log_no_delete;
DROP TRIGGER IF EXISTS trg_wf_audit_log_no_update;

-- 旧版废弃/合并表清理
DROP TABLE IF EXISTS wf_deploy_approval_step;
DROP TABLE IF EXISTS wf_deploy_approval;
DROP TABLE IF EXISTS wf_deploy_impact;
DROP TABLE IF EXISTS wf_deploy_notification;
DROP TABLE IF EXISTS wf_deploy_rollback_history;
DROP TABLE IF EXISTS wf_deploy_record;
DROP TABLE IF EXISTS wf_deploy_window;
DROP TABLE IF EXISTS wf_hot_update_record;
DROP TABLE IF EXISTS wf_template_archive;
DROP TABLE IF EXISTS wf_process_category;
DROP TABLE IF EXISTS wf_process_definition;
DROP TABLE IF EXISTS wf_form_definition;
DROP TABLE IF EXISTS wf_form_field_permission;
DROP TABLE IF EXISTS wf_form_draft;
DROP TABLE IF EXISTS wf_process_instance;
DROP TABLE IF EXISTS wf_process_snapshot;
DROP TABLE IF EXISTS wf_node_record;
DROP TABLE IF EXISTS wf_task_history;
DROP TABLE IF EXISTS wf_task_read;
DROP TABLE IF EXISTS wf_task_urge;
DROP TABLE IF EXISTS wf_urge_effect;
DROP TABLE IF EXISTS wf_task_attachment;
DROP TABLE IF EXISTS wf_task_delegation;
DROP TABLE IF EXISTS wf_task_add_sign;
DROP TABLE IF EXISTS wf_countersign_task;
DROP TABLE IF EXISTS wf_process_copy;
DROP TABLE IF EXISTS wf_parallel_join;
DROP TABLE IF EXISTS wf_agent_setting;
DROP TABLE IF EXISTS wf_process_monitor;
DROP TABLE IF EXISTS wf_task_monitor;
DROP TABLE IF EXISTS wf_node_monitor;
DROP TABLE IF EXISTS wf_timeout_alert;
DROP TABLE IF EXISTS wf_anomaly_alert;
DROP TABLE IF EXISTS wf_reconcile_alert;
DROP TABLE IF EXISTS wf_escalation_chain;
DROP TABLE IF EXISTS wf_escalation_log;
DROP TABLE IF EXISTS wf_performance_stats;
DROP TABLE IF EXISTS wf_callback_dead_letter;
DROP TABLE IF EXISTS wf_transaction_message;

-- 新版 27 张表幂等重置
DROP TABLE IF EXISTS wf_audit_log;
DROP TABLE IF EXISTS wf_sequence;
DROP TABLE IF EXISTS wf_instance_link;
DROP TABLE IF EXISTS wf_metric_hourly;
DROP TABLE IF EXISTS wf_dead_letter;
DROP TABLE IF EXISTS wf_alert;
DROP TABLE IF EXISTS wf_sla_escalation_rule;
DROP TABLE IF EXISTS wf_agent_rule;
DROP TABLE IF EXISTS wf_gateway_branch_arrival;
DROP TABLE IF EXISTS wf_gateway_activation;
DROP TABLE IF EXISTS wf_copy_record;
DROP TABLE IF EXISTS wf_countersign_vote;
DROP TABLE IF EXISTS wf_countersign_group;
DROP TABLE IF EXISTS wf_task_candidate;
DROP TABLE IF EXISTS wf_task_action_log;
DROP TABLE IF EXISTS wf_task;
DROP TABLE IF EXISTS wf_node_execution;
DROP TABLE IF EXISTS wf_instance;
DROP TABLE IF EXISTS wf_launch_draft;
DROP TABLE IF EXISTS wf_node_field_permission;
DROP TABLE IF EXISTS wf_form_version;
DROP TABLE IF EXISTS wf_form;
DROP TABLE IF EXISTS wf_hot_migration_log;
DROP TABLE IF EXISTS wf_template;
DROP TABLE IF EXISTS wf_definition_version;
DROP TABLE IF EXISTS wf_definition;
DROP TABLE IF EXISTS wf_category;

-- =========================================================
-- 域一：流程定义、多级分类与模板市场（5 张表）
-- =========================================================

-- 1. 多级流程分类树
CREATE TABLE wf_category (
  category_id     BIGINT          NOT NULL AUTO_INCREMENT COMMENT '分类ID',
  tenant_id       BIGINT          NOT NULL DEFAULT 100000 COMMENT '租户ID',
  parent_id       BIGINT          NOT NULL DEFAULT 0 COMMENT '父级分类ID(0为顶级)',
  ancestors       VARCHAR(255)    NOT NULL DEFAULT '0' COMMENT '祖级路径(逗号分隔)',
  category_code   VARCHAR(64)     NOT NULL COMMENT '分类编码',
  category_name   VARCHAR(100)    NOT NULL COMMENT '分类名称',
  icon            VARCHAR(64)     DEFAULT 'folder' COMMENT '图标标识',
  sort_order      INT             NOT NULL DEFAULT 0 COMMENT '同级排序号',
  status          VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE' COMMENT '状态(ACTIVE/DISABLED)',
  remark          VARCHAR(500)    DEFAULT NULL COMMENT '备注',
  lock_version    INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  create_by       VARCHAR(64)     DEFAULT '' COMMENT '创建人',
  create_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by       VARCHAR(64)     DEFAULT '' COMMENT '更新人',
  update_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (category_id),
  UNIQUE KEY uk_wf_cat_tenant_code (tenant_id, category_code),
  KEY idx_wf_cat_tenant_parent (tenant_id, parent_id, sort_order)
) ENGINE=InnoDB AUTO_INCREMENT=100 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='多级流程分类树';

-- 2. 流程定义逻辑主档（1 process_key = 1 行，列表查询零 LONGTEXT 扫表）
CREATE TABLE wf_definition (
  definition_id     VARCHAR(64)     NOT NULL COMMENT '流程定义主档ID',
  tenant_id         BIGINT          NOT NULL DEFAULT 100000 COMMENT '租户ID',
  process_key       VARCHAR(64)     NOT NULL COMMENT '流程唯一编码Key',
  process_name      VARCHAR(100)    NOT NULL COMMENT '流程名称',
  category_id       BIGINT          DEFAULT NULL COMMENT '所属分类ID',
  business_type     VARCHAR(64)     DEFAULT NULL COMMENT '关联跨模块标准业务类型编码',
  icon              VARCHAR(64)     DEFAULT 'git-branch' COMMENT '展示图标',
  description       VARCHAR(500)    DEFAULT NULL COMMENT '流程说明',
  tags_json         JSON            DEFAULT NULL COMMENT '标签数组JSON',
  active_version_id VARCHAR(64)     DEFAULT NULL COMMENT '当前线上已发布版本ID',
  active_version_no INT             DEFAULT NULL COMMENT '当前线上已发布版本号',
  draft_version_id  VARCHAR(64)     DEFAULT NULL COMMENT '当前最新草稿版本ID',
  start_perm_type   VARCHAR(20)     NOT NULL DEFAULT 'ALL' COMMENT '发起权限类型(ALL/DEPT/ROLE/USER)',
  start_perm_json   JSON            DEFAULT NULL COMMENT '发起权限目标ID集合JSON',
  status            VARCHAR(20)     NOT NULL DEFAULT 'DRAFT' COMMENT '状态(DRAFT/ACTIVE/DISABLED/ARCHIVED)',
  archived_at       DATETIME        DEFAULT NULL COMMENT '归档时间',
  archived_by       VARCHAR(64)     DEFAULT NULL COMMENT '归档操作人',
  template_id       VARCHAR(64)     DEFAULT NULL COMMENT '来源模板ID',
  dept_id           BIGINT          DEFAULT NULL COMMENT '归属部门ID',
  lock_version      INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  deleted           TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '逻辑删除(0否 1是)',
  create_by         VARCHAR(64)     DEFAULT '' COMMENT '创建人',
  create_time       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by         VARCHAR(64)     DEFAULT '' COMMENT '更新人',
  update_time       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (definition_id),
  UNIQUE KEY uk_wf_def_tenant_key (tenant_id, process_key),
  KEY idx_wf_def_cat_status (tenant_id, category_id, status, deleted),
  KEY idx_wf_def_biz_type (tenant_id, business_type, status),
  KEY idx_wf_def_status (tenant_id, status, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='流程定义逻辑主档表';

-- 3. 不可变流程定义版本表（支持极简流/专业画布双模式共享标准 DSL v2）
CREATE TABLE wf_definition_version (
  version_id          VARCHAR(64)   NOT NULL COMMENT '版本主键ID',
  tenant_id           BIGINT        NOT NULL DEFAULT 100000 COMMENT '租户ID',
  definition_id       VARCHAR(64)   NOT NULL COMMENT '流程定义主档ID',
  process_key         VARCHAR(64)   NOT NULL COMMENT '流程Key快照',
  version_no          INT           NOT NULL COMMENT '递增整数版本号',
  semantic_version    VARCHAR(24)   NOT NULL DEFAULT '1.0.0' COMMENT '语义化版本号',
  status              VARCHAR(20)   NOT NULL DEFAULT 'DRAFT' COMMENT '版本状态(DRAFT/PUBLISHED/DEPRECATED)',
  form_id             VARCHAR(64)   DEFAULT NULL COMMENT '绑定表单ID',
  form_version_no     INT           DEFAULT NULL COMMENT '绑定表单版本号(发布时锁定)',
  graph_json          LONGTEXT      NOT NULL COMMENT '标准 WorkflowGraphDSL v2 JSON',
  settings_json       JSON          DEFAULT NULL COMMENT '全局流程策略快照(去重/防重/标题模板等)',
  model_digest        CHAR(64)      NOT NULL COMMENT 'SHA-256模型内容校验摘要',
  change_type         VARCHAR(20)   DEFAULT 'minor' COMMENT '变更类型(major/minor/patch)',
  change_log          VARCHAR(500)  DEFAULT NULL COMMENT '版本变更说明',
  is_rollback         TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '是否由历史回滚产生',
  rollback_from_ver   INT           DEFAULT NULL COMMENT '回滚来源版本号',
  published_by        BIGINT        DEFAULT NULL COMMENT '发布人ID',
  published_by_name   VARCHAR(100)  DEFAULT NULL COMMENT '发布人姓名',
  published_at        DATETIME      DEFAULT NULL COMMENT '发布时间',
  create_by           VARCHAR(64)   DEFAULT '' COMMENT '创建人',
  create_time         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (version_id),
  UNIQUE KEY uk_wf_defver_num (tenant_id, definition_id, version_no),
  KEY idx_wf_defver_def_status (tenant_id, definition_id, status, version_no DESC),
  KEY idx_wf_defver_key (tenant_id, process_key, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='流程定义不可变版本表';

-- 4. 模板市场表（自带完整流程 DSL + 配套表单 Schema，支持双视图预览与一键克隆）
CREATE TABLE wf_template (
  template_id       VARCHAR(64)     NOT NULL COMMENT '模板ID',
  tenant_id         BIGINT          NOT NULL DEFAULT 100000 COMMENT '租户ID',
  category_id       BIGINT          DEFAULT NULL COMMENT '所属分类ID',
  name              VARCHAR(120)    NOT NULL COMMENT '模板名称',
  description       VARCHAR(1000)   DEFAULT NULL COMMENT '适用场景与说明',
  icon              VARCHAR(64)     DEFAULT 'sparkles' COMMENT '图标标识',
  tags_json         JSON            DEFAULT NULL COMMENT '场景标签数组JSON',
  graph_json        LONGTEXT        NOT NULL COMMENT '标准 WorkflowGraphDSL v2 JSON',
  form_schema_json  LONGTEXT        DEFAULT NULL COMMENT '配套 FormSchemaDSL v2 JSON',
  is_system         TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '是否官方内置模板(0否 1是)',
  usage_count       INT             NOT NULL DEFAULT 0 COMMENT '累计安装使用次数',
  status            VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE' COMMENT '状态(ACTIVE/DISABLED)',
  lock_version      INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  create_by         VARCHAR(64)     DEFAULT '' COMMENT '创建人',
  create_time       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by         VARCHAR(64)     DEFAULT '' COMMENT '更新人',
  update_time       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (template_id),
  KEY idx_wf_tpl_cat_status (tenant_id, category_id, status, usage_count DESC),
  KEY idx_wf_tpl_system (is_system, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='流程模板市场表';

-- 5. 在途实例热迁移记录表
CREATE TABLE wf_hot_migration_log (
  id                BIGINT          NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  tenant_id         BIGINT          NOT NULL DEFAULT 100000 COMMENT '租户ID',
  definition_id     VARCHAR(64)     NOT NULL COMMENT '流程定义ID',
  process_key       VARCHAR(64)     NOT NULL COMMENT '流程Key',
  from_version_no   INT             NOT NULL COMMENT '源版本号',
  to_version_no     INT             NOT NULL COMMENT '目标版本号',
  migration_mode    VARCHAR(32)     NOT NULL COMMENT '迁移模式(COMPATIBLE/FORCE_REMAP/RESTART)',
  total_count       INT             NOT NULL DEFAULT 0 COMMENT '受影响在途实例总数',
  migrated_count    INT             NOT NULL DEFAULT 0 COMMENT '迁移成功数',
  skipped_count     INT             NOT NULL DEFAULT 0 COMMENT '跳过数',
  failed_count      INT             NOT NULL DEFAULT 0 COMMENT '失败数',
  detail_json       LONGTEXT        DEFAULT NULL COMMENT '逐实例迁移明细JSON',
  executed_by       BIGINT          DEFAULT NULL COMMENT '执行人ID',
  executed_by_name  VARCHAR(100)    DEFAULT NULL COMMENT '执行人姓名',
  executed_at       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '执行时间',
  PRIMARY KEY (id),
  KEY idx_wf_hotmig_def (tenant_id, definition_id, executed_at DESC)
) ENGINE=InnoDB AUTO_INCREMENT=100 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='运行中实例热迁移日志表';

-- =========================================================
-- 域二：低代码表单、权限、草稿与原子流水号（5 张表）
-- =========================================================

-- 6. 低代码表单逻辑主档表
CREATE TABLE wf_form (
  form_id               VARCHAR(64)   NOT NULL COMMENT '表单ID',
  tenant_id             BIGINT        NOT NULL DEFAULT 100000 COMMENT '租户ID',
  form_key              VARCHAR(64)   NOT NULL COMMENT '表单唯一Key',
  form_name             VARCHAR(100)  NOT NULL COMMENT '表单名称',
  category_id           BIGINT        DEFAULT NULL COMMENT '所属分类ID',
  description           VARCHAR(500)  DEFAULT NULL COMMENT '表单说明',
  latest_version_no     INT           NOT NULL DEFAULT 1 COMMENT '最新版本号',
  published_version_no  INT           DEFAULT NULL COMMENT '当前已发布版本号',
  status                VARCHAR(20)   NOT NULL DEFAULT 'PUBLISHED' COMMENT '状态(DRAFT/PUBLISHED/DISABLED)',
  lock_version          INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  deleted               TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '逻辑删除(0否 1是)',
  create_by             VARCHAR(64)   DEFAULT '' COMMENT '创建人',
  create_time           DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by             VARCHAR(64)   DEFAULT '' COMMENT '更新人',
  update_time           DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (form_id),
  UNIQUE KEY uk_wf_form_tenant_key (tenant_id, form_key),
  KEY idx_wf_form_status (tenant_id, status, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='低代码表单逻辑主档表';

-- 7. 不可变低代码表单版本表
CREATE TABLE wf_form_version (
  form_version_id       VARCHAR(64)   NOT NULL COMMENT '表单版本ID',
  tenant_id             BIGINT        NOT NULL DEFAULT 100000 COMMENT '租户ID',
  form_id               VARCHAR(64)   NOT NULL COMMENT '表单主档ID',
  form_key              VARCHAR(64)   NOT NULL COMMENT '表单Key快照',
  version_no            INT           NOT NULL COMMENT '递增版本号',
  schema_json           LONGTEXT      NOT NULL COMMENT '标准 FormSchemaDSL v2 JSON(42类控件+联动+跨字段校验)',
  schema_digest         CHAR(64)      NOT NULL COMMENT 'SHA-256 Schema校验摘要',
  change_log            VARCHAR(500)  DEFAULT NULL COMMENT '变更说明',
  is_rollback           TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '是否回滚生成',
  rollback_from_ver     INT           DEFAULT NULL COMMENT '回滚源版本号',
  create_by             VARCHAR(64)   DEFAULT '' COMMENT '创建人',
  create_time           DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (form_version_id),
  UNIQUE KEY uk_wf_formver_num (tenant_id, form_id, version_no),
  KEY idx_wf_formver_form (tenant_id, form_id, version_no DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='低代码表单不可变版本表';

-- 8. 节点级表单字段权限矩阵（强绑定不可变流程版本，历史单据权限永不漂移）
CREATE TABLE wf_node_field_permission (
  id                    BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  tenant_id             BIGINT        NOT NULL DEFAULT 100000 COMMENT '租户ID',
  definition_version_id VARCHAR(64)   NOT NULL COMMENT '绑定流程定义版本ID',
  node_key              VARCHAR(64)   NOT NULL COMMENT '节点Key(__START__表示发起环节)',
  field_id              VARCHAR(128)  NOT NULL COMMENT '字段ID(子表列格式: subTableId.columnId)',
  visible_flag          TINYINT(1)    NOT NULL DEFAULT 1 COMMENT '是否可见(0隐藏 1可见)',
  editable_flag         TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '是否可编辑(0只读 1可编辑)',
  required_flag         TINYINT(1)    DEFAULT NULL COMMENT '是否必填(NULL继承表单定义)',
  mask_rule             VARCHAR(32)   NOT NULL DEFAULT 'NONE' COMMENT '脱敏规则(NONE/PHONE/ID_CARD/BANK_CARD/AMOUNT)',
  create_time           DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time           DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_wf_nfp_ver_node_field (tenant_id, definition_version_id, node_key, field_id),
  KEY idx_wf_nfp_ver_node (tenant_id, definition_version_id, node_key)
) ENGINE=InnoDB AUTO_INCREMENT=100 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='节点级表单字段权限与脱敏表';

-- 9. 发起草稿箱（30天自动过期）
CREATE TABLE wf_launch_draft (
  draft_id              VARCHAR(64)   NOT NULL COMMENT '草稿ID',
  tenant_id             BIGINT        NOT NULL DEFAULT 100000 COMMENT '租户ID',
  definition_id         VARCHAR(64)   NOT NULL COMMENT '流程定义主档ID',
  definition_version_id VARCHAR(64)   NOT NULL COMMENT '草稿对应版本ID',
  user_id               BIGINT        NOT NULL COMMENT '草稿所属用户ID',
  title                 VARCHAR(255)  DEFAULT NULL COMMENT '申请标题',
  form_data_json        LONGTEXT      DEFAULT NULL COMMENT '表单填报JSON',
  node_assignees_json   JSON          DEFAULT NULL COMMENT '发起人自选审批人JSON',
  snapshot_digest       CHAR(64)      NOT NULL COMMENT '流程与表单版本摘要',
  lock_version          INT           NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',
  last_saved_at         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '最近保存时间',
  expire_at             DATETIME      NOT NULL COMMENT '过期时间(保存后30天)',
  create_time           DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time           DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (draft_id),
  UNIQUE KEY uk_wf_draft_user_def (tenant_id, user_id, definition_id),
  KEY idx_wf_draft_user_time (tenant_id, user_id, last_saved_at DESC),
  KEY idx_wf_draft_expire (expire_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='流程发起草稿箱表';

-- 10. 低代码表单与流程原子流水号发号表（支撑 serial-no 控件按日/月/年归零发号）
CREATE TABLE wf_sequence (
  id                    BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  tenant_id             BIGINT        NOT NULL DEFAULT 100000 COMMENT '租户ID',
  seq_key               VARCHAR(128)  NOT NULL COMMENT '序列标识(如 form:bx_claim:applyNo)',
  period_key            VARCHAR(20)   NOT NULL COMMENT '周期键(YYYYMMDD/YYYYMM/YYYY/ALL)',
  current_val           BIGINT        NOT NULL DEFAULT 0 COMMENT '当前已发放序号',
  lock_version          INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  update_time           DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_wf_seq_key_period (tenant_id, seq_key, period_key)
) ENGINE=InnoDB AUTO_INCREMENT=100 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='低代码表单原子流水号发号表';

-- =========================================================
-- 域三：流程实例、节点执行、任务、动作轨迹、会签、抄送与单据关联（9 张表）
-- =========================================================

-- 11. 流程运行实例主表（三份 JSON 正交隔离，内置监控汇总字段，消灭监控双写表）
CREATE TABLE wf_instance (
  instance_id           VARCHAR(64)   NOT NULL COMMENT '流程实例ID',
  tenant_id             BIGINT        NOT NULL DEFAULT 100000 COMMENT '租户ID',
  definition_id         VARCHAR(64)   NOT NULL COMMENT '流程定义主档ID',
  definition_version_id VARCHAR(64)   NOT NULL COMMENT '锁定流程定义版本ID',
  process_key           VARCHAR(64)   NOT NULL COMMENT '流程Key',
  process_name          VARCHAR(100)  NOT NULL COMMENT '流程名称快照',
  form_id               VARCHAR(64)   DEFAULT NULL COMMENT '绑定表单ID',
  form_version_no       INT           DEFAULT NULL COMMENT '锁定表单版本号',
  process_no            VARCHAR(64)   NOT NULL COMMENT '流程流水编号',
  title                 VARCHAR(255)  NOT NULL COMMENT '申请标题',
  business_type         VARCHAR(64)   DEFAULT NULL COMMENT '标准业务类型编码',
  business_id           BIGINT        DEFAULT NULL COMMENT '业务主键ID',
  business_no           VARCHAR(100)  DEFAULT NULL COMMENT '业务单据号',
  business_key          VARCHAR(128)  NOT NULL COMMENT '业务唯一幂等键',
  callback_stream_key   VARCHAR(128)  DEFAULT NULL COMMENT '业务回调Redis Stream键名',
  priority              VARCHAR(20)   NOT NULL DEFAULT 'NORMAL' COMMENT '优先级(LOW/NORMAL/HIGH/URGENT)',
  status                VARCHAR(24)   NOT NULL DEFAULT 'RUNNING' COMMENT '10态实例状态(RUNNING/PAUSED/PASSED/AUTO_PASSED/REJECTED/WITHDRAWN/TERMINATED/INVALIDATED/CANCELLED/FAILED)',
  current_node_keys     VARCHAR(500)  DEFAULT NULL COMMENT '当前活跃节点Key(逗号分隔)',
  current_node_names    VARCHAR(500)  DEFAULT NULL COMMENT '当前活跃节点名(逗号分隔)',
  start_user_id         BIGINT        NOT NULL COMMENT '发起人用户ID',
  start_user_name       VARCHAR(100)  DEFAULT NULL COMMENT '发起人姓名',
  start_dept_id         BIGINT        DEFAULT NULL COMMENT '发起人部门ID',
  starter_left          TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '发起人是否已离职(0否 1是)',
  form_data_json        JSON          DEFAULT NULL COMMENT '用户填报表单数据JSON(可受节点权限更新)',
  business_vars_json    JSON          DEFAULT NULL COMMENT '业务方传入不可变变量与回调上下文JSON',
  engine_state_json     JSON          DEFAULT NULL COMMENT '引擎运行时控制上下文(等待状态/退回直返锚点等)',
  governance_json       JSON          DEFAULT NULL COMMENT '声明式参与人治理契约(回避人/冻结审批人/摘要)',
  parent_instance_id    VARCHAR(64)   DEFAULT NULL COMMENT '父流程实例ID',
  parent_node_key       VARCHAR(64)   DEFAULT NULL COMMENT '父流程节点Key',
  start_time            DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发起时间',
  end_time              DATETIME      DEFAULT NULL COMMENT '终结时间',
  duration_ms           BIGINT        DEFAULT NULL COMMENT '总耗时毫秒数',
  node_count            INT           NOT NULL DEFAULT 0 COMMENT '累计执行节点数',
  task_count            INT           NOT NULL DEFAULT 0 COMMENT '累计生成任务数',
  lock_version          INT           NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',
  deleted               TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '逻辑删除(0否 1是)',
  create_time           DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time           DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (instance_id),
  UNIQUE KEY uk_wf_inst_tenant_bizkey (tenant_id, business_key),
  UNIQUE KEY uk_wf_inst_tenant_procno (tenant_id, process_no),
  KEY idx_wf_inst_starter (tenant_id, start_user_id, status, start_time DESC),
  KEY idx_wf_inst_def_status (tenant_id, process_key, status, start_time DESC),
  KEY idx_wf_inst_form (tenant_id, form_id, status, start_time DESC),
  KEY idx_wf_inst_biz (tenant_id, business_type, business_id),
  KEY idx_wf_inst_parent (tenant_id, parent_instance_id),
  KEY idx_wf_inst_status_time (tenant_id, status, start_time DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='流程运行实例主表';

-- 12. 节点执行流水表（合并原 wf_node_record 与 wf_node_monitor，消灭双写）
CREATE TABLE wf_node_execution (
  execution_id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '执行流水ID',
  tenant_id             BIGINT        NOT NULL DEFAULT 100000 COMMENT '租户ID',
  instance_id           VARCHAR(64)   NOT NULL COMMENT '流程实例ID',
  process_key           VARCHAR(64)   DEFAULT NULL COMMENT '流程Key',
  node_key              VARCHAR(64)   NOT NULL COMMENT '节点Key',
  node_name             VARCHAR(128)  DEFAULT NULL COMMENT '节点名称',
  node_type             VARCHAR(32)   NOT NULL COMMENT '13类正交节点类型',
  attempt_no            INT           NOT NULL DEFAULT 1 COMMENT '节点进入次数(支持退回重入)',
  status                VARCHAR(20)   NOT NULL DEFAULT 'RUNNING' COMMENT '状态(RUNNING/COMPLETED/FAILED/SKIPPED/CANCELLED)',
  executor_id           BIGINT        DEFAULT NULL COMMENT '执行人ID',
  executor_name         VARCHAR(100)  DEFAULT NULL COMMENT '执行人姓名',
  start_time            DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '进入时间',
  end_time              DATETIME      DEFAULT NULL COMMENT '完成时间',
  duration_ms           BIGINT        DEFAULT NULL COMMENT '耗时毫秒数',
  retry_count           INT           NOT NULL DEFAULT 0 COMMENT '重试次数',
  error_message         TEXT          DEFAULT NULL COMMENT '错误信息',
  meta_json             JSON          DEFAULT NULL COMMENT '扩展元数据(条件命中/外调回执等)',
  lock_version          INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (execution_id),
  KEY idx_wf_nodeexec_inst (tenant_id, instance_id, start_time),
  KEY idx_wf_nodeexec_node (tenant_id, instance_id, node_key, status),
  KEY idx_wf_nodeexec_stat (tenant_id, process_key, node_key, start_time)
) ENGINE=InnoDB AUTO_INCREMENT=100 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='流程节点执行流水表';

-- 13. 任务主表（含审批/经办/会签/加签/征询，内联 read_at 与耗时统计，消灭 wf_task_monitor/wf_task_read）
CREATE TABLE wf_task (
  task_id                 VARCHAR(64)   NOT NULL COMMENT '任务ID',
  tenant_id               BIGINT        NOT NULL DEFAULT 100000 COMMENT '租户ID',
  instance_id             VARCHAR(64)   NOT NULL COMMENT '流程实例ID',
  node_execution_id       BIGINT        DEFAULT NULL COMMENT '关联节点执行流水ID',
  node_key                VARCHAR(64)   NOT NULL COMMENT '节点Key',
  node_name               VARCHAR(128)  NOT NULL COMMENT '节点名称',
  task_kind               VARCHAR(24)   NOT NULL DEFAULT 'NORMAL' COMMENT '任务形态(NORMAL/HANDLING/COUNTERSIGN/ADD_SIGN/CONSULT)',
  sign_mode               VARCHAR(24)   DEFAULT NULL COMMENT '签核方式(SINGLE/ANY/ALL/PERCENT/SEQUENTIAL/WEIGHT)',
  parent_task_id          VARCHAR(64)   DEFAULT NULL COMMENT '父任务ID(加签/征询源任务)',
  countersign_group_id    VARCHAR(64)   DEFAULT NULL COMMENT '会签组ID',
  assignee_id             BIGINT        DEFAULT NULL COMMENT '当前办理人ID',
  assignee_name           VARCHAR(100)  DEFAULT NULL COMMENT '当前办理人姓名',
  proxy_user_id           BIGINT        DEFAULT NULL COMMENT '代理人ID',
  proxy_user_name         VARCHAR(100)  DEFAULT NULL COMMENT '代理人姓名',
  agent_rule_id           VARCHAR(64)   DEFAULT NULL COMMENT '关联代理规则ID',
  disabled_from_user_id   BIGINT        DEFAULT NULL COMMENT '停用账号释放前原办理人ID',
  disabled_release_ver    INT           DEFAULT NULL COMMENT '停用释放版本号',
  status                  VARCHAR(20)   NOT NULL DEFAULT 'TODO' COMMENT '任务状态(TODO/COMPLETED/REJECTED/TRANSFERRED/CANCELLED/SUSPENDED)',
  priority                VARCHAR(20)   NOT NULL DEFAULT 'NORMAL' COMMENT '优先级',
  read_at                 DATETIME      DEFAULT NULL COMMENT '办理人首次阅读时间',
  create_time             DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '任务创建时间',
  claim_time              DATETIME      DEFAULT NULL COMMENT '认领时间',
  complete_time           DATETIME      DEFAULT NULL COMMENT '完成时间',
  wait_ms                 BIGINT        DEFAULT NULL COMMENT '等待耗时毫秒数',
  handle_ms               BIGINT        DEFAULT NULL COMMENT '实际处理耗时毫秒数',
  due_time                DATETIME      DEFAULT NULL COMMENT 'SLA截止时间(支持工作日历)',
  next_check_time         DATETIME      DEFAULT NULL COMMENT '下次SLA巡检时间',
  sla_level               TINYINT       NOT NULL DEFAULT 0 COMMENT '当前SLA升级级别(0正常/1/2/3)',
  is_timeout              TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '是否已超时(0否 1是)',
  execution_context_json  JSON          DEFAULT NULL COMMENT '服务端执行上下文(禁止客户端写入)',
  lock_version            INT           NOT NULL DEFAULT 1 COMMENT '乐观锁版本号',
  PRIMARY KEY (task_id),
  KEY idx_wf_task_todo (tenant_id, assignee_id, status, create_time DESC),
  KEY idx_wf_task_proxy (tenant_id, proxy_user_id, status, create_time DESC),
  KEY idx_wf_task_inst (tenant_id, instance_id, status),
  KEY idx_wf_task_sla (tenant_id, status, next_check_time, due_time),
  KEY idx_wf_task_parent (tenant_id, parent_task_id),
  KEY idx_wf_task_cs (tenant_id, countersign_group_id),
  KEY idx_wf_task_disabled (tenant_id, disabled_from_user_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='流程审批与经办任务主表';

-- 14. 不可变任务动作与审批轨迹表（统一承载历史/加签/委派/催办/评论/手写签名/二次核验）
CREATE TABLE wf_task_action_log (
  action_id               VARCHAR(64)   NOT NULL COMMENT '动作流水ID',
  tenant_id               BIGINT        NOT NULL DEFAULT 100000 COMMENT '租户ID',
  instance_id             VARCHAR(64)   NOT NULL COMMENT '流程实例ID',
  task_id                 VARCHAR(64)   DEFAULT NULL COMMENT '任务ID(实例级动作可空)',
  node_key                VARCHAR(64)   DEFAULT NULL COMMENT '节点Key',
  node_name               VARCHAR(128)  DEFAULT NULL COMMENT '节点名称',
  action_type             VARCHAR(32)   NOT NULL COMMENT '动作枚举(SUBMIT/APPROVE/COMPLETE_HANDLING/REJECT/REJECT_JUMP/TRANSFER/CONSULT/CONSULT_RETURN/ADD_SIGN/REMOVE_SIGN/WITHDRAW/TERMINATE/PAUSE/RESUME/URGE/SYSTEM_REMIND/COMMENT/AUTO_PASS/AUTO_REJECT/AUTO_SKIP/ESCALATE_REASSIGN)',
  operator_id             BIGINT        DEFAULT NULL COMMENT '实际操作人ID(系统自动可空)',
  operator_name           VARCHAR(100)  DEFAULT NULL COMMENT '实际操作人姓名',
  on_behalf_of_user_id    BIGINT        DEFAULT NULL COMMENT '代理操作归属原处理人ID',
  on_behalf_of_user_name  VARCHAR(100)  DEFAULT NULL COMMENT '被代理人姓名快照',
  target_user_ids_json    JSON          DEFAULT NULL COMMENT '关联目标人ID列表(转办/加签/减签/@评论)',
  comment                 VARCHAR(1000) DEFAULT NULL COMMENT '审批意见/评论/操作说明',
  signature_file_id       VARCHAR(64)   DEFAULT NULL COMMENT '高敏节点手写电子签名文件ID(关联sys_file)',
  verified_mode           VARCHAR(20)   NOT NULL DEFAULT 'NONE' COMMENT '二次核验方式(NONE/PASSWORD/SMS_OTP/TOTP)',
  form_delta_json         JSON          DEFAULT NULL COMMENT '本次办理修改的表单字段增量JSON',
  duration_ms             BIGINT        DEFAULT NULL COMMENT '本步处理耗时毫秒数',
  last_urge_action_id     VARCHAR(64)   DEFAULT NULL COMMENT '完成前最近一次催办动作ID(用于核算催办提速)',
  source_channel          VARCHAR(20)   NOT NULL DEFAULT 'WEB' COMMENT '来源渠道(WEB/MOBILE/IM/SYSTEM)',
  source_dedup_key        VARCHAR(160)  DEFAULT NULL COMMENT '幂等去重键(系统提醒与IM回调防重)',
  create_time             DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  PRIMARY KEY (action_id),
  UNIQUE KEY uk_wf_act_dedup (tenant_id, source_dedup_key),
  KEY idx_wf_act_inst_time (tenant_id, instance_id, create_time),
  KEY idx_wf_act_op_time (tenant_id, operator_id, create_time DESC),
  KEY idx_wf_act_task_type (tenant_id, task_id, action_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='不可变审批轨迹与任务动作流水表';

-- 15. 任务候选人与发起人自选审批人表
CREATE TABLE wf_task_candidate (
  candidate_id          VARCHAR(64)   NOT NULL COMMENT '候选记录ID',
  tenant_id             BIGINT        NOT NULL DEFAULT 100000 COMMENT '租户ID',
  instance_id           VARCHAR(64)   NOT NULL COMMENT '流程实例ID',
  task_id               VARCHAR(64)   DEFAULT NULL COMMENT '关联任务ID(发起预选可空)',
  node_key              VARCHAR(64)   NOT NULL COMMENT '节点Key',
  source                VARCHAR(24)   NOT NULL DEFAULT 'NODE_CONFIG' COMMENT '来源(NODE_CONFIG/INITIATOR_SELECTED/ADD_SIGN)',
  user_id               BIGINT        NOT NULL COMMENT '候选用户ID',
  user_name             VARCHAR(100)  DEFAULT NULL COMMENT '候选用户姓名',
  status                VARCHAR(20)   NOT NULL DEFAULT 'PENDING' COMMENT '状态(PENDING/CLAIMED/CANCELLED)',
  claim_time            DATETIME      DEFAULT NULL COMMENT '认领时间',
  lock_version          INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  create_time           DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (candidate_id),
  KEY idx_wf_cand_user (tenant_id, user_id, status),
  KEY idx_wf_cand_inst_node (tenant_id, instance_id, node_key, source),
  KEY idx_wf_cand_task (tenant_id, task_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='任务候选人与发起自选审批人表';

-- 16. 会签/票签权重分组主表
CREATE TABLE wf_countersign_group (
  group_id              VARCHAR(64)     NOT NULL COMMENT '会签分组ID',
  tenant_id             BIGINT          NOT NULL DEFAULT 100000 COMMENT '租户ID',
  instance_id           VARCHAR(64)     NOT NULL COMMENT '流程实例ID',
  node_key              VARCHAR(64)     NOT NULL COMMENT '节点Key',
  node_name             VARCHAR(128)    DEFAULT NULL COMMENT '节点名称',
  sign_mode             VARCHAR(24)     NOT NULL COMMENT '签核模式(ALL/ANY/PERCENT/SEQUENTIAL/WEIGHT)',
  pass_percent          INT             DEFAULT NULL COMMENT '比例签通过阈值(1~100)',
  total_count           INT             NOT NULL DEFAULT 0 COMMENT '参与总人数',
  voted_count           INT             NOT NULL DEFAULT 0 COMMENT '已表决人数',
  approve_count         INT             NOT NULL DEFAULT 0 COMMENT '同意人数',
  reject_count          INT             NOT NULL DEFAULT 0 COMMENT '驳回人数',
  total_weight          DECIMAL(10,2)   DEFAULT NULL COMMENT '总票权权重',
  approve_weight        DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '累计同意权重',
  reject_weight         DECIMAL(10,2)   NOT NULL DEFAULT 0.00 COMMENT '累计反对权重',
  pass_weight           DECIMAL(10,2)   DEFAULT NULL COMMENT '通过所需权重阈值',
  assignee_order_json   JSON            DEFAULT NULL COMMENT '顺序签人员顺序数组JSON',
  current_index         INT             DEFAULT NULL COMMENT '顺序签当前索引',
  status                VARCHAR(20)     NOT NULL DEFAULT 'VOTING' COMMENT '状态(VOTING/PASSED/REJECTED/CANCELLED)',
  complete_time         DATETIME        DEFAULT NULL COMMENT '完结时间',
  lock_version          INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  create_time           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (group_id),
  KEY idx_wf_cs_inst (tenant_id, instance_id, node_key, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='会签与权重票签分组表';

-- 17. 会签投票与票权快照表
CREATE TABLE wf_countersign_vote (
  vote_id               VARCHAR(64)     NOT NULL COMMENT '投票ID',
  tenant_id             BIGINT          NOT NULL DEFAULT 100000 COMMENT '租户ID',
  group_id              VARCHAR(64)     NOT NULL COMMENT '会签分组ID',
  task_id               VARCHAR(64)     DEFAULT NULL COMMENT '关联任务ID',
  voter_id              BIGINT          NOT NULL COMMENT '投票人ID',
  voter_name            VARCHAR(100)    DEFAULT NULL COMMENT '投票人姓名',
  vote_result           VARCHAR(20)     NOT NULL DEFAULT 'PENDING' COMMENT '结果(PENDING/APPROVE/REJECT/REMOVED/AUTO_PASS/AUTO_REJECT)',
  vote_weight           DECIMAL(8,2)    NOT NULL DEFAULT 1.00 COMMENT '成员投票权重',
  comment               VARCHAR(1000)   DEFAULT NULL COMMENT '表决意见',
  vote_time             DATETIME        DEFAULT NULL COMMENT '表决时间',
  PRIMARY KEY (vote_id),
  UNIQUE KEY uk_wf_csvote_group_voter (group_id, voter_id),
  KEY idx_wf_csvote_voter (tenant_id, voter_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='会签投票与票权明细表';

-- 18. 流程抄送表（不冗余存 form_data，读取时统一走服务端权限裁剪）
CREATE TABLE wf_copy_record (
  copy_id               BIGINT          NOT NULL AUTO_INCREMENT COMMENT '抄送ID',
  tenant_id             BIGINT          NOT NULL DEFAULT 100000 COMMENT '租户ID',
  instance_id           VARCHAR(64)     NOT NULL COMMENT '流程实例ID',
  process_key           VARCHAR(64)     NOT NULL COMMENT '流程Key',
  title                 VARCHAR(255)    DEFAULT NULL COMMENT '流程标题快照',
  node_key              VARCHAR(64)     NOT NULL COMMENT '抄送节点Key',
  node_name             VARCHAR(128)    DEFAULT NULL COMMENT '抄送节点名',
  start_user_id         BIGINT          DEFAULT NULL COMMENT '发起人ID',
  start_user_name       VARCHAR(100)    DEFAULT NULL COMMENT '发起人姓名',
  user_id               BIGINT          NOT NULL COMMENT '被抄送人ID',
  is_read               TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '是否已读(0未读 1已读)',
  read_time             DATETIME        DEFAULT NULL COMMENT '阅读时间',
  create_time           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '抄送时间',
  PRIMARY KEY (copy_id),
  UNIQUE KEY uk_wf_copy_inst_node_user (tenant_id, instance_id, node_key, user_id),
  KEY idx_wf_copy_user (tenant_id, user_id, is_read, create_time DESC),
  KEY idx_wf_copy_inst (tenant_id, instance_id)
) ENGINE=InnoDB AUTO_INCREMENT=100 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='流程抄送知会记录表';

-- 19. 关联已有审批单与防重独占引用表（支撑 linked-process 控件防重复报销/双向穿透）
CREATE TABLE wf_instance_link (
  id                    BIGINT          NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  tenant_id             BIGINT          NOT NULL DEFAULT 100000 COMMENT '租户ID',
  source_instance_id    VARCHAR(64)     NOT NULL COMMENT '当前单据实例ID(如报销单)',
  source_process_key    VARCHAR(64)     NOT NULL COMMENT '当前流程Key',
  source_field_id       VARCHAR(100)    NOT NULL COMMENT '表单关联控件字段ID',
  target_instance_id    VARCHAR(64)     NOT NULL COMMENT '被关联前置单据实例ID(如出差单)',
  target_process_key    VARCHAR(64)     NOT NULL COMMENT '被关联前置流程Key',
  exclusive_lock_flag   TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '是否开启独占防重(0否 1是)',
  exclusive_lock_key    VARCHAR(160)    DEFAULT NULL COMMENT '独占约束键(生效态填 targetInstanceId:sourceProcessKey, 释放态置NULL)',
  status                VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE' COMMENT '状态(ACTIVE/RELEASED)',
  create_time           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '建立时间',
  update_time           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_wf_link_src_target (tenant_id, source_instance_id, source_field_id, target_instance_id),
  UNIQUE KEY uk_wf_link_exclusive (tenant_id, exclusive_lock_key),
  KEY idx_wf_link_target (tenant_id, target_instance_id, status)
) ENGINE=InnoDB AUTO_INCREMENT=100 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='流程关联单据与独占防重引用表';

-- =========================================================
-- 域四：网关并行/包容汇聚与个人审批代理（3 张表）
-- =========================================================

-- 20. 并行/包容网关分流激活轮次表
CREATE TABLE wf_gateway_activation (
  activation_id           VARCHAR(64)   NOT NULL COMMENT '网关本轮激活ID',
  tenant_id               BIGINT        NOT NULL DEFAULT 100000 COMMENT '租户ID',
  instance_id             VARCHAR(64)   NOT NULL COMMENT '流程实例ID',
  gateway_id              VARCHAR(64)   NOT NULL COMMENT '分流网关节点Key',
  join_node_key           VARCHAR(64)   NOT NULL COMMENT '对应汇聚节点Key',
  join_type               VARCHAR(20)   NOT NULL COMMENT '类型(PARALLEL/INCLUSIVE)',
  activated_branches_json JSON          NOT NULL COMMENT '本轮激活出口边ID集合',
  expected_count          INT           NOT NULL COMMENT '本轮应到达分支数',
  parent_context_json     JSON          DEFAULT NULL COMMENT '父层上下文快照',
  status                  VARCHAR(20)   NOT NULL DEFAULT 'WAITING' COMMENT '状态(WAITING/RELEASED/CANCELLED)',
  released_at             DATETIME      DEFAULT NULL COMMENT '汇聚放行时间',
  lock_version            INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  create_time             DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time             DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (activation_id),
  KEY idx_wf_gw_inst (tenant_id, instance_id, status),
  KEY idx_wf_gw_gateway (tenant_id, instance_id, gateway_id),
  CONSTRAINT chk_wf_gw_expected CHECK (expected_count > 0),
  CONSTRAINT chk_wf_gw_type CHECK (join_type IN ('PARALLEL', 'INCLUSIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='网关分流激活与汇聚控制表';

-- 21. 网关分支到达防重记录表
CREATE TABLE wf_gateway_branch_arrival (
  id                    BIGINT          NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  tenant_id             BIGINT          NOT NULL DEFAULT 100000 COMMENT '租户ID',
  instance_id           VARCHAR(64)     NOT NULL COMMENT '流程实例ID',
  gateway_id            VARCHAR(64)     NOT NULL COMMENT '分流网关节点Key',
  activation_id         VARCHAR(64)     NOT NULL COMMENT '所属激活轮次ID',
  branch_key            VARCHAR(64)     NOT NULL COMMENT '到达出口边ID',
  arrived_at            DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '到达时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_wf_gwarr_act_branch (tenant_id, activation_id, branch_key),
  KEY idx_wf_gwarr_inst (tenant_id, instance_id, gateway_id)
) ENGINE=InnoDB AUTO_INCREMENT=100 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='网关分支到达防重记录表';

-- 22. 个人审批代理与协办规则表
CREATE TABLE wf_agent_rule (
  rule_id               VARCHAR(64)     NOT NULL COMMENT '代理规则ID',
  tenant_id             BIGINT          NOT NULL DEFAULT 100000 COMMENT '租户ID',
  principal_user_id     BIGINT          NOT NULL COMMENT '被代理人用户ID',
  principal_user_name   VARCHAR(100)    DEFAULT NULL COMMENT '被代理人姓名',
  agent_user_id         BIGINT          NOT NULL COMMENT '代理人用户ID',
  agent_user_name       VARCHAR(100)    DEFAULT NULL COMMENT '代理人姓名',
  agent_mode            VARCHAR(20)     NOT NULL DEFAULT 'AGENT' COMMENT '模式(AGENT全权代理/AGENT_ASSIST协办意见)',
  definition_ids_json   JSON            DEFAULT NULL COMMENT '适用流程定义ID列表(空数组代表全部流程)',
  start_time            DATETIME        NOT NULL COMMENT '生效开始时间(含)',
  end_time              DATETIME        NOT NULL COMMENT '生效结束时间(不含)',
  reason                VARCHAR(500)    DEFAULT NULL COMMENT '代理原因',
  status                VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE' COMMENT '状态(ACTIVE/DISABLED)',
  lock_version          INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  create_by             VARCHAR(64)     DEFAULT '' COMMENT '创建人',
  create_time           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by             VARCHAR(64)     DEFAULT '' COMMENT '更新人',
  update_time           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (rule_id),
  KEY idx_wf_agent_principal (tenant_id, principal_user_id, status, start_time, end_time),
  KEY idx_wf_agent_delegate (tenant_id, agent_user_id, status),
  CONSTRAINT chk_wf_agent_window CHECK (end_time > start_time),
  CONSTRAINT chk_wf_agent_mode CHECK (agent_mode IN ('AGENT', 'AGENT_ASSIST')),
  CONSTRAINT chk_wf_agent_distinct CHECK (principal_user_id <> agent_user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='个人审批代理与协办规则表';

-- =========================================================
-- 域五：SLA 升级链、统一告警中心、死信队列、真实分位监控与防篡改审计（5 张表）
-- =========================================================

-- 23. 多级 SLA 超时升级链配置表
CREATE TABLE wf_sla_escalation_rule (
  id                    BIGINT          NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  tenant_id             BIGINT          NOT NULL DEFAULT 100000 COMMENT '租户ID',
  business_module       VARCHAR(32)     NOT NULL COMMENT '业务域(OA/HR/CRM/AUTH/WORKFLOW)',
  level_no              INT             NOT NULL COMMENT '升级级别(1/2/3)',
  timeout_minutes       INT             NOT NULL COMMENT '超时触发分钟数',
  action_type           VARCHAR(32)     NOT NULL COMMENT '触发动作(NOTIFY/ESCALATE/REASSIGN)',
  action_target         VARCHAR(128)    NOT NULL COMMENT '目标(CURRENT_ASSIGNEE/DIRECT_LEADER/ROLE:xxx/USER:xxx)',
  enabled               TINYINT(1)      NOT NULL DEFAULT 1 COMMENT '是否启用(0停用 1启用)',
  create_time           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_wf_sla_mod_level (tenant_id, business_module, level_no),
  KEY idx_wf_sla_enabled (tenant_id, business_module, enabled)
) ENGINE=InnoDB AUTO_INCREMENT=100 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='工作流多级SLA超时升级规则表';

-- 24. 三合一统一告警中心表（SLA超时 + 引擎异常 + 跨服务业务对账，带根因诊断树 JSON）
CREATE TABLE wf_alert (
  alert_id              BIGINT          NOT NULL AUTO_INCREMENT COMMENT '告警ID',
  tenant_id             BIGINT          NOT NULL DEFAULT 100000 COMMENT '租户ID(运维排障可跨租户查询)',
  alert_category        VARCHAR(24)     NOT NULL COMMENT '大类(SLA_TIMEOUT/ENGINE_ANOMALY/BIZ_RECONCILE)',
  alert_code            VARCHAR(64)     NOT NULL COMMENT '细类编码(TASK_TIMEOUT/NO_ASSIGNEE/DEADLOCK/SCRIPT_ERROR/CALLBACK_FAILED/STATUS_DRIFT等)',
  severity              VARCHAR(16)     NOT NULL DEFAULT 'WARN' COMMENT '严重级(INFO/WARN/CRITICAL)',
  instance_id           VARCHAR(64)     DEFAULT NULL COMMENT '关联流程实例ID',
  task_id               VARCHAR(64)     DEFAULT NULL COMMENT '关联任务ID',
  process_key           VARCHAR(64)     DEFAULT NULL COMMENT '流程Key',
  process_name          VARCHAR(100)    DEFAULT NULL COMMENT '流程名称',
  node_key              VARCHAR(64)     DEFAULT NULL COMMENT '节点Key',
  node_name             VARCHAR(128)    DEFAULT NULL COMMENT '节点名称',
  business_module       VARCHAR(32)     DEFAULT NULL COMMENT '所属业务域',
  business_type         VARCHAR(64)     DEFAULT NULL COMMENT '业务类型编码',
  business_id           BIGINT          DEFAULT NULL COMMENT '业务主键ID',
  assignee_id           BIGINT          DEFAULT NULL COMMENT '当前责任/处理人ID',
  assignee_name         VARCHAR(100)    DEFAULT NULL COMMENT '当前责任/处理人姓名',
  level_no              INT             DEFAULT NULL COMMENT 'SLA超时升级级别',
  summary               VARCHAR(500)    NOT NULL COMMENT '告警摘要说明',
  diagnostic_json       JSON            DEFAULT NULL COMMENT '结构化根因诊断树与错误堆栈JSON',
  dedup_key             VARCHAR(160)    DEFAULT NULL COMMENT '去重键(防同轮重复刷告警)',
  resolved_flag         TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '是否已处置(0未处置 1已解决)',
  resolved_by           BIGINT          DEFAULT NULL COMMENT '处置人ID',
  resolved_by_name      VARCHAR(100)    DEFAULT NULL COMMENT '处置人姓名',
  resolve_action        VARCHAR(32)     DEFAULT NULL COMMENT '处置方式(URGE/ESCALATE/REASSIGN/RETRY/MANUAL_CLOSE)',
  resolve_note          VARCHAR(500)    DEFAULT NULL COMMENT '处置备注',
  alert_time            DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '告警触发时间',
  resolved_at           DATETIME        DEFAULT NULL COMMENT '解决时间',
  lock_version          INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (alert_id),
  UNIQUE KEY uk_wf_alert_dedup (tenant_id, dedup_key),
  KEY idx_wf_alert_cat_res (tenant_id, alert_category, resolved_flag, alert_time DESC),
  KEY idx_wf_alert_inst (instance_id),
  KEY idx_wf_alert_assignee (tenant_id, assignee_id, resolved_flag)
) ENGINE=InnoDB AUTO_INCREMENT=100 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='工作流统一告警与根因诊断表';

-- 25. 统一死信队列表（彻底修复旧表 UNIQUE(process_instance_id) 冲突，支持同实例多条失败共存）
CREATE TABLE wf_dead_letter (
  id                    BIGINT          NOT NULL AUTO_INCREMENT COMMENT '死信ID',
  tenant_id             BIGINT          NOT NULL DEFAULT 100000 COMMENT '租户ID',
  source_type           VARCHAR(24)     NOT NULL COMMENT '来源类型(BIZ_CALLBACK/HTTP_TRIGGER)',
  stream_key            VARCHAR(128)    NOT NULL COMMENT '目标Stream或触发URL标识',
  instance_id           VARCHAR(64)     DEFAULT NULL COMMENT '流程实例ID',
  node_key              VARCHAR(64)     DEFAULT NULL COMMENT '节点Key(HTTP触发器记录)',
  business_type         VARCHAR(64)     DEFAULT NULL COMMENT '业务类型编码',
  business_id           BIGINT          DEFAULT NULL COMMENT '业务主键ID',
  dedup_key             VARCHAR(128)    NOT NULL COMMENT '同实例内细分去重键(如 eventId 或 nodeKey:attempt)',
  payload_json          JSON            NOT NULL COMMENT '原始投递载荷JSON',
  retry_count           INT             NOT NULL DEFAULT 0 COMMENT '累计重试次数',
  last_error            TEXT            DEFAULT NULL COMMENT '最后一次失败原因',
  status                VARCHAR(20)     NOT NULL DEFAULT 'PENDING' COMMENT '状态(PENDING/REPLAYED/IGNORED)',
  lock_version          INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  create_time           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '入队时间',
  update_time           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_wf_dlq_composite (tenant_id, source_type, instance_id, dedup_key),
  KEY idx_wf_dlq_status (tenant_id, status, create_time DESC),
  KEY idx_wf_dlq_inst (instance_id)
) ENGINE=InnoDB AUTO_INCREMENT=100 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='回调与外调统一死信队列表';

-- 26. 真实小时级效能与 P50/P95 分位监控聚合表（杜绝前端伪造延迟曲线）
CREATE TABLE wf_metric_hourly (
  id                    BIGINT          NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  tenant_id             BIGINT          NOT NULL DEFAULT 100000 COMMENT '租户ID',
  bucket_hour           DATETIME        NOT NULL COMMENT '统计小时桶(整点)',
  process_key           VARCHAR(64)     NOT NULL COMMENT '流程Key(__ALL__表示租户全量汇总)',
  business_module       VARCHAR(32)     NOT NULL DEFAULT 'WORKFLOW' COMMENT '业务域',
  started_count         INT             NOT NULL DEFAULT 0 COMMENT '小时内发起数',
  completed_count       INT             NOT NULL DEFAULT 0 COMMENT '小时内通过完结数',
  rejected_count        INT             NOT NULL DEFAULT 0 COMMENT '小时内驳回数',
  withdrawn_count       INT             NOT NULL DEFAULT 0 COMMENT '小时内撤回/终止数',
  timeout_count         INT             NOT NULL DEFAULT 0 COMMENT '小时内超时触发数',
  anomaly_count         INT             NOT NULL DEFAULT 0 COMMENT '小时内异常告警数',
  avg_duration_ms       BIGINT          NOT NULL DEFAULT 0 COMMENT '真实平均办结耗时毫秒',
  p50_duration_ms       BIGINT          NOT NULL DEFAULT 0 COMMENT '真实P50中位耗时毫秒',
  p95_duration_ms       BIGINT          NOT NULL DEFAULT 0 COMMENT '真实P95长尾耗时毫秒',
  max_duration_ms       BIGINT          NOT NULL DEFAULT 0 COMMENT '最大耗时毫秒',
  node_metrics_json     JSON            DEFAULT NULL COMMENT '各节点计划SLA vs 实际均值快照JSON',
  update_time           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_wf_metric_hour (tenant_id, bucket_hour, process_key),
  KEY idx_wf_metric_range (tenant_id, process_key, bucket_hour DESC)
) ENGINE=InnoDB AUTO_INCREMENT=100 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='工作流真实小时级效能与分位统计表';

-- 27. 不可篡改工作流合规审计日志表（带数据库触发器保护）
CREATE TABLE wf_audit_log (
  audit_id              VARCHAR(64)     NOT NULL COMMENT '审计记录ID',
  tenant_id             BIGINT          NOT NULL DEFAULT 100000 COMMENT '租户ID',
  operation_type        VARCHAR(64)     NOT NULL COMMENT '操作类型',
  target_type           VARCHAR(64)     NOT NULL COMMENT '目标类型(DEFINITION/FORM/INSTANCE/TASK/DLQ/SLA)',
  target_id             VARCHAR(64)     NOT NULL COMMENT '目标ID',
  target_name           VARCHAR(200)    DEFAULT NULL COMMENT '目标名称',
  operator_id           VARCHAR(64)     NOT NULL COMMENT '操作人ID',
  operator_name         VARCHAR(100)    DEFAULT NULL COMMENT '操作人姓名',
  operation_reason      VARCHAR(500)    DEFAULT NULL COMMENT '操作原因',
  operation_details_json JSON           DEFAULT NULL COMMENT '操作变更详情JSON',
  operation_result      VARCHAR(20)     NOT NULL DEFAULT 'SUCCESS' COMMENT '结果(SUCCESS/FAILED)',
  error_message         TEXT            DEFAULT NULL COMMENT '失败信息',
  ip_address            VARCHAR(64)     DEFAULT NULL COMMENT '来源IP',
  create_time           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录时间',
  PRIMARY KEY (audit_id),
  KEY idx_wf_audit_target (tenant_id, target_type, target_id, create_time DESC),
  KEY idx_wf_audit_op (tenant_id, operator_id, create_time DESC),
  KEY idx_wf_audit_time (tenant_id, create_time DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='工作流不可篡改合规审计日志表';

DELIMITER $$

CREATE TRIGGER trg_wf_audit_log_no_delete
BEFORE DELETE ON wf_audit_log
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'ERR.AUDIT_IMMUTABLE: wf_audit_log delete is forbidden';
END$$

CREATE TRIGGER trg_wf_audit_log_no_update
BEFORE UPDATE ON wf_audit_log
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'ERR.AUDIT_IMMUTABLE: wf_audit_log update is forbidden';
END$$

DELIMITER ;

SET FOREIGN_KEY_CHECKS = 1;
