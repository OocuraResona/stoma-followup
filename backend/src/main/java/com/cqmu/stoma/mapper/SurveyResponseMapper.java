package com.cqmu.stoma.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cqmu.stoma.entity.SurveyResponse;
import org.apache.ibatis.annotations.Mapper;

/**
 * 【数据库操作接口 Mapper】问卷答卷（对应表：t_response，实体：SurveyResponse）
 * 作用：继承 MyBatis-Plus 的 BaseMapper，框架会自动生成增/删/改/查 SQL，
 *      业务层直接调用 selectList、selectById、insert、updateById 即可操作 t_response 表。
 */
@Mapper
public interface SurveyResponseMapper extends BaseMapper<SurveyResponse> {}
