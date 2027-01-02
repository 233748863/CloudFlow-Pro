-- ============================================================================
-- 2027-01-02 第三阶段方向三：V2 深度功能（HR 三层 OKR、LMS 学习考试、CRM 结构化外勤签到）
-- 说明：幂等增量 DDL，支持重复执行且不破坏存量数据
-- ============================================================================

USE cloud_flow_db;

-- 1. HR 三层 OKR 目标表（公司 -> 部门 -> 个人对齐树）
CREATE TABLE IF NOT EXISTS hr_okr_objective (
    objective_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '目标主键',
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    cycle_name VARCHAR(32) NOT NULL COMMENT '周期(如2027-Q1)',
    level_type VARCHAR(16) NOT NULL COMMENT '层级(COMPANY公司/DEPT部门/PERSONAL个人)',
    parent_objective_id BIGINT NULL COMMENT '对齐的上级目标ID',
    owner_id BIGINT NOT NULL COMMENT '负责人用户/员工ID',
    owner_name VARCHAR(64) NOT NULL COMMENT '负责人姓名',
    dept_id BIGINT NULL COMMENT '归属部门ID',
    title VARCHAR(200) NOT NULL COMMENT '目标标题(Objective)',
    description VARCHAR(1000) NULL COMMENT '目标说明',
    progress_pct DECIMAL(5,2) NOT NULL DEFAULT 0.00 COMMENT '加权达成进度(0-100)',
    confidence_score INT NOT NULL DEFAULT 7 COMMENT '信心指数(1-10)',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态(ACTIVE正常/AT_RISK风险/COMPLETED已完成/ARCHIVED归档)',
    deleted TINYINT(1) NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0,
    create_by VARCHAR(64) NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (objective_id),
    KEY idx_hr_okr_cycle (tenant_id, cycle_name, level_type, deleted),
    KEY idx_hr_okr_parent (tenant_id, parent_objective_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HR三层OKR目标表';

-- 2. HR OKR 关键结果表（Key Results）
CREATE TABLE IF NOT EXISTS hr_okr_key_result (
    kr_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '关键结果主键',
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    objective_id BIGINT NOT NULL COMMENT '归属目标ID',
    title VARCHAR(200) NOT NULL COMMENT '关键结果描述',
    metric_unit VARCHAR(24) NOT NULL DEFAULT '%' COMMENT '度量单位(%/万元/个/天)',
    start_value DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '起始值',
    target_value DECIMAL(18,2) NOT NULL DEFAULT 100.00 COMMENT '目标值',
    current_value DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '当前值',
    weight_pct DECIMAL(5,2) NOT NULL DEFAULT 100.00 COMMENT '权重占比',
    progress_pct DECIMAL(5,2) NOT NULL DEFAULT 0.00 COMMENT '进度百分比(0-100)',
    owner_id BIGINT NULL COMMENT '责任人ID',
    owner_name VARCHAR(64) NULL COMMENT '责任人姓名',
    last_checkin_note VARCHAR(500) NULL COMMENT '最近进展复盘说明',
    last_checkin_time DATETIME NULL COMMENT '最近打卡时间',
    deleted TINYINT(1) NOT NULL DEFAULT 0,
    create_by VARCHAR(64) NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (kr_id),
    KEY idx_hr_kr_obj (tenant_id, objective_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HR OKR关键结果表';

-- 3. HR LMS 在线学习课程与题库表
CREATE TABLE IF NOT EXISTS hr_lms_course (
    course_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '课程主键',
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    course_code VARCHAR(40) NOT NULL COMMENT '课程编码',
    title VARCHAR(200) NOT NULL COMMENT '课程标题',
    category VARCHAR(40) NOT NULL DEFAULT 'GENERAL' COMMENT '分类(ONBOARDING/COMPLIANCE/SKILL/LEADERSHIP/GENERAL)',
    instructor VARCHAR(64) NULL COMMENT '讲师',
    duration_minutes INT NOT NULL DEFAULT 30 COMMENT '学时(分钟)',
    pass_score INT NOT NULL DEFAULT 60 COMMENT '及格分(0-100)',
    mandatory_flag TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否必修(1是 0否)',
    content_markdown MEDIUMTEXT NULL COMMENT '课程正文(Markdown)',
    quiz_json MEDIUMTEXT NULL COMMENT '随堂测验客观题JSON数组',
    status VARCHAR(16) NOT NULL DEFAULT 'PUBLISHED' COMMENT '状态(DRAFT/PUBLISHED/ARCHIVED)',
    deleted TINYINT(1) NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0,
    create_by VARCHAR(64) NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (course_id),
    UNIQUE KEY uk_hr_lms_course_code (tenant_id, course_code, deleted),
    KEY idx_hr_lms_status (tenant_id, status, category, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HR在线学习课程表';

-- 4. HR LMS 学员选课学习与防切屏考试记录表
CREATE TABLE IF NOT EXISTS hr_lms_enrollment (
    enrollment_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '学习记录主键',
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    course_id BIGINT NOT NULL COMMENT '课程ID',
    employee_id BIGINT NOT NULL COMMENT '员工/用户ID',
    employee_name VARCHAR(64) NOT NULL COMMENT '学员姓名',
    progress_pct INT NOT NULL DEFAULT 0 COMMENT '学习进度(0-100)',
    exam_score INT NULL COMMENT '最高考试得分',
    passed_flag TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否通过(1是 0否)',
    attempt_count INT NOT NULL DEFAULT 0 COMMENT '考试次数',
    tab_switch_count INT NOT NULL DEFAULT 0 COMMENT '切屏告警累计次数',
    status VARCHAR(16) NOT NULL DEFAULT 'ENROLLED' COMMENT '状态(ENROLLED已报名/LEARNING学习中/PASSED已通过/FAILED未通过)',
    completed_time DATETIME NULL COMMENT '结业通过时间',
    deleted TINYINT(1) NOT NULL DEFAULT 0,
    create_by VARCHAR(64) NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (enrollment_id),
    UNIQUE KEY uk_hr_lms_enroll (tenant_id, course_id, employee_id, deleted),
    KEY idx_hr_lms_emp (tenant_id, employee_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='HR在线学习与考试记录表';

-- 5. CRM 结构化移动外勤拜访签到表
CREATE TABLE IF NOT EXISTS crm_field_checkin (
    checkin_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '外勤签到主键',
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    customer_id BIGINT NOT NULL COMMENT '拜访客户ID',
    customer_name VARCHAR(128) NULL COMMENT '客户名称',
    opportunity_id BIGINT NULL COMMENT '关联商机ID',
    user_id BIGINT NOT NULL COMMENT '签到业务员ID',
    user_name VARCHAR(64) NOT NULL COMMENT '业务员姓名',
    visit_type VARCHAR(24) NOT NULL DEFAULT 'ROUTINE' COMMENT '拜访类型(ONSITE_DEMO/CONTRACT_SIGN/AFTER_SALES/ROUTINE)',
    latitude DECIMAL(10,6) NOT NULL COMMENT '签到纬度',
    longitude DECIMAL(10,6) NOT NULL COMMENT '签到经度',
    address VARCHAR(300) NULL COMMENT '地理逆编码地址',
    distance_meters INT NULL COMMENT '距目标客户坐标距离(米)',
    geofence_valid_flag TINYINT(1) NOT NULL DEFAULT 1 COMMENT '围栏是否有效(1有效 0偏离)',
    photo_url VARCHAR(500) NULL COMMENT '现场门头照URL',
    visit_summary VARCHAR(1000) NULL COMMENT '结构化拜访纪要',
    next_step VARCHAR(500) NULL COMMENT '下一步行动计划',
    checkin_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '签到时间',
    deleted TINYINT(1) NOT NULL DEFAULT 0,
    create_by VARCHAR(64) NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (checkin_id),
    KEY idx_crm_fc_customer (tenant_id, customer_id, checkin_time),
    KEY idx_crm_fc_user (tenant_id, user_id, checkin_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='CRM移动外勤结构化签到表';
