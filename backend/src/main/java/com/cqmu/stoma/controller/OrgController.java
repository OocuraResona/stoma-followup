package com.cqmu.stoma.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cqmu.stoma.common.ApiResult;
import com.cqmu.stoma.common.BizException;
import com.cqmu.stoma.entity.Department;
import com.cqmu.stoma.entity.FollowupMethod;
import com.cqmu.stoma.entity.PatientGrant;
import com.cqmu.stoma.entity.Role;
import com.cqmu.stoma.entity.Staff;
import com.cqmu.stoma.mapper.DepartmentMapper;
import com.cqmu.stoma.mapper.FollowupMethodMapper;
import com.cqmu.stoma.mapper.PatientGrantMapper;
import com.cqmu.stoma.mapper.RoleMapper;
import com.cqmu.stoma.mapper.StaffMapper;
import com.cqmu.stoma.security.DataScopeService;
import com.cqmu.stoma.security.LoginUser;
import com.cqmu.stoma.service.AuditService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 组织、角色、随访方式字典与限时专项授权接口：
 * - IF-44~47: 科室、医护、角色与随访方式查询维护（单院试点，组织起点为 t_department）
 * - IF-78: 限时专项患者访问授权签发、查询与提前撤回（t_patient_grant）
 */
@RestController
@RequestMapping("/api/v1")
public class OrgController {
    private final DepartmentMapper departmentMapper;
    private final StaffMapper staffMapper;
    private final RoleMapper roleMapper;
    private final FollowupMethodMapper methodMapper;
    private final PatientGrantMapper patientGrantMapper;
    private final DataScopeService dataScopeService;
    private final AuditService auditService;

    public OrgController(
            DepartmentMapper departmentMapper,
            StaffMapper staffMapper,
            RoleMapper roleMapper,
            FollowupMethodMapper methodMapper,
            PatientGrantMapper patientGrantMapper,
            DataScopeService dataScopeService,
            AuditService auditService) {
        this.departmentMapper = departmentMapper;
        this.staffMapper = staffMapper;
        this.roleMapper = roleMapper;
        this.methodMapper = methodMapper;
        this.patientGrantMapper = patientGrantMapper;
        this.dataScopeService = dataScopeService;
        this.auditService = auditService;
    }

    @GetMapping("/departments")
    public ApiResult<List<Department>> listDepartments() {
        dataScopeService.requireCurrentUser();
        return ApiResult.ok(departmentMapper.selectList(
                new LambdaQueryWrapper<Department>().orderByAsc(Department::getId)));
    }

    @PostMapping("/departments")
    public ApiResult<Department> createDepartment(@Valid @RequestBody CreateDepartmentReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        Long exists = departmentMapper.selectCount(new LambdaQueryWrapper<Department>()
                .eq(Department::getName, req.name()));
        if (exists != null && exists > 0) {
            throw new BizException(40901, HttpStatus.CONFLICT, "科室名称已存在：" + req.name());
        }

        LocalDateTime now = LocalDateTime.now();
        Department dept = new Department();
        dept.setName(req.name());
        dept.setPhone(req.phone());
        dept.setStatus(1);
        dept.setCreatedAt(now);
        dept.setUpdatedAt(now);
        departmentMapper.insert(dept);

        auditService.record(user.getUserId(), "DEPT_CREATE", "t_department:" + dept.getId(), req.name());
        return ApiResult.ok(dept);
    }

    @GetMapping("/roles")
    public ApiResult<List<Role>> listRoles() {
        dataScopeService.requireCurrentUser();
        return ApiResult.ok(roleMapper.selectList(new LambdaQueryWrapper<Role>().orderByAsc(Role::getId)));
    }

    @GetMapping("/methods")
    public ApiResult<List<FollowupMethod>> listMethods() {
        dataScopeService.requireCurrentUser();
        return ApiResult.ok(methodMapper.selectList(new LambdaQueryWrapper<FollowupMethod>().orderByAsc(FollowupMethod::getId)));
    }

