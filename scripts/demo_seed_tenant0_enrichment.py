"""Default tenant (100000) UI density & admin-scoped seed enrichment.

Ensures every interactive business page opened by the default tenant admin
(tenant_id=100000, user_id=1, employee_id=1) has rich, realistic data rather
than 0-row employee-scoped views or 1-row supplement fixtures, while preserving
100% of check-demo-data.py relational & business invariants.

All inserted IDs live in the reserved 98000001..98999999 / enrich_t00_* space.
"""


def _q(val):
    if val is None:
        return "NULL"
    if isinstance(val, bool):
        return "1" if val else "0"
    if isinstance(val, (int, float)):
        return str(val)
    s = str(val)
    if s.startswith("RAW:"):
        return s[4:]
    return "'" + s.replace("\\", "\\\\").replace("'", "''") + "'"


def _insert(table, cols, rows, ignore=False):
    if not rows:
        return ""
    kw = "INSERT IGNORE INTO" if ignore else "INSERT INTO"
    col_sql = ", ".join(f"`{c}`" for c in cols)
    val_lines = []
    for row in rows:
        assert len(row) == len(cols), f"{table}: expected {len(cols)} cols, got {len(row)}"
        val_lines.append("  (" + ", ".join(_q(v) for v in row) + ")")
    return f"{kw} cloud_flow_db.`{table}` ({col_sql}) VALUES\n" + ",\n".join(val_lines) + ";"


