package com.citytrip.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.citytrip.model.entity.RouteNodeFact;
import org.apache.ibatis.annotations.Mapper;

/**
 * RouteNodeFact 表 Mapper。接口为空是因为继承 BaseMapper 后已具备按 ID 查询、新增、更新、删除和条件查询能力。
 */
@Mapper
public interface RouteNodeFactMapper extends BaseMapper<RouteNodeFact> {
}
