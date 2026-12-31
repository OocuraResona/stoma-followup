package com.cqmu.stoma.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cqmu.stoma.entity.EduArticle;
import org.apache.ibatis.annotations.Mapper;

/**
 * 【数据库操作接口 Mapper】宣教资料（对应表：t_article，实体：EduArticle）
 * 作用：继承 MyBatis-Plus 的 BaseMapper，框架会自动生成增/删/改/查 SQL，
 *      业务层直接调用 selectList、selectById、insert、updateById 即可操作 t_article 表。
 */
@Mapper
public interface EduArticleMapper extends BaseMapper<EduArticle> {}
