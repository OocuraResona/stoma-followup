-- 增量补齐演示数据脚本（适用于已导入旧版 init.sql 的本机 MySQL，可直接运行无需删库）
USE `stoma_followup`;
SET NAMES utf8mb4;

UPDATE `t_article` SET `state` = 1 WHERE `id` IN (1, 2);

INSERT IGNORE INTO `t_article` (`id`, `department_id`, `topic`, `title`, `body`, `state`, `deleted`) VALUES
(3, 1, '并发症预防', '造口周围刺激性皮炎居家识别与处理（草稿）', '若造口周围皮肤出现发红、灼痛或破溃，应检查底盘剪口是否过大，可使用造口护肤粉与无痛皮肤保护膜，持续不缓解须线上咨询或门诊处理。', 0, 0);

INSERT IGNORE INTO `t_activity` (`id`, `department_id`, `title`, `location`, `starts_at`, `signup_deadline`, `capacity`, `actual_at`, `summary`, `status`) VALUES
(2, 1, '造口居家皮肤护理实操工作坊', '肠外科造口门诊示教室', '2027-01-14 14:30:00', '2027-01-12 18:00:00', 15, NULL, NULL, 1);

INSERT IGNORE INTO `t_registration` (`id`, `activity_id`, `patient_id`, `attended`, `status`) VALUES
(1, 1, 3, 0, 1);

INSERT IGNORE INTO `t_invitation` (`id`, `survey_id`, `followup_plan_id`, `staff_id`, `sent_at`) VALUES
(1, 1, 2, 2, '2026-12-27 16:00:00');

INSERT IGNORE INTO `t_assessment` (`id`, `patient_id`, `staff_id`, `items`, `opinion`, `assessed_at`, `version`, `revision_reason`) VALUES
(1, 1, 2, '{"local":"造口血运红润、周围皮肤完好","selfCare":"已独立完成1次造口袋更换"}', '具备出院居家随访条件，重点关注出院第1周底盘贴合度', '2026-11-18 14:30:00', 1, NULL);

INSERT IGNORE INTO `t_teaching` (`id`, `patient_id`, `staff_id`, `taught_on`, `topic`, `mastery`) VALUES
(1, 1, 2, '2026-11-18', '造口袋规范更换、底盘裁剪与居家饮食指导', '基本掌握（能独立复述并完成更换）');

INSERT IGNORE INTO `t_attempt` (`id`, `followup_plan_id`, `staff_id`, `method_id`, `contacted_at`, `reached`, `retry_at`) VALUES
(1, 1, 2, 1, '2026-11-19 10:00:00', 1, NULL),
(2, 2, 2, 2, '2026-11-26 15:20:00', 1, NULL);

INSERT IGNORE INTO `t_result` (`id`, `attempt_id`, `process`, `outcome`, `late_reason`) VALUES
(1, 1, '出院前面谈复核造口袋更换流程与皮肤护理要点', '造口状态良好，掌握出院自护要求', NULL),
(2, 2, '电话随访排便规律与底盘贴合情况，指导饮食饮水', '底盘贴合改善，无渗漏皮炎，按计划继续第1个月随访', NULL);

INSERT IGNORE INTO `t_scale_record` (`id`, `attempt_id`, `scale_id`, `reason`, `answers`, `scores`) VALUES
(1, 1, 4, '出院当天评估健康教育掌握程度', '{"E1":3,"E2":4}', '{"知识掌握":3,"复诊依从":4}'),
(2, 2, 2, '术后第1周评估居家造口自护能力', '{"A1":3,"A2":3,"B1":4}', '{"操作技能":6,"皮肤识别":4}');

INSERT IGNORE INTO `t_push` (`id`, `article_id`, `staff_id`, `patient_id`, `read_at`) VALUES
(1, 1, 2, 1, '2026-11-20 08:40:00'),
(2, 2, 2, 1, NULL);

INSERT IGNORE INTO `t_bind_code` (`id`, `patient_id`, `staff_id`, `digest`, `expires_at`, `state`) VALUES
(1, 2, 2, '016042363744702c0d86acc7d7e87d35e60e2a2e8f1150518c3305909d804bab', '2027-01-15 23:59:59', 0);

INSERT IGNORE INTO `t_change` (`id`, `binding_id`, `target_staff_id`, `reviewer_id`, `kind`, `reason`, `state`, `opinion`) VALUES
(1, 1, 3, NULL, 0, '王琳护师近期外出进修，需临时交接给陈静造口治疗师', 0, NULL);

INSERT IGNORE INTO `t_ticket` (`id`, `patient_id`, `staff_id`, `question_id`, `content`, `state`, `accepted_at`, `reply`, `replied_at`, `closed_at`, `transfer_log`) VALUES
(1, 1, 2, NULL, '最近两天造口右侧底盘边缘有点发红发痒，换了一次底盘还是微微发红，需要抹护肤粉吗？', 0, NULL, NULL, NULL, NULL, '[]');

INSERT IGNORE INTO `t_notice` (`id`, `user_id`, `event_ref`, `body`, `state`, `retries`, `error_text`) VALUES
(1, 1, 'TICKET_24H_TIMEOUT:1', '患者李明工单 #1 超过 24 小时未受理，请协调转派', 2, 1, '站内通道超时'),
(2, 2, 'PLAN_DUE:4', '患者李明（P20260001）出院第 3 个月随访任务待执行', 2, 0, '临时网络抖动'),
(3, 4, 'EDU_PUSH:2', '主管护师王琳向您推送了《造口术后居家饮食调理与防堵塞要点》', 1, 0, NULL);

INSERT IGNORE INTO `t_audit` (`id`, `user_id`, `event`, `object_ref`, `request_no`, `detail`) VALUES
(1, 1, 'PATIENT_GRANT_CREATE', 't_patient_grant:1', 'RINIT000001', '{"summary":"患者 P20260001 -> 陈静（会诊临时授权）"}'),
(2, 2, 'FOLLOWUP_RESULT_SUBMIT', 't_result:2', 'RINIT000002', '{"summary":"提交李明术后第1周随访结果与02量表记录"}');