def sql():
    out = [
        "-- === BEGIN TENANT0 ENRICHMENT ===",
        "-- Default tenant (100000) UI density, admin self-service (employee_id=1) & multi-row business fixtures.",
    ]

    # 1. Distinct realistic names for emergency contacts & family members (avoid self-named rows like 徐雨桐 -> 徐雨桐)
    out.append(
        "UPDATE cloud_flow_db.hr_emergency_contact ec "
        "JOIN cloud_flow_db.hr_employee e ON e.id = ec.employee_id AND e.tenant_id = ec.tenant_id "
        "SET ec.contact_name = CONCAT(LEFT(e.name, 1), ELT(1 + MOD(ec.id, 6), '明远', '佳敏', '建国', '秀兰', '思涵', '文轩')) "
        "WHERE ec.tenant_id = 100000 AND ec.contact_name = e.name;"
    )
    out.append(
        "UPDATE cloud_flow_db.hr_family_member fm "
        "JOIN cloud_flow_db.hr_employee e ON e.id = fm.employee_id AND e.tenant_id = fm.tenant_id "
        "SET fm.member_name = CONCAT(ELT(1 + MOD(fm.id, 6), '林', '周', '陈', '苏', '顾', '沈'), "
        "ELT(1 + MOD(fm.id + 2, 6), '婉清', '景明', '知行', '若琳', '安然', '子墨')) "
        "WHERE fm.tenant_id = 100000 AND fm.member_name = e.name;"
    )

    # 2. Spread recent 2026-10..2026-12 hire & resign dates for /hr/overview 6-month headcount flow chart
    out.append(
        "UPDATE cloud_flow_db.hr_employee SET hire_date = CASE id "
        "WHEN 9000045 THEN '2026-10-08' WHEN 9000046 THEN '2026-10-21' "
        "WHEN 9000047 THEN '2026-11-04' WHEN 9000048 THEN '2026-11-19' "
        "WHEN 9000049 THEN '2026-12-03' WHEN 9000050 THEN '2026-12-16' ELSE hire_date END "
        "WHERE tenant_id = 100000 AND id BETWEEN 9000045 AND 9000050;"
    )
    out.append(
        "UPDATE cloud_flow_db.hr_employee SET employee_status = 'LEFT', resign_date = CASE id "
        "WHEN 9000035 THEN '2026-10-24' WHEN 9000036 THEN '2026-11-18' WHEN 9000037 THEN '2026-12-15' ELSE resign_date END "
        "WHERE tenant_id = 100000 AND id BETWEEN 9000035 AND 9000037;"
    )

    # 3. OA Project Members, Timesheets, Details & Activity Costs for admin (user_id=1, employee_id=1)
    pm_rows = [
        (98010001, 100000, 9301, 1, "Admin", "PM", "项目负责人", "2026-10-01", None, 1, 0, "admin", "2026-10-01 09:00:00", "admin", "2026-12-20 09:00:00"),
        (98010002, 100000, 9302, 1, "Admin", "PM", "项目负责人", "2026-10-15", None, 1, 0, "admin", "2026-10-15 09:00:00", "admin", "2026-12-20 09:00:00"),
        (98010003, 100000, 23200001, 1, "Admin", "PM", "项目经理", "2026-11-01", None, 1, 0, "admin", "2026-11-01 09:00:00", "admin", "2026-12-20 09:00:00"),
        (98010004, 100000, 23200002, 1, "Admin", "ARCH", "架构顾问", "2026-11-05", None, 1, 0, "admin", "2026-11-05 09:00:00", "admin", "2026-12-20 09:00:00"),
        (98010005, 100000, 23200003, 1, "Admin", "REVIEWER", "交付督导", "2026-11-10", None, 1, 0, "admin", "2026-11-10 09:00:00", "admin", "2026-12-20 09:00:00"),
    ]
    out.append(_insert(
        "oa_project_member",
        ["id", "tenant_id", "project_id", "user_id", "user_name", "role_code", "role_name",
         "join_date", "leave_date", "billable_flag", "deleted", "create_by", "create_time", "update_by", "update_time"],
        pm_rows, ignore=True
    ))

    ts_weeks = [
        (98020001, "GS202611230001", "2026-11-23", "2026-11-29", 40.00, 36.00, 12000.00, 21600.00, "APPROVED", "2026-11-29 18:10:00", "2026-11-30 10:20:00", None),
        (98020002, "GS202611300001", "2026-11-30", "2026-12-06", 42.00, 38.00, 12600.00, 22800.00, "APPROVED", "2026-12-06 18:30:00", "2026-12-07 09:45:00", None),
        (98020003, "GS202612070001", "2026-12-07", "2026-12-13", 38.00, 34.00, 11400.00, 20400.00, "APPROVED", "2026-12-13 17:50:00", "2026-12-14 11:15:00", None),
        (98020004, "GS202612140001", "2026-12-14", "2026-12-20", 40.00, 36.00, 12000.00, 21600.00, "SUBMITTED", "2026-12-20 18:05:00", None, None),
        (98020005, "GS202612210001", "2026-12-21", "2026-12-27", 36.00, 32.00, 10800.00, 19200.00, "REJECTED", "2026-12-27 17:40:00", None, "请补充周四接口联调任务的详细产出说明"),
        (98020006, "GS202612280001", "2026-12-28", "2027-01-03", 24.00, 20.00, 7200.00, 12000.00, "DRAFT", None, None, None),
    ]
    ts_rows = [
        (tid, 100000, no, 1, "Admin", 100, sd, ed, th, bh, ca, ba, st, None, sub, app, rej, 0, 1,
         "admin", f"{sd} 09:00:00", "admin", f"{ed} 18:00:00")
        for tid, no, sd, ed, th, bh, ca, ba, st, sub, app, rej in ts_weeks
    ]
    out.append(_insert(
        "oa_timesheet",
        ["timesheet_id", "tenant_id", "timesheet_no", "employee_id", "employee_name", "dept_id",
         "start_date", "end_date", "total_hours", "billable_hours", "costing_amount", "billing_amount",
         "status", "instance_id", "submit_time", "approve_time", "reject_reason", "deleted", "version",
         "create_by", "create_time", "update_by", "update_time"],
        ts_rows, ignore=True
    ))

    # 3 details per week = 18 detail lines
    detail_specs = [
        (98020001, "2026-11-23", 9301, "景曜科技续约交付项目", 165001, 165001, 16.00, 1, "梳理续约接口问题并推进整改验收"),
        (98020001, "2026-11-25", 9302, "苏州联拓制造二期推广项目", 165003, 165001, 20.00, 1, "二期推广蓝图确认与核心模块演示"),
        (98020001, "2026-11-27", 23200001, "华东区域数字化升级项目", 23600001, 165002, 4.00, 0, "内部交付复盘与周报同步"),
        (98020002, "2026-11-30", 9301, "景曜科技续约交付项目", 165002, 165001, 18.00, 1, "推进首期回款核销与客户里程碑签收"),
        (98020002, "2026-12-02", 23200001, "华东区域数字化升级项目", 23600001, 18400001, 20.00, 1, "华东区域核心流程配置与数据迁移验证"),
        (98020002, "2026-12-04", 23200002, "客户服务中心建设项目", 23600002, 165002, 4.00, 0, "方案评审会与团队技术支持"),
        (98020003, "2026-12-07", 9302, "苏州联拓制造二期推广项目", 165004, 18400002, 18.00, 1, "客户现场培训环境准备与权限联调"),
        (98020003, "2026-12-09", 23200001, "华东区域数字化升级项目", 23600001, 18400001, 16.00, 1, "接口性能优化与压测问题闭环"),
        (98020003, "2026-12-11", 9301, "景曜科技续约交付项目", 165006, 165002, 4.00, 0, "项目例会与风险清单更新"),
        (98020004, "2026-12-14", 9301, "景曜科技续约交付项目", 165006, 165001, 20.00, 1, "接口稳定性整改及线上回归验证"),
        (98020004, "2026-12-16", 23200002, "客户服务中心建设项目", 23600002, 18400002, 16.00, 1, "工单路由与 SLA 规则方案设计"),
        (98020004, "2026-12-18", 23200003, "智能制造执行系统实施项目", 23600003, 165002, 4.00, 0, "跨部门协同需求对齐"),
        (98020005, "2026-12-21", 9302, "苏州联拓制造二期推广项目", 165007, 165001, 16.00, 1, "二期启动会材料整理与上线排期确认"),
        (98020005, "2026-12-23", 23200001, "华东区域数字化升级项目", 23600001, 18400001, 16.00, 1, "业务报表口径核对与权限收口"),
        (98020005, "2026-12-25", 9301, "景曜科技续约交付项目", 165001, 165002, 4.00, 0, "年末交付复盘与知识库归档"),
        (98020006, "2026-12-28", 9301, "景曜科技续约交付项目", 165006, 165001, 8.00, 1, "接口稳定性终验与监控巡检"),
        (98020006, "2026-12-29", 9302, "苏州联拓制造二期推广项目", 165003, 18400001, 12.00, 1, "二期蓝图评审与交付计划细化"),
        (98020006, "2026-12-30", 23200001, "华东区域数字化升级项目", 23600001, 165002, 4.00, 0, "跨年交付保障与内部周会"),
    ]
    td_rows = []
    for idx, (tid, wd, pid, pname, task_id, act_id, hrs, billable, desc) in enumerate(detail_specs, 1):
        c_rate = 300.00
        b_rate = 600.00 if billable else 0.00
        td_rows.append((
            98025000 + idx, 100000, tid, pid, pname, task_id, act_id, wd, None, None,
            hrs, billable, c_rate, round(hrs * c_rate, 2), b_rate, round(hrs * b_rate, 2),
            None, desc, 0, "admin", f"{wd} 18:00:00", "admin", f"{wd} 18:00:00"
        ))
    out.append(_insert(
        "oa_timesheet_detail",
        ["detail_id", "tenant_id", "timesheet_id", "project_id", "project_name", "task_id",
         "activity_type_id", "work_date", "from_time", "to_time", "hours", "billable_flag",
         "costing_rate", "costing_amount", "billing_rate", "billing_amount",
         "reversal_of_detail_id", "description", "deleted", "create_by", "create_time", "update_by", "update_time"],
        td_rows, ignore=True
    ))

    ac_rows = [
        (98030001, 100000, 165001, 1, None, 300.00, 600.00, "CNY", "2026-01-01", "2026-12-31", "ACTIVE", 0, 0, "admin", "2026-01-01 09:00:00", "admin", "2026-01-01 09:00:00"),
        (98030002, 100000, 165002, 1, None, 260.00, 0.00, "CNY", "2026-01-01", "2026-12-31", "ACTIVE", 0, 0, "admin", "2026-01-01 09:00:00", "admin", "2026-01-01 09:00:00"),
        (98030003, 100000, 18400001, 1, None, 320.00, 650.00, "CNY", "2026-01-01", "2026-12-31", "ACTIVE", 0, 0, "admin", "2026-01-01 09:00:00", "admin", "2026-01-01 09:00:00"),
    ]
    out.append(_insert(
        "oa_activity_cost",
        ["cost_id", "tenant_id", "activity_type_id", "employee_id", "job_level_id", "costing_rate",
         "billing_rate", "currency", "effective_start", "effective_end", "status", "deleted",
         "version", "create_by", "create_time", "update_by", "update_time"],
        ac_rows, ignore=True
    ))

    # 4. CRM Price Book Entries (populate 8901..8903 + 4700001..4700015 so every price book has 6+ entries with valid 0~100% discount redline)
    products_pool = [
        (8901, "CP202605080001", "CloudFlow CRM 专业版", 69800.00, 82.00),
        (8902, "CP202605080002", "CloudFlow 交付协同包", 42800.00, 85.00),
        (8903, "CP202605080003", "CloudFlow OA 预算协同模块", 36800.00, 80.00),
        (4900001, "PRD2026000001", "云流协同办公平台", 48000.00, 80.00),
        (4900003, "PRD2026000003", "智能审批引擎", 28000.00, 85.00),
        (4900005, "PRD2026000005", "项目交付管理系统", 32000.00, 82.00),
        (4900007, "PRD2026000007", "供应链协同平台", 52000.00, 78.00),
        (4900009, "PRD2026000009", "移动考勤助手", 16800.00, 88.00),
    ]
    pbe_rows = []
    pbe_id = 98040001
    target_books = [8901, 8902, 8903] + list(range(4700001, 4700016))
    for b_idx, book_id in enumerate(target_books):
        factor = 1.0 if book_id == 8901 else (0.95 if book_id == 8902 else (0.90 if book_id == 8903 else round(0.92 + (b_idx % 5) * 0.03, 2)))
        for p_idx, (prod_id, prod_no, prod_name, base_price, min_disc) in enumerate(products_pool[:6]):
            pbe_rows.append((
                pbe_id, 100000, book_id, prod_id, prod_no, prod_name,
                round(base_price * factor, 2), min_disc, "CNY", "ACTIVE",
                "标准目录定价，低于红线折扣须触发特批流程", 0, 0,
                "admin", "2026-12-01 09:00:00", "admin", "2026-12-20 09:00:00"
            ))
            pbe_id += 1
    out.append(_insert(
        "crm_price_book_entry",
        ["entry_id", "tenant_id", "price_book_id", "product_id", "product_no", "product_name",
         "list_price", "min_discount_rate", "currency", "status", "remark", "deleted", "version",
         "create_by", "create_time", "update_by", "update_time"],
        pbe_rows, ignore=True
    ))

    # 5. CRM Opportunity Items (exact line_amount & tax_amount invariant), Stage History, Deal Team/Event/Allocation, Email Drafts
    opp_item_rows = []
    oi_id = 98050001
    opp_ids = [8801, 8802, 4300002, 4300003, 4300004, 4300005, 4300006, 4300007, 4300008]
    for o_idx, opp_id in enumerate(opp_ids):
        for s_idx in range(2):
            prod_id, prod_no, prod_name, base_price, _ = products_pool[(o_idx + s_idx) % len(products_pool)]
            qty = 1 + ((o_idx + s_idx) % 3)
            disc = 90.00 if s_idx == 0 else 95.00
            tax_rate = 6.00
            line_amt = round(qty * base_price * disc / 100.0, 2)
            tax_amt = round(line_amt * tax_rate / 100.0, 2)
            opp_item_rows.append((
                oi_id, 100000, opp_id, s_idx + 1, prod_id, prod_no, prod_name, "企业标准版", "套",
                qty, base_price, disc, tax_rate, line_amt, tax_amt, "标准报价清单明细", 0,
                "admin", "2026-12-10 10:00:00", "admin", "2026-12-18 10:00:00"
            ))
            oi_id += 1
    out.append(_insert(
        "crm_opportunity_item",
        ["item_id", "tenant_id", "opportunity_id", "sort_no", "product_id", "product_no", "product_name",
         "spec", "unit", "quantity", "unit_price", "discount_rate", "tax_rate", "line_amount", "tax_amount",
         "remark", "deleted", "create_by", "create_time", "update_by", "update_time"],
        opp_item_rows, ignore=True
    ))

    stage_hist_rows = []
    stages = [("LEAD", "QUALIFIED"), ("QUALIFIED", "PROPOSAL"), ("PROPOSAL", "NEGOTIATION")]
    sh_id = 98055001
    for o_idx, opp_id in enumerate(opp_ids[:7]):
        for st_idx, (f_st, t_st) in enumerate(stages[:2]):
            stage_hist_rows.append((
                sh_id, 100000, opp_id, f_st, t_st,
                f"2026-12-{10 + st_idx * 4:02d} 09:30:00",
                f"2026-12-{13 + st_idx * 4:02d} 15:20:00",
                280200, f"ENRICH-OPP-STG-{opp_id}-{st_idx + 1}",
                "客户需求确认并推进至下一销售阶段", "{}", 1, "admin", "2026-12-18 10:00:00"
            ))
            sh_id += 1
    out.append(_insert(
        "crm_opportunity_stage_history",
        ["history_id", "tenant_id", "opportunity_id", "from_stage", "to_stage", "entered_time",
         "changed_time", "duration_seconds", "operation_key", "reason", "snapshot", "operator_id",
         "create_by", "create_time"],
        stage_hist_rows, ignore=True
    ))

    # Matched Deal Team + Deal Event + Deal Allocation (6 contracts: 9201, 9202, 20700002..20700005)
    deal_contracts = [
        (9201, 8801, 368000.00, "2026-12-08 10:00:00"),
        (9202, 8802, 260000.00, "2026-12-12 14:30:00"),
        (20700002, 2800002, 1233.00, "2026-12-15 11:00:00"),
        (20700003, 2800003, 1466.00, "2026-12-17 16:00:00"),
        (20700004, 2800004, 1699.00, "2026-12-19 09:45:00"),
        (20700005, 2800005, 1932.00, "2026-12-22 15:20:00"),
    ]
    dt_rows, de_rows, da_rows = [], [], []
    for idx, (cid, cust_id, amt, occ_time) in enumerate(deal_contracts, 1):
        ev_id = 98061000 + idx
        dt_rows.append((
            98060000 + idx, 100000, "CONTRACT", cid, 1, 1, 1, "Admin", 100, "OWNER",
            1.0000, amt, None, 0.00, "主责销售业绩归属", "admin", occ_time, "admin", occ_time
        ))
        de_rows.append((
            ev_id, 100000, f"ENRICH-DEAL-EVT-{cid}", "CONTRACT", "CONTRACT", cid, cust_id,
            amt, "CNY", occ_time, 1,
            f'{{"source":"contract-signed","amount":{amt},"currency":"CNY"}}', None, 1, "admin", occ_time
        ))
        da_rows.append((
            98062000 + idx, 100000, ev_id, 1, 1, 100, "OWNER", 1.0000, amt,
            None, None, "NOT_APPLICABLE", None, None, "admin", occ_time, "admin", occ_time
        ))
    out.append(_insert(
        "crm_deal_team",
        ["team_id", "tenant_id", "biz_type", "biz_id", "team_version", "current_flag",
         "sales_user_id", "sales_user_name", "dept_id", "role_type", "allocated_percentage",
         "allocated_amount", "commission_rate", "commission_amount",
         "remark", "create_by", "create_time", "update_by", "update_time"],
        dt_rows, ignore=True
    ))
    out.append(_insert(
        "crm_deal_event",
        ["event_id", "tenant_id", "event_key", "event_type", "biz_type", "biz_id", "customer_id",
         "amount", "currency", "occurred_time", "team_version", "source_snapshot",
         "reversal_of_id", "baseline_flag", "create_by", "create_time"],
        de_rows, ignore=True
    ))
    out.append(_insert(
        "crm_deal_allocation",
        ["allocation_id", "tenant_id", "event_id", "sales_user_id", "employee_id", "dept_id",
         "role_type", "allocated_percentage", "allocated_amount", "commission_rate",
         "commission_amount", "commission_status", "comp_change_id", "reversal_of_id",
         "create_by", "create_time", "update_by", "update_time"],
        da_rows, ignore=True
    ))

    # CRM Email Drafts (strictly DRAFT & send_time=NULL for safe_delivery_fixtures invariant)
    email_specs = [
        (8801, 8801, "景曜科技年度续约方案与服务清单确认", "han.director@example.invalid"),
        (8802, 8802, "苏州联拓制造二期推广实施排期草案", "shao.manager@example.invalid"),
        (8803, 8803, "启衡软件流程中台升级技术交流纪要", "luo.ceo@example.invalid"),
        (2800002, 2700002, "南方精工制造季度客户健康度巡检报告", "contact02@example.invalid"),
        (2800003, 2700003, "北辰医药合规归档方案报价更新说明", "contact03@example.invalid"),
        (2800004, 2700004, "远景零售门店连接器试用环境开通指南", "contact04@example.invalid"),
        (2800005, 2700005, "中科云数年度战略合作回访邀请函", "contact05@example.invalid"),
    ]
    em_rows = [
        (98065000 + idx, 100000, None, f"ENRICH-CRM-MAIL-{idx:03d}", "OUTBOUND", subj,
         f"草稿摘要：{subj}，待商务复核后发送。", f"尊敬的客户，关于「{subj}」的相关材料已整理完毕，供贵司评审确认。",
         "sales@xinyuan.example.invalid", f'["{addr}"]', None, "CUSTOMER", cust_id, cust_id, contact_id,
         1, None, "DRAFT", 0, None, 0, None, "演示草稿邮件（未外发）", "admin", f"2026-12-{12 + idx:02d} 10:30:00",
         "admin", f"2026-12-{12 + idx:02d} 10:30:00")
        for idx, (cust_id, contact_id, subj, addr) in enumerate(email_specs, 1)
    ]
    out.append(_insert(
        "crm_email_record",
        ["email_id", "tenant_id", "message_record_id", "operation_key", "direction", "subject",
         "content_summary", "sanitized_content", "from_address", "to_addresses", "cc_addresses",
         "biz_type", "biz_id", "customer_id", "contact_id", "sender_user_id", "send_time",
         "send_status", "attachment_count", "attachment_file_ids", "read_flag", "read_time",
         "remark", "create_by", "create_time", "update_by", "update_time"],
        em_rows, ignore=True
    ))

    # 6. HR Skills, Position Skills & Employee Skills (10 skills, 14 position_skills, 18 employee_skills incl. emp 1 & 9000011 徐雨桐)
    skills = [
        (98100001, "JAVA_MICROSERVICE", "Java 微服务架构", "技术研发", "Spring Cloud / MyBatis / 高并发分布式系统设计与治理"),
        (98100002, "REACT_FRONTEND", "React 前端工程化", "技术研发", "TypeScript / React 19 / 组件化设计系统与性能优化"),
        (98100003, "MYSQL_TUNING", "MySQL 数据库调优", "技术研发", "索引优化、执行计划分析、分库分表与事务一致性保障"),
        (98100004, "PROJECT_PMP", "复杂项目交付管理", "项目交付", "WBS 拆解、干系人协同、工时成本控制与里程碑验收"),
        (98100005, "CUSTOMER_SUCCESS", "企业客户成功运营", "客户成功", "健康度巡检、续约谈判、价值交付与大客户经营"),
        (98100006, "LEGAL_COMPLIANCE", "合同与企业合规治理", "法务合规", "商业条款审查、数据隐私合规与劳动用工风险防控"),
        (98100007, "FIN_BUDGET", "预算与经营财务分析", "财务管理", "全面预算编制、费用管控、毛利分析与现金流预测"),
        (98100008, "DATA_BI", "经营数据分析与 BI", "数据运营", "指标体系建模、自助报表分析与经营驾驶舱搭建"),
        (98100009, "TEAM_LEADERSHIP", "团队管理与人才梯队", "管理领导力", "目标管理、绩效辅导、跨部门协作与组织能力建设"),
    ]
    lvl_json = '{"1":"了解","2":"基础","3":"熟练","4":"精通","5":"专家"}'
    out.append(_insert(
        "hr_skill",
        ["skill_id", "tenant_id", "skill_code", "skill_name", "skill_category", "description",
         "level_definition", "status", "deleted", "version", "create_by", "create_time", "update_by", "update_time"],
        [(sid, 100000, code, name, cat, desc, lvl_json, "ACTIVE", 0, 0,
          "admin", "2026-11-01 09:00:00", "admin", "2026-12-01 09:00:00") for sid, code, name, cat, desc in skills],
        ignore=True
    ))

    pos_skills = [
        (100, 98100002, 4, 0.50, 1), (100, 15400001, 3, 0.30, 1), (100, 98100008, 2, 0.20, 0),
        (101, 98100001, 4, 0.50, 1), (101, 98100003, 4, 0.30, 1), (101, 15400001, 3, 0.20, 1),
        (102, 98100009, 4, 0.50, 1), (102, 98100006, 3, 0.50, 1),
        (103, 98100007, 4, 0.60, 1), (103, 98100008, 3, 0.40, 1),
        (14100001, 98100001, 4, 0.60, 1), (14100002, 98100002, 4, 0.60, 1),
        (14100005, 98100004, 4, 0.60, 1), (14100006, 98100005, 4, 0.60, 1),
    ]
    out.append(_insert(
        "hr_position_skill",
        ["position_skill_id", "tenant_id", "position_id", "skill_id", "required_level", "weight",
         "mandatory_flag", "version", "create_by", "create_time", "update_by", "update_time"],
        [(98105000 + idx, 100000, pid, sid, req, w, mand, 0, "admin", "2026-11-10 09:00:00", "admin", "2026-11-10 09:00:00")
         for idx, (pid, sid, req, w, mand) in enumerate(pos_skills, 1)],
        ignore=True
    ))

    emp_skills = [
        (1, 98100009, 5), (1, 98100004, 4), (1, 98100008, 4), (1, 15400001, 5),
        (1001, 98100009, 4), (1001, 98100006, 4),
        (1002, 98100002, 3), (1002, 15400001, 3),
        (1003, 98100001, 4), (1003, 98100003, 3),
        (1004, 98100007, 4), (1004, 98100008, 3),
        (9000011, 98100009, 4), (9000011, 98100006, 3), (9000011, 15400001, 4),
        (9000002, 98100001, 3), (9000003, 98100004, 4), (9000004, 98100005, 4),
    ]
    out.append(_insert(
        "hr_employee_skill",
        ["employee_skill_id", "tenant_id", "employee_id", "skill_id", "current_level", "assessed_by",
         "assess_time", "evidence_type", "evidence_biz_id", "evidence_key", "evidence_snapshot",
         "assessment_status", "current_flag", "expire_date", "remark",
         "version", "create_by", "create_time", "update_by", "update_time"],
        [(98110000 + idx, 100000, eid, sid, lvl, 1, "2026-12-15 10:00:00", "TRAINING", 20200,
          f"ENRICH-SKILL-{eid}-{sid}", None, "APPROVED", 1, "2028-12-31", "年度能力评定确认",
          0, "admin", "2026-12-15 10:00:00", "admin", "2026-12-15 10:00:00")
         for idx, (eid, sid, lvl) in enumerate(emp_skills, 1)],
        ignore=True
    ))

    # 7. HR Overtime Requests (9 more, incl. 4 PENDING/SUBMITTED for /hr/overview 加班待审 + 2 for emp 1)
    ot_specs = [
        (1, 100, "2026-12-19", "REST_DAY", 101, 2.00, "2026-12-19 09:30:00", "2026-12-19 14:30:00", 300, "PAY", "APPROVED", "年底核心版本发版保障"),
        (1, 100, "2026-12-26", "REST_DAY", 101, 2.00, "2026-12-26 10:00:00", "2026-12-26 13:00:00", 180, "COMPENSATORY", "PENDING", "华东交付项目里程碑演练"),
        (1001, 103, "2026-12-22", "WORKDAY", 100, 1.50, "2026-12-22 18:30:00", "2026-12-22 21:00:00", 150, "PAY", "PENDING", "年度绩效考核校准会议支撑"),
        (1002, 106, "2026-12-23", "WORKDAY", 100, 1.50, "2026-12-23 19:00:00", "2026-12-23 21:30:00", 150, "COMPENSATORY", "SUBMITTED", "前端组件库视觉统一联调"),
        (1003, 107, "2026-12-24", "WORKDAY", 100, 1.50, "2026-12-24 18:30:00", "2026-12-24 22:00:00", 210, "PAY", "APPROVING", "微服务接口压测与 SQL 调优"),
        (1004, 102, "2026-12-25", "WORKDAY", 100, 1.50, "2026-12-25 18:30:00", "2026-12-25 20:30:00", 120, "PAY", "APPROVED", "年末财务关账与税务核对"),
        (9000002, 28200002, "2026-12-20", "REST_DAY", 101, 2.00, "2026-12-20 09:00:00", "2026-12-20 15:00:00", 360, "PAY", "APPROVED", "客户现场割接值守"),
        (9000003, 28200003, "2026-12-21", "WORKDAY", 100, 1.50, "2026-12-21 18:30:00", "2026-12-21 21:00:00", 150, "COMPENSATORY", "APPROVED", "月度交付排期评审"),
        (9000011, 28200011, "2026-12-27", "REST_DAY", 101, 2.00, "2026-12-27 10:00:00", "2026-12-27 14:00:00", 240, "COMPENSATORY", "DRAFT", "校园招聘复试专场组织"),
    ]
    out.append(_insert(
        "hr_overtime_request",
        ["request_id", "tenant_id", "request_no", "employee_id", "dept_id", "work_date", "attendance_date",
         "date_type", "triple_pay_flag", "start_time", "end_time", "requested_minutes", "overtime_type_id",
         "settle_mode", "rate_multiplier", "currency", "reason", "status", "settlement_status", "settled_flag",
         "idempotency_key", "request_digest", "deleted", "version", "create_by", "create_time", "update_by", "update_time"],
        [(98120000 + idx, 100000, f"OT202612{idx + 10:04d}", eid, did, wd, wd, dt, 0, st, et, mins, otype,
          smode, mult, "CNY", reason, status, "NOT_READY", 0, f"ENRICH-OT-{idx:03d}",
          f"RAW:SHA2('enrich-ot-{idx}',256)", 0, 0, "admin", f"{wd} 18:00:00", "admin", f"{wd} 18:00:00")
         for idx, (eid, did, wd, dt, otype, mult, st, et, mins, smode, status, reason) in enumerate(ot_specs, 1)],
        ignore=True
    ))

    # 8. HR Shift Requests (7 more incl. 2 for emp 1)
    shf_specs = [
        (1, 100, 100, 101, "2026-12-22", "2026-12-22", "APPROVED", "客户早间高层访谈需调整至弹性班次"),
        (1, 100, 100, 101, "2026-12-29", "2026-12-29", "PENDING", "跨区项目夜间上线配合调班"),
        (1001, 103, 100, 101, "2026-12-23", "2026-12-23", "APPROVED", "专场招聘宣讲会临时调班"),
        (1002, 106, 101, 100, "2026-12-24", "2026-12-24", "PENDING", "配合测试团队同步发布窗口"),
        (1003, 107, 100, 101, "2026-12-25", "2026-12-25", "APPROVED", "夜间数据库割接后弹性出勤"),
        (9000002, 28200002, 15200001, 15200002, "2026-12-26", "2026-12-26", "APPROVED", "华东交付现场班次调整"),
        (9000003, 28200003, 15200002, 15200001, "2026-12-28", "2026-12-28", "DRAFT", "个人值班班次互换"),
    ]
    out.append(_insert(
        "hr_shift_request",
        ["request_id", "tenant_id", "request_no", "employee_id", "dept_id", "request_mode",
         "from_shift_id", "to_shift_id", "from_date", "to_date", "peer_acceptance_status",
         "reason", "status", "application_status", "idempotency_key", "request_digest",
         "deleted", "version", "create_by", "create_time", "update_by", "update_time"],
        [(98125000 + idx, 100000, f"SHF202612{idx + 10:04d}", eid, did, "SINGLE", fs, ts, fd, td,
          "NONE", reason, status, "NOT_READY", f"ENRICH-SHF-{idx:03d}", f"RAW:SHA2('enrich-shf-{idx}',256)",
          0, 0, "admin", f"{fd} 09:00:00", "admin", f"{fd} 09:00:00")
         for idx, (eid, did, fs, ts, fd, td, status, reason) in enumerate(shf_specs, 1)],
        ignore=True
    ))

    # 9. HR Employee Advances (7 more, incl. 3 PENDING/SUBMITTED for /hr/overview 借款待审 + 1 for emp 1) & Repayments
    adv_specs = [
        (98130001, "ADV2026120011", 1, 5000.00, "华东客户高层拜访差旅备用金", "2026-12-10", "LUMP_SUM", 0.00, 0.00, "PENDING", "PENDING"),
        (98130002, "ADV2026120012", 1001, 3000.00, "校园招聘巡回宣讲会务备用金", "2026-12-12", "INSTALLMENT", 0.00, 0.00, "SUBMITTED", "APPROVING"),
        (98130003, "ADV2026120013", 1002, 2500.00, "苏州客户现场实施差旅借支", "2026-12-14", "LUMP_SUM", 0.00, 0.00, "APPROVING", "APPROVING"),
        (98130004, "ADV2026120014", 1003, 4000.00, "华南数据中心割接现场备用金", "2026-11-18", "INSTALLMENT", 1000.00, 3000.00, "REPAYING", "APPROVED"),
        (98130005, "ADV2026120015", 1004, 2000.00, "税务年审外部资料印制备用金", "2026-11-10", "LUMP_SUM", 2000.00, 0.00, "CLOSED", "APPROVED"),
        (98130006, "ADV2026120016", 9000002, 3500.00, "华东交付中心驻场交通住宿借支", "2026-11-22", "INSTALLMENT", 1000.00, 2500.00, "REPAYING", "APPROVED"),
        (98130007, "ADV2026120017", 9000003, 1800.00, "客户培训物料采购备用金", "2026-12-02", "LUMP_SUM", 1800.00, 0.00, "CLOSED", "APPROVED"),
    ]
    out.append(_insert(
        "hr_employee_advance",
        ["advance_id", "tenant_id", "advance_no", "employee_id", "advance_amount", "purpose", "apply_date",
         "repay_mode", "repaid_amount", "outstanding_amount", "reserved_amount", "written_off_amount",
         "status", "approval_status", "version", "create_by", "create_time", "update_by", "update_time"],
        [(aid, 100000, ano, eid, amt, purp, dt, mode, rep, outs, 0.00, 0.00, st, appst, 0,
          "admin", f"{dt} 10:00:00", "admin", f"{dt} 10:00:00")
         for aid, ano, eid, amt, purp, dt, mode, rep, outs, st, appst in adv_specs],
        ignore=True
    ))
    rep_rows = [
        (98135001, 100000, 98130004, "2026-12", 1000.00, None, None, "MANUAL", "POSTED", "ENRICH-ADV-REP-001", "2026-12-10", "首期工资代扣归还", "admin", "2026-12-10 10:00:00", "admin", "2026-12-10 10:00:00"),
        (98135002, 100000, 98130005, "2026-11", 2000.00, None, None, "MANUAL", "POSTED", "ENRICH-ADV-REP-002", "2026-11-28", "差旅报销冲抵结清", "admin", "2026-11-28 15:00:00", "admin", "2026-11-28 15:00:00"),
        (98135003, 100000, 98130006, "2026-12", 1000.00, None, None, "MANUAL", "POSTED", "ENRICH-ADV-REP-003", "2026-12-15", "分期第一期还款", "admin", "2026-12-15 11:00:00", "admin", "2026-12-15 11:00:00"),
        (98135004, 100000, 98130007, "2026-12", 1800.00, None, None, "MANUAL", "POSTED", "ENRICH-ADV-REP-004", "2026-12-18", "报销核销全额结清", "admin", "2026-12-18 14:00:00", "admin", "2026-12-18 14:00:00"),
        (98135005, 100000, 9100001, "2026-12", 200.00, None, None, "MANUAL", "RELEASED", "ENRICH-ADV-REP-005", "2026-12-20", "预留扣款已释放", "admin", "2026-12-20 09:00:00", "admin", "2026-12-20 09:00:00"),
    ]
    out.append(_insert(
        "hr_advance_repayment",
        ["repayment_id", "tenant_id", "advance_id", "repay_month", "repay_amount", "salary_slip_id",
         "settlement_id", "repay_type", "status", "source_event_key", "repay_date", "remark",
         "create_by", "create_time", "update_by", "update_time"],
        rep_rows, ignore=True
    ))

    # 10. HR Appraisal Cycles, KRAs & Results (incl. emp 1)
    cyc_rows = [
        (98140001, 100000, "2026 Q2 季度绩效考核", "QUARTERLY", "2026-04-01", "2026-06-30", "KRA_WEIGHTED", "WEIGHTED_AVG", '{"minScore":0,"maxScore":100}', "COMPLETED", "2026-07-10 18:00:00", "二季度全员考核归档", 0, 0, "admin", "2026-04-01 09:00:00", "admin", "2026-07-10 18:00:00"),
        (98140002, 100000, "2026 Q3 季度绩效考核", "QUARTERLY", "2026-07-01", "2026-09-30", "KRA_WEIGHTED", "WEIGHTED_AVG", '{"minScore":0,"maxScore":100}', "COMPLETED", "2026-10-12 18:00:00", "三季度全员考核归档", 0, 0, "admin", "2026-07-01 09:00:00", "admin", "2026-10-12 18:00:00"),
        (98140003, 100000, "2026 Q4 季度绩效考核", "QUARTERLY", "2026-10-01", "2026-12-31", "KRA_WEIGHTED", "WEIGHTED_AVG", '{"minScore":0,"maxScore":100}', "ACTIVE", None, "四季度考核进行中", 0, 0, "admin", "2026-10-01 09:00:00", "admin", "2026-12-15 09:00:00"),
    ]
    out.append(_insert(
        "hr_appraisal_cycle",
        ["cycle_id", "tenant_id", "cycle_name", "cycle_type", "start_date", "end_date",
         "evaluation_method", "final_score_mode", "score_config", "status", "completed_time",
         "remark", "deleted", "version", "create_by", "create_time", "update_by", "update_time"],
        cyc_rows, ignore=True
    ))
    kra_rows = []
    kra_id = 98142001
    for cid in [98140001, 98140002, 98140003]:
        for sort_no, (kname, wt, desc) in enumerate([
            ("业务指标与交付达成", 0.50, "季度重点项目按期交付率与核心 OKR 完成度"),
            ("质量效能与客户满意度", 0.30, "线上缺陷率、客户回访满意度与规范执行情况"),
            ("团队协作与能力成长", 0.20, "跨部门协作贡献、知识沉淀与人才培养"),
        ], 1):
            kra_rows.append((kra_id, 100000, cid, kname, wt, sort_no, desc, 0, "admin", "2026-10-01 09:00:00", "admin", "2026-10-01 09:00:00"))
            kra_id += 1
    out.append(_insert(
        "hr_appraisal_kra",
        ["kra_id", "tenant_id", "cycle_id", "kra_name", "weight", "sort_no", "description",
         "version", "create_by", "create_time", "update_by", "update_time"],
        kra_rows, ignore=True
    ))
    res_rows = []
    res_id = 98145001
    for cid, st in [(98140001, "PUBLISHED"), (98140002, "PUBLISHED"), (98140003, "CALIBRATING")]:
        for eid, sc, gr in [(1, 94.5, "S"), (1001, 90.0, "A"), (1002, 86.5, "B+"), (1003, 91.0, "A"), (1004, 88.5, "A")]:
            res_rows.append((
                res_id, 100000, cid, eid, "{}", '{"delivery":92,"quality":90,"collab":91}',
                sc, sc, gr, "绩效校准会一致确认", 1, st, 0,
                "admin", "2026-12-15 10:00:00", "admin", "2026-12-20 10:00:00"
            ))
            res_id += 1
    out.append(_insert(
        "hr_appraisal_result",
        ["appraisal_result_id", "tenant_id", "cycle_id", "employee_id", "scope_snapshot", "input_scores",
         "calculated_score", "final_score", "grade", "calibration_reason", "calibrated_by", "status",
         "version", "create_by", "create_time", "update_by", "update_time"],
        res_rows, ignore=True
    ))

    # 11. HR Referrals (7 more across statuses)
    ref_specs = [
        (1, "Admin", "陈海涛", "13816882001", "chenht@example.invalid", "某头部云厂商", "资深架构师", 101, 91001, 3001, "INTERVIEWING", None, 1, 5000.00, "PENDING"),
        (1001, "赵HR", "孙晓雨", "13816882002", "sunxy@example.invalid", "星云数科", "高级前端工程师", 100, 91002, 3002, "OFFERED", None, 1, 3000.00, "PENDING"),
        (1003, "后端测试", "林嘉琪", "13816882003", "linjq@example.invalid", "联创信息", "Java 工程师", 101, 91003, 3003, "HIRED", "2026-12-01", 1, 3000.00, "ELIGIBLE"),
        (9000002, "王子涵", "周景川", "13816882004", "zhoujc@example.invalid", "华东智联", "项目经理", 14100005, 91004, 7800002, "SCREENING", None, 0, None, "NOT_APPLICABLE"),
        (9000003, "张嘉宁", "顾清扬", "13816882005", "guqy@example.invalid", "中科数据", "数据分析师", 14100003, 92001, 7800003, "NEW", None, 0, None, "NOT_APPLICABLE"),
        (9000004, "刘思远", "沈佳宁", "13816882006", "shenjn@example.invalid", "远景科技", "客户成功顾问", 14100006, 92002, 7800004, "INTERVIEWING", None, 1, 2000.00, "PENDING"),
        (9000011, "徐雨桐", "何明轩", "13816882007", "hemx@example.invalid", "启辰智能", "解决方案架构师", 14100007, 92003, 7800005, "SCREENING", None, 1, 5000.00, "PENDING"),
    ]
    out.append(_insert(
        "hr_employee_referral",
        ["referral_id", "tenant_id", "referral_no", "referrer_employee_id", "referrer_name", "candidate_name",
         "contact_phone", "email", "current_employer", "current_job_title", "target_position_id", "resume_file_id",
         "referral_reason", "status", "candidate_id", "hire_date", "bonus_applicable_flag", "bonus_amount",
         "bonus_status", "version", "create_by", "create_time", "update_by", "update_time"],
        [(98150000 + idx, 100000, f"REF202612{idx + 10:04d}", eid, rname, cname, phone, mail, emp, title, pid, fid,
          "候选人行业经验匹配度高，沟通与交付能力扎实", st, cid, hdate, bflag, bamt, bst, 0,
          "admin", f"2026-12-{10 + idx:02d} 10:00:00", "admin", f"2026-12-{15 + idx:02d} 10:00:00")
         for idx, (eid, rname, cname, phone, mail, emp, title, pid, fid, cid, st, hdate, bflag, bamt, bst) in enumerate(ref_specs, 1)],
        ignore=True
    ))

    # 12. HR Lifecycle: Severance Rules + Slabs, Exit Interviews, Training Recoveries, Final Settlements + Items (100% invariant compliant!)
    sev_rules = [
        (98160001, "SEV_N_PLUS_1_2026", "协商解除 N+1 经济补偿规则", "2026-01-01", 12, "HALF_YEAR_STEP", 1.0, "ACTIVE", "适用协商一致解除劳动合同场景"),
        (98160002, "SEV_PROBATION_2026", "试用期解约结算规则", "2026-01-01", 3, "ACTUAL_MONTHS", 0.0, "ACTIVE", "适用试用期不符合录用条件或主动离职场景"),
    ]
    out.append(_insert(
        "hr_severance_rule",
        ["rule_id", "tenant_id", "rule_code", "rule_name", "effective_from", "salary_component_ids",
         "averaging_months", "service_rounding", "notice_months", "status", "remark", "deleted",
         "version", "create_by", "create_time", "update_by", "update_time"],
        [(rid, 100000, code, name, ef, "[]", am, sr, nm, st, rmk, 0, 0,
          "admin", "2026-01-01 09:00:00", "admin", "2026-01-01 09:00:00")
         for rid, code, name, ef, am, sr, nm, st, rmk in sev_rules],
        ignore=True
    ))
    slabs = [
        (98161001, 98160001, 1, 0.0, 0.5, "FIXED_MONTHS", 0.5),
        (98161002, 98160001, 2, 0.5, 1.0, "FIXED_MONTHS", 1.0),
        (98161003, 98160001, 3, 1.0, 12.0, "PER_YEAR", 1.0),
        (98161004, 98160002, 1, 0.0, 0.5, "FIXED_MONTHS", 0.0),
        (98161005, 98160002, 2, 0.5, 1.0, "FIXED_MONTHS", 0.5),
    ]
    out.append(_insert(
        "hr_severance_rule_slab",
        ["slab_id", "tenant_id", "rule_id", "sort_no", "min_service_years", "max_service_years",
         "calculation_mode", "compensation_months", "create_by", "create_time", "update_by", "update_time"],
        [(sid, 100000, rid, sno, mn, mx, mode, cm, "admin", "2026-01-01 09:00:00", "admin", "2026-01-01 09:00:00")
         for sid, rid, sno, mn, mx, mode, cm in slabs],
        ignore=True
    ))

    # 5 matched sets of (settlement, training_recovery, settlement_item, exit_interview) on emp 9000002..9000006
    settle_rows, rec_rows, sitem_rows, exit_rows = [], [], [], []
    reasons = ["个人职业规划发展", "家庭城市迁移", "深造进修计划", "外部机会与岗位匹配度", "通勤与工作生活平衡"]
    for idx in range(5):
        n = idx + 2  # 2..6
        eid = 9000000 + n
        life_id = 11800000 + n
        enroll_id = 17300000 + n
        file_id = 28800000 + n
        set_id = 98162000 + idx + 1
        rec_id = 98163000 + idx + 1
        sitem_id = 98164000 + idx + 1
        exit_id = 98165000 + idx + 1
        payable = float(9000 + idx * 1500)
        receivable = float(500 + idx * 300)
        severance = float(6000 + idx * 1000)
        net_amt = payable - receivable - 0.0 + severance
        st = "DRAFT" if idx < 2 else ("CONFIRMED" if idx < 4 else "PAID")
        app_st = "DRAFT" if idx < 2 else "APPROVED"
        settle_rows.append((
            set_id, 100000, f"SET202612{n + 10:04d}", eid, life_id, "NORMAL", None, 0,
            "2024-06-01", f"2026-12-{12 + idx:02d}", round(2.5 + idx * 0.25, 2), 98160001,
            payable, receivable, 0.00, severance, net_amt, st, app_st,
            "按公司离职结算标准核定完成", 0, "admin", f"2026-12-{12 + idx:02d} 11:00:00", "admin", f"2026-12-{14 + idx:02d} 16:00:00"
        ))
        rec_rows.append((
            rec_id, 100000, eid, enroll_id, file_id, receivable, 0.00,
            f"外部专项认证培训服务期未满，按协议核定待追偿金额 {int(receivable)} 元",
            "CONFIRMED", 1, f"2026-12-{12 + idx:02d} 10:30:00", set_id, 0,
            "admin", f"2026-12-{12 + idx:02d} 10:30:00", "admin", f"2026-12-{12 + idx:02d} 10:30:00"
        ))
        sitem_rows.append((
            sitem_id, 100000, set_id, "RECEIVABLE", "专项培训服务期协议核定追偿款",
            "HR_TRAINING_RECOVERY", rec_id,
            f'{{"source":"training-recovery","assessedAmount":{receivable},"collectedAmount":0}}',
            receivable, 1, 0, "自动关联确认态培训追偿单", "admin", f"2026-12-{12 + idx:02d} 11:00:00", "admin", f"2026-12-{12 + idx:02d} 11:00:00"
        ))
        exit_rows.append((
            exit_id, 100000, eid, life_id, set_id, 1, f"2026-12-{13 + idx:02d} 15:00:00",
            "A栋 302 会议室", reasons[idx], "感谢团队期间的培养与支持，建议加强新人导师机制与文档沉淀。",
            "工作交接清晰完整，欢迎未来继续合作。", '["优化新人入职前30天培训清单"]', None,
            "COMPLETED" if idx < 3 else "DRAFT", 0, "admin", f"2026-12-{13 + idx:02d} 16:00:00", "admin", f"2026-12-{13 + idx:02d} 16:00:00"
        ))
    out.append(_insert(
        "hr_final_settlement",
        ["settlement_id", "tenant_id", "settlement_no", "employee_id", "lifecycle_application_id",
         "settlement_kind", "reversal_of_id", "superseded_flag",
         "join_date", "relieving_date", "work_years", "rule_id", "total_payable", "total_receivable",
         "asset_recovery_cost", "severance_amount", "net_amount", "status", "approval_status",
         "remark", "version", "create_by", "create_time", "update_by", "update_time"],
        settle_rows, ignore=True
    ))
    out.append(_insert(
        "hr_training_recovery",
        ["recovery_id", "tenant_id", "employee_id", "enrollment_id", "agreement_file_id",
         "assessed_amount", "collected_amount", "assessment_reason", "status", "confirmed_by",
         "confirmed_time", "settlement_id", "version", "create_by", "create_time", "update_by", "update_time"],
        rec_rows, ignore=True
    ))
    out.append(_insert(
        "hr_final_settlement_item",
        ["item_id", "tenant_id", "settlement_id", "item_type", "item_name", "source_biz_type",
         "source_biz_id", "source_snapshot", "amount", "confirmed_flag", "source_posted_flag",
         "remark", "create_by", "create_time", "update_by", "update_time"],
        sitem_rows, ignore=True
    ))
    out.append(_insert(
        "hr_exit_interview",
        ["interview_id", "tenant_id", "employee_id", "lifecycle_application_id", "settlement_id",
         "interviewer_id", "interview_time", "location", "leaving_reason", "employee_feedback",
         "manager_comment", "improvement_items", "attachment_file_ids", "status", "version",
         "create_by", "create_time", "update_by", "update_time"],
        exit_rows, ignore=True
    ))

    # 13. Admin (employee_id=1) full HR & ESS data coverage (0 -> rich rows across 20 ESS/HR tables)
    out.append(_insert(
        "hr_emergency_contact",
        ["id", "tenant_id", "employee_id", "contact_name", "relationship", "phone", "address",
         "priority", "create_time", "update_time", "create_by", "update_by", "deleted"],
        [
            (98200001, 100000, 1, "林婉清", "配偶", "13818886601", "上海市浦东新区碧云路 288 号", 1, "2026-12-01 09:00:00", "2026-12-01 09:00:00", "admin", "admin", 0),
            (98200002, 100000, 1, "周秀兰", "父母", "13916668802", "上海市徐汇区漕溪北路 120 号", 2, "2026-12-01 09:00:00", "2026-12-01 09:00:00", "admin", "admin", 0),
        ], ignore=True
    ))
    out.append(_insert(
        "hr_employee_document",
        ["id", "tenant_id", "employee_id", "document_type", "document_no", "issue_date", "expiry_date",
         "attachment_urls", "create_time", "update_time", "create_by", "update_by", "deleted"],
        [
            (98201001, 100000, 1, "ID_CARD", "310115198801016618", "2018-01-01", "2038-01-01", '["/upload/hr/documents/id-admin.pdf"]', "2026-12-01 09:00:00", "2026-12-01 09:00:00", "admin", "admin", 0),
            (98201002, 100000, 1, "DEGREE", "102481201202006688", "2012-06-30", None, '["/upload/hr/documents/degree-admin.pdf"]', "2026-12-01 09:00:00", "2026-12-01 09:00:00", "admin", "admin", 0),
        ], ignore=True
    ))

    # Recent attendance records & checkins for emp 1 (8 workdays)
    att_days = ["2026-12-18", "2026-12-21", "2026-12-22", "2026-12-23", "2026-12-24", "2026-12-25", "2026-12-28", "2026-12-29"]
    att_rows, chk_rows = [], []
    for idx, d in enumerate(att_days, 1):
        rid = 98202000 + idx
        is_late = (idx == 4)
        cin = f"{d} {'09:14:00' if is_late else '08:52:00'}"
        cout = f"{d} {'18:35:00' if idx % 2 == 0 else '18:12:00'}"
        att_rows.append((
            rid, 100000, 1, d, 100, 495 if not is_late else 470, 480, 14 if is_late else 0, 0,
            35 if idx % 2 == 0 else 0, cin, cout, 2, 0, 0, "WORKDAY",
            "LATE" if is_late else "NORMAL", 0, "标准班考勤自动判定",
            f"{d} 19:00:00", f"{d} 19:00:00", "admin", "admin", 0, 0
        ))
        chk_rows.append((98203000 + idx * 2 - 1, 100000, 1, "IN", cin, 100, d, "WEB", "总部 A 座办公区", 1, 0, 0, rid, "admin", cin))
        chk_rows.append((98203000 + idx * 2, 100000, 1, "OUT", cout, 100, d, "WEB", "总部 A 座办公区", 1, 0, 0, rid, "admin", cout))
    out.append(_insert(
        "hr_attendance_record",
        ["id", "tenant_id", "employee_id", "attendance_date", "shift_id", "work_minutes", "expected_minutes",
         "late_minutes", "early_exit_minutes", "overtime_minutes", "first_checkin_time", "last_checkout_time",
         "checkin_count", "half_day_flag", "absent_flag", "date_type", "status", "manual_adjusted_flag",
         "remark", "create_time", "update_time", "create_by", "update_by", "deleted", "version"],
        att_rows, ignore=True
    ))
    out.append(_insert(
        "hr_attendance_checkin",
        ["checkin_id", "tenant_id", "employee_id", "log_type", "check_time", "shift_id", "attendance_date",
         "check_method", "location_name", "location_valid_flag", "offshift_flag", "skip_auto_flag",
         "attendance_record_id", "create_by", "create_time"],
        chk_rows, ignore=True
    ))
    out.append(_insert(
        "hr_attendance_monthly",
        ["id", "tenant_id", "employee_id", "year", "month", "work_days", "actual_days", "late_times",
         "early_times", "absent_days", "leave_days", "overtime_hours", "attendance_rate", "status",
         "version", "create_time", "update_time"],
        [
            (98204001, 100000, 1, 2026, 11, 21.00, 21.00, 0, 0, 0.00, 0.00, 6.50, 100.00, "CONFIRMED", 0, "2026-12-01 09:00:00", "2026-12-02 09:00:00"),
            (98204002, 100000, 1, 2026, 12, 23.00, 21.00, 1, 0, 0.00, 1.00, 8.00, 95.65, "DRAFT", 0, "2026-12-29 09:00:00", "2026-12-29 09:00:00"),
        ], ignore=True
    ))
    out.append(_insert(
        "hr_attendance_appeal",
        ["id", "tenant_id", "appeal_no", "employee_id", "employee_name", "dept_id", "dept_name",
         "attendance_record_id", "attendance_date", "exception_type", "reason", "expected_check_in",
         "expected_check_out", "status", "manager_id", "create_time", "update_time", "create_by",
         "update_by", "deleted", "version"],
        [
            (98205001, 100000, "HRAP2026120001", 1, "Admin", 100, "星源云流数字科技有限公司",
             98202004, "2026-12-23", "LATE", "早间前往景曜科技客户现场沟通续约方案，返司打卡略晚",
             "2026-12-23 09:00:00", "2026-12-23 18:35:00", "APPROVED", 2,
             "2026-12-23 10:00:00", "2026-12-23 14:00:00", "admin", "admin", 0, 0),
        ], ignore=True
    ))
    out.append(_insert(
        "hr_time_request",
        ["id", "tenant_id", "request_no", "request_type", "employee_id", "leave_type_id",
         "start_time", "end_time", "duration", "unit", "reason", "status", "create_time",
         "update_time", "create_by", "update_by", "deleted", "version"],
        [
            (98206001, 100000, "HRTM2026120011", "LEAVE", 1, 100, "2026-12-11 09:00:00", "2026-12-11 18:00:00", 1.00, "DAY", "年假休假调整", "APPROVED", "2026-12-08 10:00:00", "2026-12-09 10:00:00", "admin", "admin", 0, 0),
            (98206002, 100000, "HRTM2026120012", "LEAVE", 1, 102, "2027-01-05 09:00:00", "2027-01-05 18:00:00", 1.00, "DAY", "周末发版加班调休", "PENDING", "2026-12-28 14:00:00", "2026-12-28 14:00:00", "admin", "admin", 0, 0),
        ], ignore=True
    ))
    out.append(_insert(
        "hr_leave_policy_assignment",
        ["assignment_id", "tenant_id", "employee_id", "policy_id", "leave_period_id", "assignment_basis",
         "effective_from", "effective_to", "carry_forward_flag", "allocated_flag", "status", "deleted",
         "version", "create_by", "create_time", "update_by", "update_time"],
        [(98207001, 100000, 1, 11300001, 100, "PERIOD", "2026-01-01", "2026-12-31", 1, 1, "ACTIVE", 0, 0, "admin", "2026-01-01 09:00:00", "admin", "2026-01-01 09:00:00")],
        ignore=True
    ))
    out.append(_insert(
        "hr_employee_benefit",
        ["id", "tenant_id", "employee_id", "scheme_id", "base_amount", "effective_date", "status",
         "create_time", "update_time", "create_by", "update_by", "deleted", "version"],
        [(98208001, 100000, 1, 100, 26000.00, "2026-01-01", "ACTIVE", "2026-01-01 09:00:00", "2026-01-01 09:00:00", "admin", "admin", 0, 0)],
        ignore=True
    ))
    out.append(_insert(
        "hr_benefit_payment",
        ["id", "tenant_id", "employee_id", "scheme_id", "period_month", "base_amount", "company_amount",
         "personal_amount", "items", "status", "pay_date", "create_time", "update_time", "create_by",
         "update_by", "deleted", "version"],
        [
            (98209001, 100000, 1, 100, "2026-11", 26000.00, 8840.00, 4550.00, "[]", "PAID", "2026-11-25", "2026-11-25 10:00:00", "2026-11-25 10:00:00", "admin", "admin", 0, 0),
            (98209002, 100000, 1, 100, "2026-12", 26000.00, 8840.00, 4550.00, "[]", "PAID", "2026-12-25", "2026-12-25 10:00:00", "2026-12-25 10:00:00", "admin", "admin", 0, 0),
        ], ignore=True
    ))
    out.append(_insert(
        "hr_benefit_request",
        ["id", "tenant_id", "request_no", "employee_id", "scheme_id", "request_type", "amount",
         "point_amount", "reason", "attachments", "status", "approver_id", "paid_at", "remark",
         "create_time", "update_time", "create_by", "update_by", "deleted", "version"],
        [
            (98210001, 100000, "BR-2026-1201", 1, 100, "SUBSIDY", 800.00, 0, "年度体检与健康关爱补贴", "[]", "APPROVED", 4, "2026-12-10 10:00:00", "标准福利发放", "2026-12-05 10:00:00", "2026-12-10 10:00:00", "admin", "admin", 0, 0),
            (98210002, 100000, "BR-2026-1202", 1, None, "POINT_TOPUP", None, 600, "季度重点交付项目表彰积分", "[]", "APPROVED", 4, "2026-12-18 10:00:00", "项目嘉奖", "2026-12-16 10:00:00", "2026-12-18 10:00:00", "admin", "admin", 0, 0),
        ], ignore=True
    ))

    # Create admin point account (employee_id=1) & add point transactions + mall orders
    out.append(_insert(
        "hr_point_account",
        ["id", "tenant_id", "employee_id", "available_points", "total_earned", "total_spent",
         "frozen_points", "last_active_at", "create_time", "update_time", "create_by", "update_by",
         "deleted", "version"],
        [(98210901, 100000, 1, 1250, 1800, 550, 0, "2026-12-20 10:00:00",
          "2026-10-01 09:00:00", "2026-12-20 10:00:00", "admin", "admin", 0, 0)],
        ignore=True
    ))
    out.append(_insert(
        "hr_point_transaction",
        ["id", "tenant_id", "account_id", "employee_id", "txn_no", "direction", "source_type",
         "source_id", "points", "balance_after", "effective_date", "expire_date", "remark",
         "create_time", "update_time", "create_by", "update_by", "deleted"],
        [
            (98211001, 100000, 98210901, 1, "PT-2026-1001", "IN", "BENEFIT", 98210001, 1200, 1200, "2026-10-01", "2027-10-01", "年度司龄与全勤激励积分", "2026-10-01 09:00:00", "2026-10-01 09:00:00", "admin", "admin", 0),
            (98211002, 100000, 98210901, 1, "PT-2026-1201", "IN", "BENEFIT", 98210002, 600, 1800, "2026-12-18", "2027-12-18", "季度重点交付项目表彰积分", "2026-12-18 10:00:00", "2026-12-18 10:00:00", "admin", "admin", 0),
            (98211003, 100000, 98210901, 1, "PT-2026-1202", "OUT", "MALL_ORDER", 98212001, 550, 1250, "2026-12-20", None, "积分商城兑换办公护眼台灯与咖啡券", "2026-12-20 10:00:00", "2026-12-20 10:00:00", "admin", "admin", 0),
        ], ignore=True
    ))
    out.append(_insert(
        "hr_mall_order",
        ["id", "tenant_id", "order_no", "employee_id", "total_points", "receiver_name", "receiver_phone",
         "receiver_address", "express_company", "express_no", "status", "shipped_at", "completed_at",
         "create_time", "update_time", "create_by", "update_by", "deleted", "version"],
        [
            (98212001, 100000, "MO-2026-12-001", 1, 350, "Admin", "15888888888", "上海市浦东新区张江科学城 A 座", "顺丰速运", "SF20261220001", "COMPLETED", "2026-12-20 14:00:00", "2026-12-22 10:00:00", "2026-12-20 10:00:00", "2026-12-22 10:00:00", "admin", "admin", 0, 1),
            (98212002, 100000, "MO-2026-12-002", 1, 200, "Admin", "15888888888", "上海市浦东新区张江科学城 A 座", "顺丰速运", "SF20261226002", "SHIPPED", "2026-12-27 09:00:00", None, "2026-12-26 15:00:00", "2026-12-27 09:00:00", "admin", "admin", 0, 1),
        ], ignore=True
    ))

    # Training, Exam, Performance, Tax, Grievance, Payroll Batch for emp 1
    out.append(_insert(
        "hr_training_enrollment",
        ["id", "tenant_id", "session_id", "employee_id", "enroll_type", "status", "attended",
         "check_in_time", "completion_status", "score", "comment", "create_time", "update_time",
         "create_by", "update_by", "deleted", "version"],
        [
            (98213001, 100000, 20150, 1, "ASSIGNED", "APPROVED", 1, "2026-11-15 09:00:00", "PASSED", 96.00, "管理实战案例深入", "2026-11-10 09:00:00", "2026-11-16 18:00:00", "admin", "admin", 0, 0),
            (98213002, 100000, 20151, 1, "SELF", "APPROVED", 1, "2026-12-10 09:00:00", "PASSED", 94.00, "系统调优与架构治理结合紧密", "2026-12-05 09:00:00", "2026-12-12 18:00:00", "admin", "admin", 0, 0),
        ], ignore=True
    ))
    out.append(_insert(
        "hr_training_certificate",
        ["id", "tenant_id", "cert_no", "employee_id", "course_id", "session_id", "template_id",
         "issue_date", "expire_date", "status", "create_time", "update_time", "create_by", "update_by", "deleted", "version"],
        [(98214001, 100000, "CERT-2026-9001", 1, 20130, 20150, 20502, "2026-11-18", "2028-11-18", "VALID", "2026-11-18 10:00:00", "2026-11-18 10:00:00", "admin", "admin", 0, 0)],
        ignore=True
    ))
    out.append(_insert(
        "hr_exam_attempt",
        ["id", "tenant_id", "paper_id", "employee_id", "session_id", "start_time", "submit_time",
         "score", "pass_flag", "status", "version", "create_time", "update_time"],
        [(98215001, 100000, 20400, 1, 20150, "2026-11-16 14:00:00", "2026-11-16 14:42:00", 95.00, 1, "GRADED", 0, "2026-11-16 14:00:00", "2026-11-16 14:45:00")],
        ignore=True
    ))
    out.append(_insert(
        "hr_performance_result",
        ["id", "tenant_id", "objective_id", "assignment_id", "employee_id", "score", "grade",
         "summary", "status", "version", "create_time", "update_time"],
        [(98216001, 100000, 9001, 9101, 1, 95.00, "S", "牵头完成全平台架构治理与重点客户年度续约目标，关键指标全面超额达成。", "APPROVED", 0, "2026-12-20 10:00:00", "2026-12-20 10:00:00")],
        ignore=True
    ))
    out.append(_insert(
        "hr_tax_profile",
        ["id", "tenant_id", "employee_id", "tax_residence_city", "threshold", "tax_config",
         "status", "version", "create_time", "update_time"],
        [(98217001, 100000, 1, "上海", 5000.00, '{"year":2026,"currency":"CNY"}', "ACTIVE", 0, "2026-01-01 09:00:00", "2026-01-01 09:00:00")],
        ignore=True
    ))
    out.append(_insert(
        "hr_tax_deduction",
        ["id", "tenant_id", "employee_id", "deduction_type", "amount", "start_date", "end_date",
         "status", "declare_status", "remark", "create_time", "update_time", "create_by", "update_by", "deleted", "version"],
        [
            (98218001, 100000, 1, "CHILD_EDUCATION", 2000.00, "2026-01-01", "2026-12-31", "ACTIVE", "VERIFIED", "子女义务教育阶段专项附加扣除", "2026-01-05 09:00:00", "2026-01-05 09:00:00", "admin", "admin", 0, 0),
            (98218002, 100000, 1, "HOUSING_LOAN", 1000.00, "2026-01-01", "2026-12-31", "ACTIVE", "VERIFIED", "首套住房贷款利息专项附加扣除", "2026-01-05 09:00:00", "2026-01-05 09:00:00", "admin", "admin", 0, 0),
        ], ignore=True
    ))
    out.append(_insert(
        "hr_grievance",
        ["grievance_id", "tenant_id", "grievance_no", "employee_id", "employee_name", "dept_id",
         "grievance_type", "subject", "description", "priority", "status", "handler_id",
         "handler_name", "resolution_detail", "resolution_date", "satisfied_flag", "deleted",
         "version", "create_by", "create_time", "update_by", "update_time"],
        [(98219001, 100000, "GRV2026120001", 1, "Admin", 100, "GENERAL", "办公区门禁与访客通道高峰期拥堵反馈",
          "早高峰 9:00 前后 A 座主入口访客登记与员工刷卡共通道，建议分流并增设自助核验终端。", "NORMAL",
          "RESOLVED", 4, "赵HR", "行政部已于 12 月 18 日完成通道分流并增配自助闸机。", "2026-12-18", 1, 0, 0,
          "admin", "2026-12-12 09:30:00", "admin", "2026-12-18 16:00:00")],
        ignore=True
    ))
    out.append(_insert(
        "hr_payroll_batch_employee",
        ["batch_employee_id", "tenant_id", "batch_id", "employee_id", "employee_name", "salary_slip_id",
         "calc_status", "gross_total", "net_total", "create_by", "create_time", "update_by", "update_time"],
        [(98220001, 100000, 12700001, 1, "Admin", 24060, "COMPLETED", 32000.00, 24850.00, "admin", "2026-12-25 10:00:00", "admin", "2026-12-25 10:00:00")],
        ignore=True
    ))

    # 14. OA Consumable Requests & Items (7 more realistic requests across DRAFT/PENDING/APPROVED, zero stock mutation!)
    csr_specs = [
        (1, "Admin", 100, "星源云流数字科技有限公司", "季度客户交流会演示物资与打印耗材领用", "2026-12-18", "APPROVED", [(9001, "A4打印纸", "箱", 2, 100.00), (9006, "白板笔", "盒", 3, 18.00)]),
        (1, "Admin", 100, "星源云流数字科技有限公司", "跨部门架构评审会会议室耗材补充", "2026-12-26", "PENDING", [(9003, "便签纸", "包", 10, 3.00), (9005, "演示用 HDMI 线", "根", 2, 50.00)]),
        (2, "李经理", 101, "产品研发部", "研发部季度评审标书装订耗材领用", "2026-12-19", "APPROVED", [(9002, "黑色硒鼓", "支", 1, 350.00), (9001, "A4打印纸", "箱", 1, 100.00)]),
        (3, "王财务", 102, "财务部", "年终审计凭证打印纸与墨盒领用", "2026-12-21", "PENDING", [(9001, "A4打印纸", "箱", 3, 100.00), (9002, "黑色硒鼓", "支", 1, 350.00)]),
        (4, "赵HR", 103, "人力资源部", "校园招聘专场胸卡与挂绳领用", "2026-12-22", "APPROVED", [(9004, "工牌挂绳", "根", 30, 2.00), (9007, "一次性访客胸卡", "个", 50, 1.50)]),
        (10, "孙雨澄", 109, "项目交付部", "华东交付团队出差移动电源领用", "2026-12-24", "DRAFT", [(9008, "移动电源", "个", 2, 129.00)]),
        (12, "郑雅宁", 111, "客户成功部", "客户年度回访演示连接线领用", "2026-12-27", "PENDING", [(9005, "演示用 HDMI 线", "根", 2, 50.00)]),
    ]
    csr_rows, csri_rows = [], []
    csri_id = 98305001
    for idx, (uid, uname, did, dname, purp, adate, st, items) in enumerate(csr_specs, 1):
        rid = 98300000 + idx
        total_amt = round(sum(q * p for _, _, _, q, p in items), 2)
        csr_rows.append((
            rid, 100000, f"CSR202612{idx + 10:04d}", uid, uname, did, dname, purp, adate, total_amt,
            0.00, 0.00, st, f"ENRICH-CSR-{idx:03d}", f"RAW:SHA2('enrich-csr-{idx}',256)", 0, 0,
            "admin", f"{adate} 09:30:00", "admin", f"{adate} 10:30:00"
        ))
        for s_idx, (cid, cname, unit, qty, price) in enumerate(items, 1):
            csri_rows.append((
                csri_id, 100000, rid, cid, cname, unit, qty, qty if st == "APPROVED" else 0,
                0, 0, price, round(qty * price, 2), 0.00, 0.00, s_idx, 0,
                "admin", f"{adate} 09:30:00", "admin", f"{adate} 09:30:00"
            ))
            csri_id += 1
    out.append(_insert(
        "oa_consumable_request",
        ["request_id", "tenant_id", "request_no", "applicant_id", "applicant_name", "dept_id", "dept_name",
         "purpose", "apply_date", "total_amount", "issued_amount", "returned_amount", "status",
         "create_key", "create_hash", "deleted", "version", "create_by", "create_time", "update_by", "update_time"],
        csr_rows, ignore=True
    ))
    out.append(_insert(
        "oa_consumable_request_item",
        ["item_id", "tenant_id", "request_id", "consumable_id", "consumable_name", "unit",
         "apply_quantity", "approved_quantity", "issued_quantity", "returned_quantity",
         "unit_price", "amount", "issued_amount", "returned_amount", "sort_no", "version",
         "create_by", "create_time", "update_by", "update_time"],
        csri_rows, ignore=True
    ))

    # 15. System BI Dashboards, Charts & Items (referencing guaranteed 07 dataset_id=32700001 CRM_FUNNEL)
    out.append(_insert(
        "sys_report_dashboard",
        ["dashboard_id", "tenant_id", "dashboard_name", "owner_id", "owner_dept_id", "share_scope",
         "remark", "deleted", "version", "create_by", "create_time", "update_by", "update_time"],
        [
            (98400001, 100000, "经营分析与漏斗总览看板", 1, 100, "TENANT", "汇集商机阶段转化、部门管道金额与加权预测指标", 0, 0, "admin", "2026-12-10 09:00:00", "admin", "2026-12-20 09:00:00"),
            (98400002, 100000, "销售团队业绩预测看板", 1, 100, "DEPT", "按销售负责人维度追踪在手商机金额与赢单加权预测", 0, 0, "admin", "2026-12-12 09:00:00", "admin", "2026-12-20 09:00:00"),
        ], ignore=True
    ))
    charts = [
        (98401001, "各阶段商机预期金额对比", "BAR", '["STAGE"]', '[{"field":"EXPECTED_AMOUNT","aggregate":"SUM"}]', "TENANT"),
        (98401002, "商机阶段占比分布", "PIE", '["STAGE"]', '[{"field":"OPPORTUNITY_COUNT","aggregate":"COUNT"}]', "TENANT"),
        (98401003, "各部门商机加权预测金额", "BAR", '["DEPARTMENT"]', '[{"field":"WEIGHTED_AMOUNT","aggregate":"SUM"}]', "TENANT"),
        (98401004, "销售负责人商机管道金额排行", "BAR", '["OWNER"]', '[{"field":"EXPECTED_AMOUNT","aggregate":"SUM"}]', "DEPT"),
        (98401005, "销售负责人商机数量明细表", "TABLE", '["OWNER"]', '[{"field":"OPPORTUNITY_COUNT","aggregate":"COUNT"},{"field":"WEIGHTED_AMOUNT","aggregate":"SUM"}]', "DEPT"),
    ]
    out.append(_insert(
        "sys_report_chart",
        ["chart_id", "tenant_id", "dataset_id", "chart_name", "chart_type", "dimensions", "measures",
         "limit_rows", "owner_id", "owner_dept_id", "share_scope", "deleted", "version",
         "create_by", "create_time", "update_by", "update_time"],
        [(cid, 100000, 32700001, cname, ctype, dims, meas, 50, 1, 100, scope, 0, 0,
          "admin", "2026-12-10 09:30:00", "admin", "2026-12-20 09:30:00")
         for cid, cname, ctype, dims, meas, scope in charts],
        ignore=True
    ))
    out.append(_insert(
        "sys_report_dashboard_item",
        ["item_id", "tenant_id", "dashboard_id", "chart_id", "grid_x", "grid_y", "grid_w", "grid_h",
         "create_by", "create_time", "update_by", "update_time"],
        [
            (98402001, 100000, 32500001, 98401001, 6, 0, 6, 4, "admin", "2026-12-10 10:00:00", "admin", "2026-12-10 10:00:00"),
            (98402002, 100000, 98400001, 98401001, 0, 0, 6, 4, "admin", "2026-12-10 10:00:00", "admin", "2026-12-10 10:00:00"),
            (98402003, 100000, 98400001, 98401002, 6, 0, 6, 4, "admin", "2026-12-10 10:00:00", "admin", "2026-12-10 10:00:00"),
            (98402004, 100000, 98400001, 98401003, 0, 4, 12, 4, "admin", "2026-12-10 10:00:00", "admin", "2026-12-10 10:00:00"),
            (98402005, 100000, 98400002, 98401004, 0, 0, 6, 4, "admin", "2026-12-12 10:00:00", "admin", "2026-12-12 10:00:00"),
            (98402006, 100000, 98400002, 98401005, 6, 0, 6, 4, "admin", "2026-12-12 10:00:00", "admin", "2026-12-12 10:00:00"),
        ], ignore=True
    ))

    # 16. System Portal Users (5 more, strictly matching contact.customer_id for portal_contact_customer invariant!)
    portal_specs = [
        (8801, 8801, "portal_jyg_han", "han.director@example.invalid", "13910008801", "ACTIVE"),
        (8802, 8802, "portal_liantuo_shao", "shao.manager@example.invalid", "13910008802", "ACTIVE"),
        (8803, 8803, "portal_qiheng_luo", "luo.ceo@example.invalid", "13910008803", "PENDING_ACTIVATION"),
        (2700002, 2800002, "portal_nanfang_wang", "wang.nf@example.invalid", "13910008804", "ACTIVE"),
        (2700003, 2800003, "portal_beichen_zhang", "zhang.bc@example.invalid", "13910008805", "DISABLED"),
    ]
    out.append(_insert(
        "sys_portal_user",
        ["portal_user_id", "tenant_id", "user_type", "ref_biz_type", "ref_biz_id", "customer_id",
         "login_account", "email", "phone", "status", "deleted", "version",
         "create_by", "create_time", "update_by", "update_time"],
        [(98410000 + idx, 100000, "CUSTOMER_CONTACT", "CRM_CONTACT", cid, cust_id, acct, mail, phone, st,
          0, 0, "admin", f"2026-12-{10 + idx:02d} 09:00:00", "admin", f"2026-12-{15 + idx:02d} 09:00:00")
         for idx, (cid, cust_id, acct, mail, phone, st) in enumerate(portal_specs, 1)],
        ignore=True
    ))

    # 17. Workflow Form Drafts (5 more for admin user_id=1, matching wf_process_definition.form_id!) & Agent Settings
    draft_specs = [
        ("001", "采购申请审批", "研发部测试服务器采购申请（草稿）", '{"f1":"研发部测试服务器采购","f2":"2026-12-26","f3":48000,"f4":"待补充三家供应商比价单"}'),
        ("002", "费用报销审批", "华东大客户拜访差旅费报销（草稿）", '{"f1":"华东客户拜访差旅报销","f2":"2026-12-27","f3":3680,"f4":"高铁票与酒店电子发票待补传"}'),
        ("003", "合同用印审批", "景曜科技年度续约合同用印（草稿）", '{"f1":"景曜科技年度续约合同","f2":"2026-12-28","f3":368000,"f4":"法务复审条款已定稿"}'),
        ("004", "员工请假审批", "2027 元旦后年假调休申请（草稿）", '{"f1":"年假休假申请","f2":"2027-01-06","f3":2,"f4":"项目交付交接人已确认"}'),
        ("005", "加班申请审批", "年末版本发布保障加班申请（草稿）", '{"f1":"年末版本发布加班","f2":"2026-12-30","f3":4,"f4":"线上回归与监控值守"}'),
    ]
    out.append(_insert(
        "wf_form_draft",
        ["draft_id", "tenant_id", "definition_id", "definition_name", "form_id", "user_id", "title",
         "form_data", "node_assignees", "definition_snapshot_hash", "lock_version", "last_save_time",
         "expire_time", "create_by", "create_time", "update_by", "update_time"],
        [(f"enrich_t00_wf_draft_{code}", 100000, f"demo50_t00_wf_process_definition_{code}_definition_id",
          dname, f"demo50_t00_wf_form_definition_{code}_form_id", 1, title, fdata, "{}",
          f"RAW:SHA2('enrich-draft-{code}',256)", 1, "2026-12-28 16:00:00", "2027-01-28 16:00:00",
          "admin", "2026-12-28 16:00:00", "admin", "2026-12-28 16:00:00")
         for code, dname, title, fdata in draft_specs],
        ignore=True
    ))
    agent_specs = [
        ("001", 1, 2, "AGENT", "2027-01-04 09:00:00", "2027-01-08 18:00:00", "元旦后华东大客户拜访期间委托李经理代审常规OA流程", "ACTIVE"),
        ("002", 2, 10, "AGENT", "2026-12-28 09:00:00", "2027-01-03 18:00:00", "年底项目交付现场督导期间委托孙雨澄代审", "ACTIVE"),
        ("003", 3, 4, "DELEGATE", "2026-12-20 09:00:00", "2026-12-24 18:00:00", "年度税务审计培训期间代理费用初审", "EXPIRED"),
        ("004", 4, 1, "AGENT", "2027-01-11 09:00:00", "2027-01-15 18:00:00", "HR 峰会参会期间人事流程代理", "DISABLED"),
    ]
    out.append(_insert(
        "wf_agent_setting",
        ["setting_id", "tenant_id", "principal_user_id", "agent_user_id", "agent_mode", "definition_ids",
         "start_time", "end_time", "reason", "status", "version", "create_by", "create_time", "update_by", "update_time"],
        [(f"enrich_t00_wf_agent_{code}", 100000, puid, auid, mode, "[]", st, et, rsn, status, 0,
          "admin", "2026-12-20 10:00:00", "admin", "2026-12-20 10:00:00")
         for code, puid, auid, mode, st, et, rsn, status in agent_specs],
        ignore=True
    ))

    # 18. Clean plain-text internal inbox messages for admin (receiver_id=1) across all categories (zero raw HTML!)
    msg_specs = [
        (98500001, "TODO", "CONTRACT", 9201, "合同用印审批待办提醒", "景曜科技年度续约合同（¥368,000.00）已完成法务复核，请前往审批中心处理终审节点。", "/workflow/tasks", 0, "2026-12-30 09:15:00"),
        (98500002, "TODO", "HR_OVERTIME", 98120002, "加班与调班审批待办", "您有 4 条员工加班申请与 2 条调班申请待审批，请在月末考勤封账前及时核准。", "/hr/attendance", 0, "2026-12-30 09:30:00"),
        (98500003, "CC", "PROJECT", 9302, "【抄送】苏州联拓制造二期交付立项已通过", "苏州联拓制造二期推广项目立项审批已由总经办终审通过，交付团队已启动 WBS 排期。", "/office/project", 0, "2026-12-29 16:40:00"),
        (98500004, "BIZ_REMINDER", "OA_TIMESHEET", 98020006, "本周项目工时填报提醒", "2026-12-28 至 2027-01-03 周期周工时单尚处草稿状态（已填报 24.0 小时），请在周五 18:00 前提交审批。", "/office/project/timesheets", 0, "2026-12-30 10:00:00"),
        (98500005, "ANNOUNCEMENT", "CONTRACT", 9201, "关于 2027 年元旦放假及节前安全巡检通知", "根据国家法定节假日安排，公司将于 2027 年 1 月 1 日至 1 月 3 日放假调休，请各部门做好值班排班与项目保障安排。", "/schedule", 1, "2026-12-28 11:00:00"),
        (98500006, "SYSTEM", "EMPLOYEE", 1, "2026 年 12 月考勤封账与薪资核算窗口开启", "12 月份考勤申诉与加班核准截止时间为 12 月 31 日 18:00，请各部门主管及时复核。", "/hr/overview", 1, "2026-12-27 14:20:00"),
    ]
    out.append(_insert(
        "sys_message_record",
        ["record_id", "tenant_id", "trace_id", "template_code", "channel_type", "receiver_type",
         "receiver_id", "receiver_name", "title", "content", "message_category", "biz_type",
         "biz_id", "link_url", "send_status", "retry_count", "send_time", "read_flag",
         "read_time", "create_by", "create_time", "update_by", "update_time"],
        [(mid, 100000, f"enrich-msg-{mid}", "SYS_INBOX_NOTICE", "INTERNAL", "USER",
          1, "Admin", title, content, cat, btype, bid, link, "SUCCESS", 0, stime, rflag,
          stime if rflag else None, "system", stime, "system", stime)
         for mid, cat, btype, bid, title, content, link, rflag, stime in msg_specs],
        ignore=True
    ))

    out.append("-- === END TENANT0 ENRICHMENT ===")
    return "\n".join(out)


if __name__ == "__main__":
    print(sql())