    @GetMapping("/staff")
    public ApiResult<List<Staff>> listStaff() {
        LoginUser user = dataScopeService.requireCurrentUser();
        return ApiResult.ok(staffMapper.selectList(new LambdaQueryWrapper<Staff>()
                .eq(Staff::getDepartmentId, user.getDepartmentId())
                .orderByAsc(Staff::getId)));
    }

    @PostMapping("/staff")
    public ApiResult<Staff> createStaff(@Valid @RequestBody CreateStaffReq req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        Long dup = staffMapper.selectCount(new LambdaQueryWrapper<Staff>()
                .eq(Staff::getStaffNo, req.staffNo()));
        if (dup != null && dup > 0) {
            throw new BizException(40902, HttpStatus.CONFLICT, "医护工号已存在：" + req.staffNo());
        }

        LocalDateTime now = LocalDateTime.now();
        Staff staff = new Staff();
        staff.setDepartmentId(user.getDepartmentId());
        staff.setStaffNo(req.staffNo());
        staff.setName(req.name());
        staff.setTitle(req.title());
        staff.setPhone(req.phone());
        staff.setStatus(1);
        staff.setCreatedAt(now);
        staff.setUpdatedAt(now);
        staffMapper.insert(staff);

        auditService.record(user.getUserId(), "STAFF_CREATE", "t_staff:" + staff.getId(), req.staffNo());
        return ApiResult.ok(staff);
    }

    @GetMapping("/authorizations")
    public ApiResult<List<PatientGrant>> listGrants() {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);
        return ApiResult.ok(patientGrantMapper.selectList(new LambdaQueryWrapper<PatientGrant>()
                .orderByDesc(PatientGrant::getId)));
    }

    @PostMapping("/authorizations")
    public ApiResult<PatientGrant> grantPatientAccess(@Valid @RequestBody GrantRequest req) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        if (req.expiresAt().isBefore(LocalDateTime.now())) {
            throw new BizException(40004, HttpStatus.BAD_REQUEST, "授权截止时间必须晚于当前时间");
        }

        LocalDateTime now = LocalDateTime.now();
        PatientGrant grant = new PatientGrant();
        grant.setPatientId(req.patientId());
        grant.setStaffId(req.staffId());
        grant.setGrantorId(user.getUserId());
        grant.setExpiresAt(req.expiresAt());
        grant.setReason(req.reason());
        grant.setStatus(1);
        grant.setCreatedAt(now);
        grant.setUpdatedAt(now);
        patientGrantMapper.insert(grant);

        auditService.record(user.getUserId(), "PATIENT_GRANT_CREATE",
                "t_patient_grant:" + grant.getId(),
                "patientId=" + req.patientId() + ",staffId=" + req.staffId() + ",expiresAt=" + req.expiresAt());
        return ApiResult.ok(grant);
    }

    @PutMapping("/authorizations/{id}/revoke")
    public ApiResult<PatientGrant> revokeGrant(@PathVariable Long id) {
        LoginUser user = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(user);

        PatientGrant grant = patientGrantMapper.selectById(id);
        if (grant == null) {
            throw new BizException(40416, HttpStatus.NOT_FOUND, "专项授权记录不存在");
        }
        grant.setStatus(0);
        grant.setUpdatedAt(LocalDateTime.now());
        patientGrantMapper.updateById(grant);

        auditService.record(user.getUserId(), "PATIENT_GRANT_REVOKE", "t_patient_grant:" + id, "revoked");
        return ApiResult.ok(grant);
    }

    public record CreateDepartmentReq(
            @NotBlank(message = "科室名称不能为空") String name,
            String phone
    ) {}

    public record CreateStaffReq(
            @NotBlank(message = "医护工号不能为空") String staffNo,
            @NotBlank(message = "姓名不能为空") String name,
            String title,
            String phone
    ) {}

    public record GrantRequest(
            @NotNull(message = "患者ID不能为空") Long patientId,
            @NotNull(message = "被授权医护ID不能为空") Long staffId,
            @NotNull(message = "授权截止时间不能为空") LocalDateTime expiresAt,
            @NotBlank(message = "授权事由不能为空") String reason
    ) {}
}
