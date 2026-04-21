package com.citytrip.service.application.itinerary;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.citytrip.common.NotFoundException;
import com.citytrip.mapper.UserCustomPoiMapper;
import com.citytrip.model.entity.UserCustomPoi;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Objects;

/**
 * 用户自定义 POI 仓储，封装所有权校验、保存和当前用户列表查询。
 */
@Repository
public class UserCustomPoiRepository {

    private final UserCustomPoiMapper userCustomPoiMapper;

    /**
     * 接收 userCustomPoiMapper 应用服务依赖，后续用来读取行程、写入状态并组装返回对象。
     */
    public UserCustomPoiRepository(UserCustomPoiMapper userCustomPoiMapper) {
        this.userCustomPoiMapper = userCustomPoiMapper;
    }

    /**
     * 保存 entity 对应的业务数据，并返回持久化后的结果。
     */
    public UserCustomPoi save(UserCustomPoi entity) {
        if (entity.getId() == null) {
            userCustomPoiMapper.insert(entity);
        } else {
            userCustomPoiMapper.updateById(entity);
        }
        return entity;
    }

    /**
     * 按用户 ID 和自定义 POI ID 查询记录，不存在或不归属该用户时抛出异常。
     */
    public UserCustomPoi requireOwned(Long userId, Long customPoiId) {
        UserCustomPoi entity = customPoiId == null ? null : userCustomPoiMapper.selectById(customPoiId);
        if (entity == null || !Objects.equals(entity.getUserId(), userId)) {
            throw new NotFoundException("自定义地点不存在");
        }
        return entity;
    }

    /**
     * 根据 userId 查询列表数据，并按业务需要排序或分页。
     */
    public List<UserCustomPoi> listOwned(Long userId) {
        if (userId == null) {
            return List.of();
        }
        QueryWrapper<UserCustomPoi> wrapper = new QueryWrapper<>();
        wrapper.eq("user_id", userId).orderByDesc("update_time").orderByDesc("id");
        return userCustomPoiMapper.selectList(wrapper);
    }
}
