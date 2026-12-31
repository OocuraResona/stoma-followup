package com.cqmu.stoma.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cqmu.stoma.entity.KnowledgeVersion;
import org.apache.ibatis.annotations.Mapper;

/**
 * 【数据库操作接口 Mapper】知识版本（对应表：t_knowledge，实体：KnowledgeVersion）
 * 作用：继承 MyBatis-Plus 的 BaseMapper，框架会自动生成增/删/改/查 SQL，
 *      业务层直接调用 selectList、selectById、insert、updateById 即可操作 t_knowledge 表。
 */
@Mapper
public interface KnowledgeVersionMapper extends BaseMapper<KnowledgeVersion> {}
