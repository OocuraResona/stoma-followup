package com.cqmu.stoma.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.cqmu.stoma.entity.ConsultTicket;
import com.cqmu.stoma.entity.NoticeRecord;
import com.cqmu.stoma.entity.FollowupPlan;
import com.cqmu.stoma.entity.Role;
import com.cqmu.stoma.entity.User;
import com.cqmu.stoma.mapper.ConsultTicketMapper;
import com.cqmu.stoma.mapper.FollowupPlanMapper;
import com.cqmu.stoma.mapper.NoticeRecordMapper;
import com.cqmu.stoma.mapper.RoleMapper;
import com.cqmu.stoma.mapper.UserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Spring Task 定时调度器（对应五层架构图中的 Spring Task 调度栏）
 * 1. 每日凌晨扫描随访计划：到期置为 state=1，逾期置为 state=3
 * 2. 每 5 分钟扫描 24 小时未受理的人工咨询工单，幂等写入科室负责人预警消息 t_notice
 */
@Component
public class FollowupScheduler {
    private static final Logger log = LoggerFactory.getLogger(FollowupScheduler.class);
    private final FollowupPlanMapper planMapper;
    private final ConsultTicketMapper ticketMapper;
    private final NoticeRecordMapper noticeMapper;
    private final RoleMapper roleMapper;
    private final UserMapper userMapper;

    public FollowupScheduler(
            FollowupPlanMapper planMapper,
            ConsultTicketMapper ticketMapper,
            NoticeRecordMapper noticeMapper,
            RoleMapper roleMapper,
            UserMapper userMapper) {
        this.planMapper = planMapper;
        this.ticketMapper = ticketMapper;
        this.noticeMapper = noticeMapper;
        this.roleMapper = roleMapper;
        this.userMapper = userMapper;
    }

    @Scheduled(cron = "0 5 0 * * ?")
    public void refreshPlanStatesDaily() {
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        int dueCount = planMapper.update(null, new LambdaUpdateWrapper<FollowupPlan>()
                .eq(FollowupPlan::getState, 0)
                .eq(FollowupPlan::getPlanDate, today)
                .set(FollowupPlan::getState, 1)
                .set(FollowupPlan::getUpdatedAt, now));

        int overdueCount = planMapper.update(null, new LambdaUpdateWrapper<FollowupPlan>()
                .in(FollowupPlan::getState, 0, 1)
                .lt(FollowupPlan::getPlanDate, today)
                .set(FollowupPlan::getState, 3)
                .set(FollowupPlan::getUpdatedAt, now));

        log.info("[FollowupScheduler] 每日随访计划状态巡检完成: due={}, overdue={}", dueCount, overdueCount);
    }

    @Scheduled(cron = "0 */5 * * * ?")
    public int scanOverdueTickets24h() {
        LocalDateTime threshold = LocalDateTime.now().minusHours(24);
        List<ConsultTicket> overdue = ticketMapper.selectList(new LambdaQueryWrapper<ConsultTicket>()
                .eq(ConsultTicket::getState, 0)
                .lt(ConsultTicket::getCreatedAt, threshold));
        if (overdue.isEmpty()) return 0;

        Role adminRole = roleMapper.selectOne(new LambdaQueryWrapper<Role>()
                .eq(Role::getScope, 2).last("LIMIT 1"));
        if (adminRole == null) return 0;
        User admin = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getRoleId, adminRole.getId()).last("LIMIT 1"));
        if (admin == null) return 0;

        int created = 0;
        LocalDateTime now = LocalDateTime.now();
        for (ConsultTicket t : overdue) {
            String eventRef = "TICKET_24H_TIMEOUT:" + t.getId();
            Long exists = noticeMapper.selectCount(new LambdaQueryWrapper<NoticeRecord>()
                    .eq(NoticeRecord::getUserId, admin.getId())
                    .eq(NoticeRecord::getEventRef, eventRef));
            if (exists != null && exists > 0) continue;

            NoticeRecord n = new NoticeRecord();
            n.setUserId(admin.getId());
            n.setEventRef(eventRef);
            n.setBody("人工咨询工单 #" + t.getId() + " 已超过 24 小时未受理，请科室负责人及时协调转派");
            n.setState(1);
            n.setRetries(0);
            n.setCreatedAt(now);
            n.setUpdatedAt(now);
            noticeMapper.insert(n);
            created++;
        }
        return created;
    }
}
