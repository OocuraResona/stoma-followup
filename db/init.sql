-- ============================================================================
-- 重医附一院肠外科造口术后随访系统 — 数据库初始化脚本 (MySQL 8.0+ / InnoDB)
-- 作者：罗灿（249971123 / 24软工14班）
-- 对齐基线：《架构和系统设计》《系统设计说明书》定稿版（单院单科室 35 张表）
-- ============================================================================

CREATE DATABASE IF NOT EXISTS `stoma_followup`
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_0900_ai_ci;

USE `stoma_followup`;
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- 清理旧表（按外键逆序）
DROP TABLE IF EXISTS `t_patient_grant`;
DROP TABLE IF EXISTS `t_report`;
DROP TABLE IF EXISTS `t_response`;
DROP TABLE IF EXISTS `t_invitation`;
DROP TABLE IF EXISTS `t_survey`;
DROP TABLE IF EXISTS `t_registration`;
DROP TABLE IF EXISTS `t_activity`;
DROP TABLE IF EXISTS `t_notice`;
DROP TABLE IF EXISTS `t_ticket`;
DROP TABLE IF EXISTS `t_question`;
DROP TABLE IF EXISTS `t_prompt`;
DROP TABLE IF EXISTS `t_source`;
DROP TABLE IF EXISTS `t_knowledge`;
DROP TABLE IF EXISTS `t_push`;
DROP TABLE IF EXISTS `t_file`;
DROP TABLE IF EXISTS `t_article`;
DROP TABLE IF EXISTS `t_scale_record`;
DROP TABLE IF EXISTS `t_scale`;
DROP TABLE IF EXISTS `t_result`;
DROP TABLE IF EXISTS `t_attempt`;
DROP TABLE IF EXISTS `t_followup_plan`;
DROP TABLE IF EXISTS `t_teaching`;
DROP TABLE IF EXISTS `t_surgery`;
DROP TABLE IF EXISTS `t_assessment`;
DROP TABLE IF EXISTS `t_audit`;
DROP TABLE IF EXISTS `t_method`;
DROP TABLE IF EXISTS `t_change`;
DROP TABLE IF EXISTS `t_binding`;
DROP TABLE IF EXISTS `t_bind_code`;
DROP TABLE IF EXISTS `t_patient`;
DROP TABLE IF EXISTS `t_staff`;
DROP TABLE IF EXISTS `t_session`;
DROP TABLE IF EXISTS `t_user`;
DROP TABLE IF EXISTS `t_role`;
DROP TABLE IF EXISTS `t_department`;

-- 01. 科室 / t_department
CREATE TABLE `t_department` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` VARCHAR(64) NOT NULL COMMENT '科室名称',
  `phone` VARCHAR(32) NOT NULL COMMENT '联系电话',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '0停用1启用',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_t_department_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='科室';

-- 02. 角色 / t_role
CREATE TABLE `t_role` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` VARCHAR(40) NOT NULL COMMENT '角色名',
  `scope` TINYINT NOT NULL COMMENT '0本人1主管患者2本科室',
  `menus` JSON NOT NULL COMMENT '菜单编码数组',
  `version` INT NOT NULL DEFAULT 1 COMMENT '权限版本',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '0停用1启用',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_t_role_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色';

-- 03. 账号 / t_user
CREATE TABLE `t_user` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `department_id` BIGINT NOT NULL COMMENT '科室编号',
  `role_id` BIGINT NOT NULL COMMENT '角色编号',
  `username` VARCHAR(64) NOT NULL COMMENT '登录名',
  `password_hash` VARCHAR(100) NOT NULL COMMENT 'BCrypt散列',
  `failures` INT NOT NULL DEFAULT 0 COMMENT '连续失败次数',
  `locked_until` DATETIME NULL DEFAULT NULL COMMENT '锁定截止时间',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '0停用1启用',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_user_department_id` (`department_id`),
  CONSTRAINT `fk_t_user_department_id` FOREIGN KEY (`department_id`) REFERENCES `t_department` (`id`),
  KEY `idx_t_user_role_id` (`role_id`),
  CONSTRAINT `fk_t_user_role_id` FOREIGN KEY (`role_id`) REFERENCES `t_role` (`id`),
  UNIQUE KEY `uk_t_user_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='账号';

