package com.cqmu.stoma.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 【数据库实体类】患者档案（对应 MySQL 表：t_patient）
 * 作用：把数据库里的 t_patient 表映射成 Java 对象，字段与表列名一一对应（下划线自动转驼峰）。
 * 说明：记录档案号及登录账号归属。所有外键均建索引。
 */
@TableName("t_patient")
public class Patient {
    @TableId(type = IdType.AUTO)
    /** 主键（列：id BIGINT [PK]） */
    private Long id;
    /** 科室编号（列：department_id BIGINT [FK→t_department]） */
    private Long departmentId;
    /** 账号编号（列：user_id BIGINT [FK→t_user / UQ]） */
    private Long userId;
    /** 档案号（列：file_no VARCHAR(32) [UQ]） */
    private String fileNo;
    /** 建档医护编号（列：creator_staff_id BIGINT [FK→t_staff]） */
    private Long creatorStaffId;
    /** 住院号（列：hospital_no VARCHAR(40)） */
    private String hospitalNo;
    /** 姓名（列：name VARCHAR(40)） */
    private String name;
    /** 电话密文（列：phone VARCHAR(128)） */
    private String phone;
    /** 紧急联系人及关系（列：family_contact VARCHAR(80)） */
    private String familyContact;
    /** 家属联系电话密文，AES-GCM 加密存储（列：family_phone VARCHAR(128)） */
    private String familyPhone;
    /** 出生日期（列：birth DATE） */
    private LocalDate birth;
    /** 0未知1男2女（列：gender TINYINT） */
    private Integer gender;
    /** 0停用1启用（列：status TINYINT） */
    private Integer status;
    /** 创建时间（列：created_at DATETIME） */
    private LocalDateTime createdAt;
    /** 更新时自动刷新（列：updated_at DATETIME） */
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getFileNo() { return fileNo; }
    public void setFileNo(String fileNo) { this.fileNo = fileNo; }
    public Long getCreatorStaffId() { return creatorStaffId; }
    public void setCreatorStaffId(Long creatorStaffId) { this.creatorStaffId = creatorStaffId; }
    public String getHospitalNo() { return hospitalNo; }
    public void setHospitalNo(String hospitalNo) { this.hospitalNo = hospitalNo; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getFamilyContact() { return familyContact; }
    public void setFamilyContact(String familyContact) { this.familyContact = familyContact; }
    public String getFamilyPhone() { return familyPhone; }
    public void setFamilyPhone(String familyPhone) { this.familyPhone = familyPhone; }
    public LocalDate getBirth() { return birth; }
    public void setBirth(LocalDate birth) { this.birth = birth; }
    public Integer getGender() { return gender; }
    public void setGender(Integer gender) { this.gender = gender; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
