package com.cqmu.stoma.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cqmu.stoma.common.BizException;
import com.cqmu.stoma.entity.Binding;
import com.cqmu.stoma.entity.Patient;
import com.cqmu.stoma.entity.PatientGrant;
import com.cqmu.stoma.mapper.BindingMapper;
import com.cqmu.stoma.mapper.PatientGrantMapper;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 患者数据范围隔离守卫（项目的“防越权防火墙”）
 * 作用：确保不同角色只能看到自己权限范围内的患者数据，绝不越权！
 * 三档规则（对应 t_role.scope）：
 * - scope = 0（患者账号）：只能看 patient.userId == 自己的档案；
 * - scope = 1（医护账号）：满足以下三条之一即可看：
 *      ① t_binding 表里当前有效绑定（active_slot=1）的主管患者；
 *      ② 尚未绑定任何人、且建档人是自己的患者；
 *      ③ t_patient_grant 表里管理员审批过、尚未过期的限时专项授权患者；
 * - scope = 2（科室负责人/管理员账号）：可以看本科室全部患者档案。
 */
@Service
public class DataScopeService {
    private final BindingMapper bindingMapper;
    private final PatientGrantMapper patientGrantMapper;

    public DataScopeService(BindingMapper bindingMapper, PatientGrantMapper patientGrantMapper) {
        this.bindingMapper = bindingMapper;
        this.patientGrantMapper = patientGrantMapper;
    }

    public LoginUser requireCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof LoginUser user)) {
            throw new BizException(40100, HttpStatus.UNAUTHORIZED, "未登录或令牌已失效");
        }
        return user;
    }

    public void requireDepartmentAdmin(LoginUser user) {
        if (!Integer.valueOf(2).equals(user.getScope())) {
            throw new BizException(40301, HttpStatus.FORBIDDEN, "仅本科室管理员可执行该操作");
        }
    }

    public boolean canAccessPatient(LoginUser user, Patient patient) {
        if (user == null || patient == null) return false;
        int scope = user.getScope() == null ? 0 : user.getScope();
        if (scope == 2) {
            return Objects.equals(user.getDepartmentId(), patient.getDepartmentId());
        }
        if (scope == 0) {
            return Objects.equals(user.getUserId(), patient.getUserId());
        }
        if (scope == 1) {
            Long staffId = user.getStaffId();
            if (staffId == null) return false;
            // 1. 当前有效主管绑定
            Long boundCount = bindingMapper.selectCount(new LambdaQueryWrapper<Binding>()
                    .eq(Binding::getPatientId, patient.getId())
                    .eq(Binding::getStaffId, staffId)
                    .eq(Binding::getActiveSlot, 1));
            if (boundCount != null && boundCount > 0) return true;

            // 2. 尚未产生任何有效绑定时的本人建档患者
            Long anyActiveBinding = bindingMapper.selectCount(new LambdaQueryWrapper<Binding>()
                    .eq(Binding::getPatientId, patient.getId())
                    .eq(Binding::getActiveSlot, 1));
            if ((anyActiveBinding == null || anyActiveBinding == 0)
                    && Objects.equals(staffId, patient.getCreatorStaffId())) {
                return true;
            }

            // 3. 管理员审批的限时专项授权（未过期且状态有效）
            Long grantCount = patientGrantMapper.selectCount(new LambdaQueryWrapper<PatientGrant>()
                    .eq(PatientGrant::getPatientId, patient.getId())
                    .eq(PatientGrant::getStaffId, staffId)
                    .eq(PatientGrant::getStatus, 1)
                    .gt(PatientGrant::getExpiresAt, LocalDateTime.now()));
            return grantCount != null && grantCount > 0;
        }
        return false;
    }

    public void assertCanAccessPatient(LoginUser user, Patient patient) {
        if (!canAccessPatient(user, patient)) {
            throw new BizException(40302, HttpStatus.FORBIDDEN, "超出当前账号的数据权限范围，无法访问该患者档案");
        }
    }

    public List<Patient> filterAccessiblePatients(LoginUser user, List<Patient> patients) {
        return patients.stream().filter(p -> canAccessPatient(user, p)).toList();
    }
}