-- 04. 登录会话 / t_session
CREATE TABLE `t_session` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` BIGINT NOT NULL COMMENT '账号编号',
  `digest` VARCHAR(64) NOT NULL COMMENT '令牌摘要',
  `expires_at` DATETIME NOT NULL COMMENT '过期时间',
  `revoked_at` DATETIME NULL DEFAULT NULL COMMENT '注销时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_session_user_id` (`user_id`),
  CONSTRAINT `fk_t_session_user_id` FOREIGN KEY (`user_id`) REFERENCES `t_user` (`id`),
  UNIQUE KEY `uk_t_session_digest` (`digest`),
  KEY `idx_t_session_expires_at` (`expires_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='登录会话';

-- 05. 医护 / t_staff
CREATE TABLE `t_staff` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` BIGINT NOT NULL COMMENT '账号编号',
  `department_id` BIGINT NOT NULL COMMENT '科室编号',
  `name` VARCHAR(40) NOT NULL COMMENT '姓名',
  `title` VARCHAR(40) NOT NULL COMMENT '职称',
  `phone` VARCHAR(128) NOT NULL COMMENT '联系电话密文',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '0停用1启用',
  `staff_no` VARCHAR(32) NOT NULL COMMENT '工号',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_t_staff_user_id` (`user_id`),
  CONSTRAINT `fk_t_staff_user_id` FOREIGN KEY (`user_id`) REFERENCES `t_user` (`id`),
  KEY `idx_t_staff_department_id` (`department_id`),
  CONSTRAINT `fk_t_staff_department_id` FOREIGN KEY (`department_id`) REFERENCES `t_department` (`id`),
  UNIQUE KEY `uk_t_staff_staff_no` (`staff_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='医护';

-- 06. 患者档案 / t_patient
CREATE TABLE `t_patient` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `department_id` BIGINT NOT NULL COMMENT '科室编号',
  `user_id` BIGINT NULL DEFAULT NULL COMMENT '账号编号',
  `file_no` VARCHAR(32) NOT NULL COMMENT '档案号',
  `creator_staff_id` BIGINT NOT NULL COMMENT '建档医护编号',
  `hospital_no` VARCHAR(40) NOT NULL COMMENT '住院号',
  `name` VARCHAR(40) NOT NULL COMMENT '姓名',
  `phone` VARCHAR(128) NOT NULL COMMENT '电话密文',
  `family_contact` VARCHAR(80) NULL DEFAULT NULL COMMENT '紧急联系人及关系',
  `family_phone` VARCHAR(128) NULL DEFAULT NULL COMMENT '家属电话密文',
  `birth` DATE NULL DEFAULT NULL COMMENT '出生日期',
  `gender` TINYINT NOT NULL DEFAULT 0 COMMENT '0未知1男2女',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '0停用1启用',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_patient_department_id` (`department_id`),
  CONSTRAINT `fk_t_patient_department_id` FOREIGN KEY (`department_id`) REFERENCES `t_department` (`id`),
  UNIQUE KEY `uk_t_patient_user_id` (`user_id`),
  CONSTRAINT `fk_t_patient_user_id` FOREIGN KEY (`user_id`) REFERENCES `t_user` (`id`),
  UNIQUE KEY `uk_t_patient_file_no` (`file_no`),
  KEY `idx_t_patient_creator_staff_id` (`creator_staff_id`),
  CONSTRAINT `fk_t_patient_creator_staff_id` FOREIGN KEY (`creator_staff_id`) REFERENCES `t_staff` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='患者档案';

-- 07. 绑定码 / t_bind_code
CREATE TABLE `t_bind_code` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `patient_id` BIGINT NOT NULL COMMENT '患者档案编号',
  `staff_id` BIGINT NOT NULL COMMENT '医护编号',
  `digest` VARCHAR(64) NOT NULL COMMENT '码摘要',
  `expires_at` DATETIME NOT NULL COMMENT '签发后24小时',
  `state` TINYINT NOT NULL DEFAULT 0 COMMENT '0有效1已用2作废3过期',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_bind_code_patient_id` (`patient_id`),
  CONSTRAINT `fk_t_bind_code_patient_id` FOREIGN KEY (`patient_id`) REFERENCES `t_patient` (`id`),
  KEY `idx_t_bind_code_staff_id` (`staff_id`),
  CONSTRAINT `fk_t_bind_code_staff_id` FOREIGN KEY (`staff_id`) REFERENCES `t_staff` (`id`),
  UNIQUE KEY `uk_t_bind_code_digest` (`digest`),
  KEY `idx_t_bind_code_expires_at` (`expires_at`),
  KEY `idx_t_bind_code_state` (`state`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='绑定码';

-- 08. 主管关系 / t_binding
CREATE TABLE `t_binding` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `patient_id` BIGINT NOT NULL COMMENT '患者档案编号',
  `staff_id` BIGINT NOT NULL COMMENT '医护编号',
  `started_at` DATETIME NOT NULL COMMENT '关联生效时间',
  `ended_at` DATETIME NULL DEFAULT NULL COMMENT '关闭时间',
  `active_slot` TINYINT NULL DEFAULT NULL COMMENT '1有效，关闭后置空',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_binding_patient_id` (`patient_id`),
  CONSTRAINT `fk_t_binding_patient_id` FOREIGN KEY (`patient_id`) REFERENCES `t_patient` (`id`),
  KEY `idx_t_binding_staff_id` (`staff_id`),
  CONSTRAINT `fk_t_binding_staff_id` FOREIGN KEY (`staff_id`) REFERENCES `t_staff` (`id`),
  UNIQUE KEY `uk_binding_patient_active` (`patient_id`, `active_slot`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='主管关系';

-- 09. 变更申请 / t_change
CREATE TABLE `t_change` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `binding_id` BIGINT NOT NULL COMMENT '主管关系编号',
  `target_staff_id` BIGINT NULL DEFAULT NULL COMMENT '接收医护编号',
  `reviewer_id` BIGINT NULL DEFAULT NULL COMMENT '审核账号编号',
  `kind` TINYINT NOT NULL COMMENT '0改绑1解绑',
  `reason` VARCHAR(240) NOT NULL COMMENT '申请原因',
  `state` TINYINT NOT NULL DEFAULT 0 COMMENT '0待审1批准2驳回',
  `opinion` VARCHAR(240) NULL DEFAULT NULL COMMENT '审批意见',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_change_binding_id` (`binding_id`),
  CONSTRAINT `fk_t_change_binding_id` FOREIGN KEY (`binding_id`) REFERENCES `t_binding` (`id`),
  KEY `idx_t_change_target_staff_id` (`target_staff_id`),
  CONSTRAINT `fk_t_change_target_staff_id` FOREIGN KEY (`target_staff_id`) REFERENCES `t_staff` (`id`),
  KEY `idx_t_change_reviewer_id` (`reviewer_id`),
  CONSTRAINT `fk_t_change_reviewer_id` FOREIGN KEY (`reviewer_id`) REFERENCES `t_user` (`id`),
  KEY `idx_t_change_state` (`state`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='变更申请';

-- 10. 随访方式 / t_method
CREATE TABLE `t_method` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` VARCHAR(40) NOT NULL COMMENT '方式名称',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '0停用1启用',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_t_method_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='随访方式';

-- 11. 操作日志 / t_audit
CREATE TABLE `t_audit` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` BIGINT NOT NULL COMMENT '账号编号',
  `event` VARCHAR(60) NOT NULL COMMENT '操作类型',
  `object_ref` VARCHAR(100) NOT NULL COMMENT '对象类型及编号',
  `request_no` VARCHAR(64) NOT NULL COMMENT '请求号',
  `detail` JSON NOT NULL COMMENT '变更摘要及原因',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_audit_user_id` (`user_id`),
  CONSTRAINT `fk_t_audit_user_id` FOREIGN KEY (`user_id`) REFERENCES `t_user` (`id`),
  KEY `idx_t_audit_request_no` (`request_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='操作日志';

-- 12. 访前评估 / t_assessment
CREATE TABLE `t_assessment` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `patient_id` BIGINT NOT NULL COMMENT '患者档案编号',
  `staff_id` BIGINT NOT NULL COMMENT '医护编号',
  `items` JSON NOT NULL COMMENT '造口、自护和照护支持',
  `opinion` VARCHAR(500) NOT NULL COMMENT '评估意见',
  `assessed_at` DATETIME NOT NULL COMMENT '评估时间',
  `version` INT NOT NULL DEFAULT 1 COMMENT '评估版本号',
  `revision_reason` VARCHAR(240) NULL DEFAULT NULL COMMENT '修订原因',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_assessment_patient_id` (`patient_id`),
  CONSTRAINT `fk_t_assessment_patient_id` FOREIGN KEY (`patient_id`) REFERENCES `t_patient` (`id`),
  KEY `idx_t_assessment_staff_id` (`staff_id`),
  CONSTRAINT `fk_t_assessment_staff_id` FOREIGN KEY (`staff_id`) REFERENCES `t_staff` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='访前评估';

-- 13. 手术记录 / t_surgery
CREATE TABLE `t_surgery` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `patient_id` BIGINT NOT NULL COMMENT '患者档案编号',
  `staff_id` BIGINT NOT NULL COMMENT '医护编号',
  `stoma_type` VARCHAR(40) NOT NULL COMMENT '造口类型',
  `diagnosis` VARCHAR(100) NOT NULL COMMENT '病种',
  `op_date` DATE NOT NULL COMMENT '手术日期',
  `discharge_date` DATE NOT NULL COMMENT '出院日期',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_surgery_patient_id` (`patient_id`),
  CONSTRAINT `fk_t_surgery_patient_id` FOREIGN KEY (`patient_id`) REFERENCES `t_patient` (`id`),
  KEY `idx_t_surgery_staff_id` (`staff_id`),
  CONSTRAINT `fk_t_surgery_staff_id` FOREIGN KEY (`staff_id`) REFERENCES `t_staff` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='手术记录';

-- 14. 出院宣教 / t_teaching
CREATE TABLE `t_teaching` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `patient_id` BIGINT NOT NULL COMMENT '患者档案编号',
  `staff_id` BIGINT NOT NULL COMMENT '医护编号',
  `taught_on` DATE NOT NULL COMMENT '宣教日期',
  `topic` VARCHAR(100) NOT NULL COMMENT '宣教主题',
  `mastery` VARCHAR(240) NOT NULL COMMENT '患者掌握情况',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_teaching_patient_id` (`patient_id`),
  CONSTRAINT `fk_t_teaching_patient_id` FOREIGN KEY (`patient_id`) REFERENCES `t_patient` (`id`),
  KEY `idx_t_teaching_staff_id` (`staff_id`),
  CONSTRAINT `fk_t_teaching_staff_id` FOREIGN KEY (`staff_id`) REFERENCES `t_staff` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='出院宣教';

-- 15. 随访计划 / t_followup_plan
CREATE TABLE `t_followup_plan` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `surgery_id` BIGINT NOT NULL COMMENT '手术记录编号',
  `staff_id` BIGINT NOT NULL COMMENT '医护编号',
  `offset_days` SMALLINT NOT NULL COMMENT '0、7、30、90、180',
  `plan_date` DATE NOT NULL COMMENT '原计划日',
  `state` TINYINT NOT NULL DEFAULT 0 COMMENT '0待访1到期2已完成3逾期4暂停',
  `adjust_reason` VARCHAR(240) NULL DEFAULT NULL COMMENT '排期调整原因',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_followup_plan_surgery_id` (`surgery_id`),
  CONSTRAINT `fk_t_followup_plan_surgery_id` FOREIGN KEY (`surgery_id`) REFERENCES `t_surgery` (`id`),
  KEY `idx_t_followup_plan_staff_id` (`staff_id`),
  CONSTRAINT `fk_t_followup_plan_staff_id` FOREIGN KEY (`staff_id`) REFERENCES `t_staff` (`id`),
  KEY `idx_t_followup_plan_plan_date` (`plan_date`),
  KEY `idx_t_followup_plan_state` (`state`),
  UNIQUE KEY `uk_plan_surgery_offset` (`surgery_id`, `offset_days`),
  KEY `idx_plan_staff_state_date` (`staff_id`, `state`, `plan_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='随访计划';

-- 16. 联系记录 / t_attempt
CREATE TABLE `t_attempt` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `followup_plan_id` BIGINT NOT NULL COMMENT '随访计划编号',
  `staff_id` BIGINT NOT NULL COMMENT '医护编号',
  `method_id` BIGINT NOT NULL COMMENT '随访方式编号',
  `contacted_at` DATETIME NOT NULL COMMENT '实际联系时间',
  `reached` TINYINT NOT NULL COMMENT '0未接通1已接通',
  `retry_at` DATETIME NULL DEFAULT NULL COMMENT '下次联系时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_attempt_followup_plan_id` (`followup_plan_id`),
  CONSTRAINT `fk_t_attempt_followup_plan_id` FOREIGN KEY (`followup_plan_id`) REFERENCES `t_followup_plan` (`id`),
  KEY `idx_t_attempt_staff_id` (`staff_id`),
  CONSTRAINT `fk_t_attempt_staff_id` FOREIGN KEY (`staff_id`) REFERENCES `t_staff` (`id`),
  KEY `idx_t_attempt_method_id` (`method_id`),
  CONSTRAINT `fk_t_attempt_method_id` FOREIGN KEY (`method_id`) REFERENCES `t_method` (`id`),
  KEY `idx_t_attempt_contacted_at` (`contacted_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='联系记录';

-- 17. 随访结果 / t_result
CREATE TABLE `t_result` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `attempt_id` BIGINT NOT NULL COMMENT '联系记录编号',
  `process` TEXT NOT NULL COMMENT '随访过程',
  `outcome` TEXT NOT NULL COMMENT '随访结论',
  `late_reason` VARCHAR(240) NULL DEFAULT NULL COMMENT '补录原因',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_t_result_attempt_id` (`attempt_id`),
  CONSTRAINT `fk_t_result_attempt_id` FOREIGN KEY (`attempt_id`) REFERENCES `t_attempt` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='随访结果';

-- 18. 量表版本 / t_scale
CREATE TABLE `t_scale` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `department_id` BIGINT NOT NULL COMMENT '科室编号',
  `code` VARCHAR(24) NOT NULL COMMENT '量表编号',
  `version` VARCHAR(24) NOT NULL COMMENT '版本号',
  `name` VARCHAR(100) NOT NULL COMMENT '量表名称',
  `items` JSON NOT NULL COMMENT '题号、选项及题型',
  `rules` JSON NOT NULL COMMENT '各维度计分与反向题',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '0停用1启用',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_scale_department_id` (`department_id`),
  CONSTRAINT `fk_t_scale_department_id` FOREIGN KEY (`department_id`) REFERENCES `t_department` (`id`),
  UNIQUE KEY `uk_scale_dept_code_ver` (`department_id`, `code`, `version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='量表版本';

-- 19. 量表记录 / t_scale_record
CREATE TABLE `t_scale_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `attempt_id` BIGINT NOT NULL COMMENT '联系记录编号',
  `scale_id` BIGINT NOT NULL COMMENT '量表版本编号',
  `reason` VARCHAR(240) NOT NULL COMMENT '选表原因',
  `answers` JSON NOT NULL COMMENT '各题原始答案',
  `scores` JSON NULL DEFAULT NULL COMMENT '维度分，定性表为空',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_scale_record_attempt_id` (`attempt_id`),
  CONSTRAINT `fk_t_scale_record_attempt_id` FOREIGN KEY (`attempt_id`) REFERENCES `t_attempt` (`id`),
  KEY `idx_t_scale_record_scale_id` (`scale_id`),
  CONSTRAINT `fk_t_scale_record_scale_id` FOREIGN KEY (`scale_id`) REFERENCES `t_scale` (`id`),
  UNIQUE KEY `uk_scale_record_attempt_scale` (`attempt_id`, `scale_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='量表记录';

-- 20. 宣教资料 / t_article
CREATE TABLE `t_article` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `department_id` BIGINT NOT NULL COMMENT '科室编号',
  `topic` VARCHAR(60) NOT NULL COMMENT '主题',
  `title` VARCHAR(120) NOT NULL COMMENT '标题',
  `body` TEXT NOT NULL COMMENT '正文',
  `state` TINYINT NOT NULL DEFAULT 0 COMMENT '0草稿1发布2撤回',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '0正常1删除',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_article_department_id` (`department_id`),
  CONSTRAINT `fk_t_article_department_id` FOREIGN KEY (`department_id`) REFERENCES `t_department` (`id`),
  KEY `idx_t_article_state` (`state`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='宣教资料';

-- 21. 资料附件 / t_file
CREATE TABLE `t_file` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `article_id` BIGINT NULL DEFAULT NULL COMMENT '宣教资料编号',
  `user_id` BIGINT NOT NULL COMMENT '账号编号',
  `path` VARCHAR(255) NOT NULL COMMENT '私有存储路径',
  `mime` VARCHAR(80) NOT NULL COMMENT '媒体类型',
  `size_bytes` BIGINT NOT NULL COMMENT '文件字节数',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_file_article_id` (`article_id`),
  CONSTRAINT `fk_t_file_article_id` FOREIGN KEY (`article_id`) REFERENCES `t_article` (`id`),
  KEY `idx_t_file_user_id` (`user_id`),
  CONSTRAINT `fk_t_file_user_id` FOREIGN KEY (`user_id`) REFERENCES `t_user` (`id`),
  UNIQUE KEY `uk_t_file_path` (`path`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='资料附件';

-- 22. 资料推送 / t_push
CREATE TABLE `t_push` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `article_id` BIGINT NOT NULL COMMENT '宣教资料编号',
  `staff_id` BIGINT NOT NULL COMMENT '医护编号',
  `patient_id` BIGINT NOT NULL COMMENT '患者档案编号',
  `read_at` DATETIME NULL DEFAULT NULL COMMENT '首次阅读时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_push_article_id` (`article_id`),
  CONSTRAINT `fk_t_push_article_id` FOREIGN KEY (`article_id`) REFERENCES `t_article` (`id`),
  KEY `idx_t_push_staff_id` (`staff_id`),
  CONSTRAINT `fk_t_push_staff_id` FOREIGN KEY (`staff_id`) REFERENCES `t_staff` (`id`),
  KEY `idx_t_push_patient_id` (`patient_id`),
  CONSTRAINT `fk_t_push_patient_id` FOREIGN KEY (`patient_id`) REFERENCES `t_patient` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='资料推送';

-- 23. 知识版本 / t_knowledge
CREATE TABLE `t_knowledge` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `department_id` BIGINT NOT NULL COMMENT '科室编号',
  `reviewer_id` BIGINT NOT NULL COMMENT '审核账号编号',
  `version` VARCHAR(24) NOT NULL COMMENT '知识版本',
  `review` VARCHAR(240) NOT NULL COMMENT '复核意见',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '0停用1启用',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_knowledge_department_id` (`department_id`),
  CONSTRAINT `fk_t_knowledge_department_id` FOREIGN KEY (`department_id`) REFERENCES `t_department` (`id`),
  KEY `idx_t_knowledge_reviewer_id` (`reviewer_id`),
  CONSTRAINT `fk_t_knowledge_reviewer_id` FOREIGN KEY (`reviewer_id`) REFERENCES `t_user` (`id`),
  UNIQUE KEY `uk_knowledge_dept_ver` (`department_id`, `version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='知识版本';

-- 24. 知识来源 / t_source
CREATE TABLE `t_source` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `knowledge_id` BIGINT NOT NULL COMMENT '知识版本编号',
  `article_id` BIGINT NOT NULL COMMENT '宣教资料编号',
  `snapshot` TEXT NOT NULL COMMENT '已审核内容快照',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_source_knowledge_id` (`knowledge_id`),
  CONSTRAINT `fk_t_source_knowledge_id` FOREIGN KEY (`knowledge_id`) REFERENCES `t_knowledge` (`id`),
  KEY `idx_t_source_article_id` (`article_id`),
  CONSTRAINT `fk_t_source_article_id` FOREIGN KEY (`article_id`) REFERENCES `t_article` (`id`),
  UNIQUE KEY `uk_source_kb_article` (`knowledge_id`, `article_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='知识来源';

-- 25. 提示词 / t_prompt
CREATE TABLE `t_prompt` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `department_id` BIGINT NOT NULL COMMENT '科室编号',
  `version` VARCHAR(24) NOT NULL COMMENT '提示词版本',
  `body` TEXT NOT NULL COMMENT '提示词正文',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '0停用1启用',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_prompt_department_id` (`department_id`),
  CONSTRAINT `fk_t_prompt_department_id` FOREIGN KEY (`department_id`) REFERENCES `t_department` (`id`),
  UNIQUE KEY `uk_prompt_dept_ver` (`department_id`, `version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='提示词';

-- 26. 智能问答 / t_question
CREATE TABLE `t_question` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `patient_id` BIGINT NOT NULL COMMENT '患者档案编号',
  `knowledge_id` BIGINT NULL DEFAULT NULL COMMENT '知识版本编号',
  `prompt_id` BIGINT NULL DEFAULT NULL COMMENT '提示词编号',
  `thread_no` VARCHAR(40) NOT NULL COMMENT '会话号',
  `content` TEXT NOT NULL COMMENT '脱敏问题',
  `answer` TEXT NOT NULL COMMENT '答复内容',
  `answered_at` DATETIME NOT NULL COMMENT '答复时间',
  `mode` TINYINT NOT NULL COMMENT '0模拟1模型2转人工3固定提示',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_question_patient_id` (`patient_id`),
  CONSTRAINT `fk_t_question_patient_id` FOREIGN KEY (`patient_id`) REFERENCES `t_patient` (`id`),
  KEY `idx_t_question_knowledge_id` (`knowledge_id`),
  CONSTRAINT `fk_t_question_knowledge_id` FOREIGN KEY (`knowledge_id`) REFERENCES `t_knowledge` (`id`),
  KEY `idx_t_question_prompt_id` (`prompt_id`),
  CONSTRAINT `fk_t_question_prompt_id` FOREIGN KEY (`prompt_id`) REFERENCES `t_prompt` (`id`),
  KEY `idx_t_question_thread_no` (`thread_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='智能问答';

-- 27. 人工咨询 / t_ticket
CREATE TABLE `t_ticket` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `patient_id` BIGINT NOT NULL COMMENT '患者档案编号',
  `staff_id` BIGINT NOT NULL COMMENT '医护编号',
  `question_id` BIGINT NULL DEFAULT NULL COMMENT '智能问答编号',
  `content` TEXT NOT NULL COMMENT '申请内容',
  `state` TINYINT NOT NULL DEFAULT 0 COMMENT '0待受理1已受理2已答复3已结束',
  `accepted_at` DATETIME NULL DEFAULT NULL COMMENT '受理时间',
  `reply` TEXT NULL DEFAULT NULL COMMENT '答复内容',
  `replied_at` DATETIME NULL DEFAULT NULL COMMENT '答复时间',
  `closed_at` DATETIME NULL DEFAULT NULL COMMENT '结束时间',
  `transfer_log` JSON NULL DEFAULT NULL COMMENT '历次转派轨迹',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_ticket_patient_id` (`patient_id`),
  CONSTRAINT `fk_t_ticket_patient_id` FOREIGN KEY (`patient_id`) REFERENCES `t_patient` (`id`),
  KEY `idx_t_ticket_staff_id` (`staff_id`),
  CONSTRAINT `fk_t_ticket_staff_id` FOREIGN KEY (`staff_id`) REFERENCES `t_staff` (`id`),
  KEY `idx_t_ticket_question_id` (`question_id`),
  CONSTRAINT `fk_t_ticket_question_id` FOREIGN KEY (`question_id`) REFERENCES `t_question` (`id`),
  KEY `idx_t_ticket_state` (`state`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='人工咨询';

-- 28. 消息提醒 / t_notice
CREATE TABLE `t_notice` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` BIGINT NOT NULL COMMENT '账号编号',
  `event_ref` VARCHAR(100) NOT NULL COMMENT '事件及轮次',
  `body` VARCHAR(240) NOT NULL COMMENT '提醒摘要',
  `state` TINYINT NOT NULL DEFAULT 0 COMMENT '0待送1成功2失败',
  `retries` INT NOT NULL DEFAULT 0 COMMENT '重试次数',
  `error_text` VARCHAR(200) NULL DEFAULT NULL COMMENT '失败原因',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_notice_user_id` (`user_id`),
  CONSTRAINT `fk_t_notice_user_id` FOREIGN KEY (`user_id`) REFERENCES `t_user` (`id`),
  KEY `idx_t_notice_state` (`state`),
  UNIQUE KEY `uk_notice_user_event` (`user_id`, `event_ref`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='消息提醒';

-- 29. 公益活动 / t_activity
CREATE TABLE `t_activity` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `department_id` BIGINT NOT NULL COMMENT '科室编号',
  `title` VARCHAR(120) NOT NULL COMMENT '活动名称',
  `starts_at` DATETIME NOT NULL COMMENT '计划开始时间',
  `capacity` INT NOT NULL COMMENT '名额上限',
  `actual_at` DATETIME NULL DEFAULT NULL COMMENT '实际开展时间',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '0停用1启用',
  `location` VARCHAR(120) NOT NULL COMMENT '活动地点',
  `signup_deadline` DATETIME NOT NULL COMMENT '报名截止时间',
  `summary` VARCHAR(500) NULL DEFAULT NULL COMMENT '活动小结',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_activity_department_id` (`department_id`),
  CONSTRAINT `fk_t_activity_department_id` FOREIGN KEY (`department_id`) REFERENCES `t_department` (`id`),
  KEY `idx_t_activity_signup_deadline` (`signup_deadline`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='公益活动';

-- 30. 活动报名 / t_registration
CREATE TABLE `t_registration` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `activity_id` BIGINT NOT NULL COMMENT '公益活动编号',
  `patient_id` BIGINT NOT NULL COMMENT '患者档案编号',
  `attended` TINYINT NOT NULL DEFAULT 0 COMMENT '0未登记1到场2缺席',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1已报名0已取消',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_registration_activity_id` (`activity_id`),
  CONSTRAINT `fk_t_registration_activity_id` FOREIGN KEY (`activity_id`) REFERENCES `t_activity` (`id`),
  KEY `idx_t_registration_patient_id` (`patient_id`),
  CONSTRAINT `fk_t_registration_patient_id` FOREIGN KEY (`patient_id`) REFERENCES `t_patient` (`id`),
  KEY `idx_t_registration_status` (`status`),
  UNIQUE KEY `uk_reg_activity_patient` (`activity_id`, `patient_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='活动报名';

-- 31. 问卷版本 / t_survey
CREATE TABLE `t_survey` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `department_id` BIGINT NOT NULL COMMENT '科室编号',
  `title` VARCHAR(120) NOT NULL COMMENT '问卷名称',
  `version` VARCHAR(24) NOT NULL COMMENT '版本号',
  `items` JSON NOT NULL COMMENT '题目与选项编号',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '0停用1启用',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_survey_department_id` (`department_id`),
  CONSTRAINT `fk_t_survey_department_id` FOREIGN KEY (`department_id`) REFERENCES `t_department` (`id`),
  UNIQUE KEY `uk_survey_dept_title_ver` (`department_id`, `title`, `version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='问卷版本';

-- 32. 问卷发放 / t_invitation
CREATE TABLE `t_invitation` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `survey_id` BIGINT NOT NULL COMMENT '问卷版本编号',
  `followup_plan_id` BIGINT NOT NULL COMMENT '随访计划编号',
  `staff_id` BIGINT NOT NULL COMMENT '医护编号',
  `sent_at` DATETIME NOT NULL COMMENT '实际发放时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_invitation_survey_id` (`survey_id`),
  CONSTRAINT `fk_t_invitation_survey_id` FOREIGN KEY (`survey_id`) REFERENCES `t_survey` (`id`),
  KEY `idx_t_invitation_followup_plan_id` (`followup_plan_id`),
  CONSTRAINT `fk_t_invitation_followup_plan_id` FOREIGN KEY (`followup_plan_id`) REFERENCES `t_followup_plan` (`id`),
  KEY `idx_t_invitation_staff_id` (`staff_id`),
  CONSTRAINT `fk_t_invitation_staff_id` FOREIGN KEY (`staff_id`) REFERENCES `t_staff` (`id`),
  UNIQUE KEY `uk_inv_survey_plan` (`survey_id`, `followup_plan_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='问卷发放';

-- 33. 问卷答卷 / t_response
CREATE TABLE `t_response` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `invitation_id` BIGINT NOT NULL COMMENT '问卷发放编号',
  `answers` JSON NOT NULL COMMENT '题号与答卷内容（含单选、多选、简答）',
  `submitted_at` DATETIME NOT NULL COMMENT '交卷时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_t_response_invitation_id` (`invitation_id`),
  CONSTRAINT `fk_t_response_invitation_id` FOREIGN KEY (`invitation_id`) REFERENCES `t_invitation` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='问卷答卷';

-- 34. 康复报告 / t_report
CREATE TABLE `t_report` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `patient_id` BIGINT NOT NULL COMMENT '患者档案编号',
  `staff_id` BIGINT NOT NULL COMMENT '医护编号',
  `cutoff` DATE NOT NULL COMMENT '统计截止日',
  `due_count` SMALLINT NOT NULL COMMENT '应访次数',
  `done_count` SMALLINT NOT NULL COMMENT '完成次数',
  `trends` JSON NOT NULL COMMENT '同表同版本分项趋势',
  `surgery_id` BIGINT NOT NULL COMMENT '手术记录编号',
  `version` INT NOT NULL DEFAULT 1 COMMENT '报告版本号',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_report_patient_id` (`patient_id`),
  CONSTRAINT `fk_t_report_patient_id` FOREIGN KEY (`patient_id`) REFERENCES `t_patient` (`id`),
  KEY `idx_t_report_staff_id` (`staff_id`),
  CONSTRAINT `fk_t_report_staff_id` FOREIGN KEY (`staff_id`) REFERENCES `t_staff` (`id`),
  KEY `idx_t_report_cutoff` (`cutoff`),
  KEY `idx_t_report_surgery_id` (`surgery_id`),
  CONSTRAINT `fk_t_report_surgery_id` FOREIGN KEY (`surgery_id`) REFERENCES `t_surgery` (`id`),
  UNIQUE KEY `uk_report_surgery_cutoff_ver` (`surgery_id`, `cutoff`, `version`),
  KEY `idx_report_patient_cutoff` (`patient_id`, `cutoff`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='康复报告';

-- 35. 专项授权 / t_patient_grant
CREATE TABLE `t_patient_grant` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `patient_id` BIGINT NOT NULL COMMENT '患者档案编号',
  `staff_id` BIGINT NOT NULL COMMENT '获授权医护编号',
  `grantor_id` BIGINT NOT NULL COMMENT '授权负责人账号编号',
  `expires_at` DATETIME NOT NULL COMMENT '授权失效时间',
  `reason` VARCHAR(240) NOT NULL COMMENT '专项授权原因',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '0撤回1有效',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时自动刷新',
  PRIMARY KEY (`id`),
  KEY `idx_t_patient_grant_patient_id` (`patient_id`),
  CONSTRAINT `fk_t_patient_grant_patient_id` FOREIGN KEY (`patient_id`) REFERENCES `t_patient` (`id`),
  KEY `idx_t_patient_grant_staff_id` (`staff_id`),
  CONSTRAINT `fk_t_patient_grant_staff_id` FOREIGN KEY (`staff_id`) REFERENCES `t_staff` (`id`),
  KEY `idx_t_patient_grant_grantor_id` (`grantor_id`),
  CONSTRAINT `fk_t_patient_grant_grantor_id` FOREIGN KEY (`grantor_id`) REFERENCES `t_user` (`id`),
  KEY `idx_t_patient_grant_expires_at` (`expires_at`),
  KEY `idx_t_patient_grant_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='专项授权';

-- ============================================================================
-- 初始化演示数据（脱敏自造测试数据，所有演示账号初始密码均为 123456）
-- ============================================================================

INSERT INTO `t_department` (`id`, `name`, `phone`, `status`) VALUES
(1, '肠外科（重医附一院）', '023-89012288', 1);

INSERT INTO `t_role` (`id`, `name`, `scope`, `menus`, `version`, `status`) VALUES
(1, '科室负责人（兼管理员）', 2, '["P-01","P-24","P-25","P-26","P-27","P-28","P-29","P-30","P-31","P-32","P-33","P-34","P-35","P-36","P-37","P-38"]', 1, 1),
(2, '随访医护人员', 1, '["P-01","P-11","P-12","P-13","P-14","P-15","P-16","P-17","P-18","P-19","P-20","P-21","P-22","P-23"]', 1, 1),
(3, '造口术后患者', 0, '["P-01","P-02","P-03","P-04","P-05","P-06","P-07","P-08","P-09","P-10"]', 1, 1);

-- 演示账号：admin / nurse_wang / nurse_chen / patient_li（初始密码均为 123456，BCrypt 散列）
INSERT INTO `t_user` (`id`, `department_id`, `role_id`, `username`, `password_hash`, `failures`, `locked_until`, `status`) VALUES
(1, 1, 1, 'admin', '$2a$10$19NBWuFu29N1akSC/65yqempwBSQQJjSZenTpFitDPvOZrzJcT/..', 0, NULL, 1),
(2, 1, 2, 'nurse_wang', '$2a$10$19NBWuFu29N1akSC/65yqempwBSQQJjSZenTpFitDPvOZrzJcT/..', 0, NULL, 1),
(3, 1, 2, 'nurse_chen', '$2a$10$19NBWuFu29N1akSC/65yqempwBSQQJjSZenTpFitDPvOZrzJcT/..', 0, NULL, 1),
(4, 1, 3, 'patient_li', '$2a$10$19NBWuFu29N1akSC/65yqempwBSQQJjSZenTpFitDPvOZrzJcT/..', 0, NULL, 1);

INSERT INTO `t_staff` (`id`, `user_id`, `department_id`, `staff_no`, `name`, `title`, `phone`, `status`) VALUES
(1, 1, 1, 'CY1001', '张敏', '副主任护师 / 科室负责人', 'ENC:13883001001', 1),
(2, 2, 1, 'CY1002', '王琳', '主管护师', 'ENC:13883001002', 1),
(3, 3, 1, 'CY1003', '陈静', '国际造口治疗师(ET)', 'ENC:13883001003', 1);

INSERT INTO `t_patient` (`id`, `department_id`, `user_id`, `file_no`, `creator_staff_id`, `hospital_no`, `name`, `phone`, `family_contact`, `family_phone`, `birth`, `gender`, `status`) VALUES
(1, 1, 4, 'P20260001', 2, 'ZY20261108', '李明', 'ENC:13983112233', '李小红（女儿）', 'ENC:13983112299', '1965-05-14', 1, 1),
(2, 1, NULL, 'P20260002', 2, 'ZY20261215', '周芳', 'ENC:13983116677', '陈建国（配偶）', 'ENC:13983116688', '1971-09-20', 2, 1),
(3, 1, NULL, 'P20260003', 3, 'ZY20261218', '赵强', 'ENC:13983118899', '赵明宇（儿子）', 'ENC:13983118800', '1959-03-08', 1, 1);

INSERT INTO `t_binding` (`id`, `patient_id`, `staff_id`, `started_at`, `ended_at`, `active_slot`) VALUES
(1, 1, 2, '2026-11-18 10:20:00', NULL, 1),
(2, 3, 3, '2026-12-22 14:00:00', NULL, 1);

INSERT INTO `t_method` (`id`, `name`, `status`) VALUES
(1, '出院前面谈', 1),
(2, '电话随访', 1),
(3, '平台网络随访', 1);

INSERT INTO `t_surgery` (`id`, `patient_id`, `staff_id`, `stoma_type`, `diagnosis`, `op_date`, `discharge_date`) VALUES
(1, 1, 2, '结肠造口（永久）', '直肠癌', '2026-11-10', '2026-11-19'),
(2, 2, 2, '回肠造口（临时）', '低位直肠癌', '2026-12-21', '2026-12-29');

INSERT INTO `t_followup_plan` (`id`, `surgery_id`, `staff_id`, `offset_days`, `plan_date`, `state`, `adjust_reason`) VALUES
(1, 1, 2, 0, '2026-11-19', 2, NULL),
(2, 1, 2, 7, '2026-11-26', 2, NULL),
(3, 1, 2, 30, '2026-12-19', 3, NULL),
(4, 1, 2, 90, '2027-02-17', 1, NULL),
(5, 1, 2, 180, '2027-05-18', 0, NULL);

INSERT INTO `t_scale` (`id`, `department_id`, `code`, `version`, `name`, `items`, `rules`, `status`) VALUES
(1, 1, '01', 1, '01 人工造口患者出院前评估量表', '[{"qid":"Q1","dim":"造口局部","text":"造口血运红润、无明显水肿或回缩","type":"bool"},{"qid":"Q2","dim":"自护准备","text":"患者或照顾者已独立完成1次造口袋更换","type":"bool"}]', '{"scorable":false,"note":"定性评估表不算分"}', 1),
(2, 1, '02', 1, '02 人工造口患者自我护理能力随访量表', '[{"qid":"A1","dim":"操作技能","text":"能独立测量造口并裁剪底盘","max":4},{"qid":"A2","dim":"操作技能","text":"能规范完成造口袋清洁与更换","max":4},{"qid":"B1","dim":"皮肤识别","text":"能及时识别渗漏与周围皮肤发红","max":4}]', '{"scorable":true,"scale":"0-4","crossSum":false}', 1),
(3, 1, '03', 1, '03 人工造口患者心理社会随访量表', '[{"qid":"P1","dim":"心理适应","text":"逐步接受造口带来的形象变化","max":5},{"qid":"S1","dim":"社会支持","text":"家人与朋友给予充分照护与理解","max":5}]', '{"scorable":true,"scale":"1-5","crossSum":false}', 1),
(4, 1, '04', 1, '04 人工造口患者健康教育效果随访量表', '[{"qid":"E1","dim":"知识掌握","text":"掌握造口术后饮食调理与防堵塞要点","max":4},{"qid":"E2","dim":"复诊依从","text":"清楚下次随访及门诊复查安排","max":4}]', '{"scorable":true,"scale":"0-4","crossSum":false}', 1),
(5, 1, '05', 1, '05 人工造口患者原发病监测随访量表', '[{"qid":"M1","dim":"复查依从","text":"按专科计划完成血检与影像复查","type":"bool"},{"qid":"M2","dim":"预警症状","text":"是否存在消瘦、持续腹痛或异常出血","type":"bool"}]', '{"scorable":false,"note":"定性预警表不算分"}', 1);

INSERT INTO `t_article` (`id`, `department_id`, `topic`, `title`, `body`, `state`, `deleted`) VALUES
(1, 1, '造口护理', '肠造口底盘规范裁剪与防渗漏指南', '1. 温水轻柔清洁造口周围皮肤并完全擦干；2. 底盘剪口比造口边缘大 1-2mm；3. 粘贴后手掌轻压 3-5 分钟增强粘性。', 1, 0),
(2, 1, '饮食指导', '造口术后居家饮食调理与防堵塞要点', '1. 细嚼慢咽、少食多餐、充足饮水；2. 术后早期减少芹菜、菇类、坚果等高纤维易堵塞食物；3. 腹胀排便减少及时联系医护。', 1, 0),
(3, 1, '并发症预防', '造口周围刺激性皮炎居家识别与处理（草稿）', '若造口周围皮肤出现发红、灼痛或破溃，应检查底盘剪口是否过大，可使用造口护肤粉与无痛皮肤保护膜，持续不缓解须线上咨询或门诊处理。', 0, 0);

INSERT INTO `t_knowledge` (`id`, `department_id`, `reviewer_id`, `version`, `review`, `status`) VALUES
(1, 1, 1, 1, '科室负责人审核通过，医务科已复核急症拦截与应答边界', 1);

INSERT INTO `t_source` (`id`, `knowledge_id`, `article_id`, `snapshot`) VALUES
(1, 1, 1, '底盘剪口比造口边缘大 1-2mm，温水清洁擦干后轻压 3-5 分钟。'),
(2, 1, 2, '细嚼慢咽、少食多餐，早期减少芹菜、菇类、坚果等易堵塞食物。');

INSERT INTO `t_prompt` (`id`, `department_id`, `version`, `body`, `status`) VALUES
(1, 1, 1, '你是重医附一院肠外科造口术后随访助手。仅依据已审核知识库作答，严禁医疗诊断与开药；命中急症词（大出血、晕厥、剧烈腹痛、造口发黑等）立即输出急诊警示并引导人工咨询。', 1);

INSERT INTO `t_activity` (`id`, `department_id`, `title`, `location`, `starts_at`, `signup_deadline`, `capacity`, `actual_at`, `summary`, `status`) VALUES
(1, 1, '重医附一院肠外科造口康复科普沙龙（第12期）', '重医附一院5号楼3层宣教室', '2027-01-10 09:30:00', '2027-01-08 18:00:00', 30, NULL, NULL, 1),
(2, 1, '造口居家皮肤护理实操工作坊', '肠外科造口门诊示教室', '2027-01-14 14:30:00', '2027-01-12 18:00:00', 15, NULL, NULL, 1);

INSERT INTO `t_registration` (`id`, `activity_id`, `patient_id`, `attended`, `status`) VALUES
(1, 1, 3, 0, 1);

INSERT INTO `t_survey` (`id`, `department_id`, `title`, `version`, `items`, `status`) VALUES
(1, 1, '肠外科造口术后随访服务满意度问卷', 1, '[{"qid":"Q1","type":"single","required":true,"text":"您对主管医护随访沟通态度的满意度？","options":["非常满意","满意","一般","不满意"]},{"qid":"Q2","type":"text","required":false,"text":"对随访服务的改进建议？"}]', 1);

INSERT INTO `t_invitation` (`id`, `survey_id`, `followup_plan_id`, `staff_id`, `sent_at`) VALUES
(1, 1, 2, 2, '2026-12-27 16:00:00');

INSERT INTO `t_assessment` (`id`, `patient_id`, `staff_id`, `items`, `opinion`, `assessed_at`, `version`, `revision_reason`) VALUES
(1, 1, 2, '{"local":"造口血运红润、周围皮肤完好","selfCare":"已独立完成1次造口袋更换"}', '具备出院居家随访条件，重点关注出院第1周底盘贴合度', '2026-11-18 14:30:00', 1, NULL);

INSERT INTO `t_teaching` (`id`, `patient_id`, `staff_id`, `taught_on`, `topic`, `mastery`) VALUES
(1, 1, 2, '2026-11-18', '造口袋规范更换、底盘裁剪与居家饮食指导', '基本掌握（能独立复述并完成更换）');

INSERT INTO `t_attempt` (`id`, `followup_plan_id`, `staff_id`, `method_id`, `contacted_at`, `reached`, `retry_at`) VALUES
(1, 1, 2, 1, '2026-11-19 10:00:00', 1, NULL),
(2, 2, 2, 2, '2026-11-26 15:20:00', 1, NULL);

INSERT INTO `t_result` (`id`, `attempt_id`, `process`, `outcome`, `late_reason`) VALUES
(1, 1, '出院前面谈复核造口袋更换流程与皮肤护理要点', '造口状态良好，掌握出院自护要求', NULL),
(2, 2, '电话随访排便规律与底盘贴合情况，指导饮食饮水', '底盘贴合改善，无渗漏皮炎，按计划继续第1个月随访', NULL);

INSERT INTO `t_scale_record` (`id`, `attempt_id`, `scale_id`, `reason`, `answers`, `scores`) VALUES
(1, 1, 4, '出院当天评估健康教育掌握程度', '{"E1":3,"E2":4}', '{"知识掌握":3,"复诊依从":4}'),
(2, 2, 2, '术后第1周评估居家造口自护能力', '{"A1":3,"A2":3,"B1":4}', '{"操作技能":6,"皮肤识别":4}');

INSERT INTO `t_push` (`id`, `article_id`, `staff_id`, `patient_id`, `read_at`) VALUES
(1, 1, 2, 1, '2026-11-20 08:40:00'),
(2, 2, 2, 1, NULL);

INSERT INTO `t_bind_code` (`id`, `patient_id`, `staff_id`, `digest`, `expires_at`, `state`) VALUES
(1, 2, 2, '016042363744702c0d86acc7d7e87d35e60e2a2e8f1150518c3305909d804bab', '2027-01-15 23:59:59', 0);

INSERT INTO `t_change` (`id`, `binding_id`, `target_staff_id`, `reviewer_id`, `kind`, `reason`, `state`, `opinion`) VALUES
(1, 1, 3, NULL, 0, '王琳护师近期外出进修，需临时交接给陈静造口治疗师', 0, NULL);

INSERT INTO `t_ticket` (`id`, `patient_id`, `staff_id`, `question_id`, `content`, `state`, `accepted_at`, `reply`, `replied_at`, `closed_at`, `transfer_log`) VALUES
(1, 1, 2, NULL, '最近两天造口右侧底盘边缘有点发红发痒，换了一次底盘还是微微发红，需要抹护肤粉吗？', 0, NULL, NULL, NULL, NULL, '[]');

INSERT INTO `t_notice` (`id`, `user_id`, `event_ref`, `body`, `state`, `retries`, `error_text`) VALUES
(1, 1, 'TICKET_24H_TIMEOUT:1', '患者李明工单 #1 超过 24 小时未受理，请协调转派', 2, 1, '站内通道超时'),
(2, 2, 'PLAN_DUE:4', '患者李明（P20260001）出院第 3 个月随访任务待执行', 2, 0, '临时网络抖动'),
(3, 4, 'EDU_PUSH:2', '主管护师王琳向您推送了《造口术后居家饮食调理与防堵塞要点》', 1, 0, NULL);

INSERT INTO `t_patient_grant` (`id`, `patient_id`, `staff_id`, `grantor_id`, `expires_at`, `reason`, `status`) VALUES
(1, 1, 3, 1, '2027-01-10 18:00:00', '造口周围皮肤渗漏多学科会诊临时授权', 1);

INSERT INTO `t_audit` (`id`, `user_id`, `event`, `object_ref`, `request_no`, `detail`) VALUES
(1, 1, 'PATIENT_GRANT_CREATE', 't_patient_grant:1', 'RINIT000001', '{"summary":"患者 P20260001 -> 陈静（会诊临时授权）"}'),
(2, 2, 'FOLLOWUP_RESULT_SUBMIT', 't_result:2', 'RINIT000002', '{"summary":"提交李明术后第1周随访结果与02量表记录"}');

SET FOREIGN_KEY_CHECKS = 1;
