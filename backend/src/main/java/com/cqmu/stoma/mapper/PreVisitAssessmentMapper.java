package com.cqmu.stoma.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cqmu.stoma.entity.PreVisitAssessment;
import org.apache.ibatis.annotations.Mapper;

/**
 * 【数据库操作接口 Mapper】访前评估（对应表：t_assessment，实体：PreVisitAssessment）
 * 作用：继承 MyBatis-Plus 的 BaseMapper，框架会自动生成增/删/改/查 SQL，
 *      业务层直接调用 selectList、selectById、insert、updateById 即可操作 t_assessment 表。
 */
@Mapper
public interface PreVisitAssessmentMapper extends BaseMapper<PreVisitAssessment> {}
