package com.citytrip.service.persistence.itinerary;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.citytrip.common.NotFoundException;
import com.citytrip.common.BadRequestException;
import com.citytrip.mapper.SavedItineraryMapper;
import com.citytrip.model.entity.SavedItinerary;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 保存行程仓储，封装 saved_itinerary 表的所有权校验、公开可见过滤和保存重载逻辑。
 */
@Repository
public class SavedItineraryRepository {

    private final SavedItineraryMapper savedItineraryMapper;

    /**
     * 接收 savedItineraryMapper 持久化依赖，后续用于行程 JSON 编解码或 saved_itinerary 表访问。
     */
    public SavedItineraryRepository(SavedItineraryMapper savedItineraryMapper) {
        this.savedItineraryMapper = savedItineraryMapper;
    }

    /**
     * 查询指定用户最新保存的一条行程实体。
     */
    public SavedItinerary findLatestOwned(Long userId) {
        if (userId == null) {
            return null;
        }
        QueryWrapper<SavedItinerary> wrapper = new QueryWrapper<>();
        wrapper.eq("user_id", userId).orderByDesc("update_time").last("limit 1");
        return savedItineraryMapper.selectOne(wrapper);
    }

    /**
     * 按用户 ID 和行程 ID 查询个人行程，过滤不属于该用户的记录。
     */
    public SavedItinerary findOwned(Long userId, Long itineraryId) {
        if (userId == null || itineraryId == null) {
            return null;
        }
        SavedItinerary entity = savedItineraryMapper.selectById(itineraryId);
        if (entity == null || !Objects.equals(entity.getUserId(), userId)) {
            return null;
        }
        return entity;
    }

    /**
     * 按用户和行程 ID 查询可更新实体，供收藏、公开和交通重算使用。
     */
    public SavedItinerary findOwnedForUpdate(Long userId, Long itineraryId) {
        if (userId == null || itineraryId == null) {
            return null;
        }
        SavedItinerary entity = savedItineraryMapper.selectOwnedForUpdate(userId, itineraryId);
        if (entity == null) {
            return null;
        }
        if (!Objects.equals(entity.getUserId(), userId)) {
            throw new BadRequestException("The itinerary is being updated by another request");
        }
        return entity;
    }

    /**
     * 读取当前用户行程，不存在或不归属该用户时抛出 NotFoundException。
     */
    public SavedItinerary requireOwned(Long userId, Long itineraryId) {
        SavedItinerary entity = findOwned(userId, itineraryId);
        if (entity == null) {
            throw new NotFoundException("The itinerary record was not found");
        }
        return entity;
    }

    /**
     * 根据 userId、itineraryId 查询必须存在的记录，不存在或无权限时抛出业务异常。
     */
    public SavedItinerary requireOwnedForUpdate(Long userId, Long itineraryId) {
        SavedItinerary entity = findOwnedForUpdate(userId, itineraryId);
        if (entity == null) {
            throw new NotFoundException("The itinerary record was not found");
        }
        return entity;
    }

    /**
     * 根据 itineraryId 查询必须存在的记录，不存在或无权限时抛出业务异常。
     */
    public SavedItinerary requireExisting(Long itineraryId) {
        SavedItinerary entity = itineraryId == null ? null : savedItineraryMapper.selectById(itineraryId);
        if (entity == null) {
            throw new NotFoundException("The itinerary record was not found");
        }
        return entity;
    }

    /**
     * 根据 itineraryId 查询必须存在的记录，不存在或无权限时抛出业务异常。
     */
    public SavedItinerary requireForUpdate(Long itineraryId) {
        SavedItinerary entity = itineraryId == null ? null : savedItineraryMapper.selectByIdForUpdate(itineraryId);
        if (entity == null) {
            throw new NotFoundException("The itinerary record was not found");
        }
        return entity;
    }

    /**
     * 根据 itineraryId 查询必须存在的记录，不存在或无权限时抛出业务异常。
     */
    public SavedItinerary requirePublic(Long itineraryId) {
        SavedItinerary entity = itineraryId == null ? null : savedItineraryMapper.selectById(itineraryId);
        if (!isPublicVisible(entity)) {
            throw new NotFoundException("Public itinerary was not found");
        }
        return entity;
    }

    /**
     * 根据 userId、favoriteOnly、limit 查询列表数据，并按业务需要排序或分页。
     */
    public List<SavedItinerary> listOwned(Long userId, boolean favoriteOnly, Integer limit) {
        if (userId == null) {
            return Collections.emptyList();
        }
        QueryWrapper<SavedItinerary> wrapper = new QueryWrapper<>();
        wrapper.eq("user_id", userId);
        if (favoriteOnly) {
            wrapper.eq("favorited", 1).orderByDesc("favorite_time").orderByDesc("update_time");
        } else {
            wrapper.orderByDesc("update_time");
        }
        if (limit != null && limit > 0) {
            wrapper.last("limit " + limit);
        }
        return savedItineraryMapper.selectList(wrapper);
    }

    /**
     * 根据 当前对象状态 统计业务数量，供列表页或详情页展示。
     */
    public long countPublic() {
        QueryWrapper<SavedItinerary> wrapper = new QueryWrapper<>();
        applyPublicVisibleFilter(wrapper);
        return savedItineraryMapper.selectCount(wrapper);
    }

    /**
     * 根据 page、size 查询列表数据，并按业务需要排序或分页。
     */
    public List<SavedItinerary> listPublic(int page, int size) {
        int normalizedPage = Math.max(page, 1);
        int normalizedSize = Math.min(Math.max(size, 1), 30);
        int offset = (normalizedPage - 1) * normalizedSize;

        QueryWrapper<SavedItinerary> wrapper = new QueryWrapper<>();
        applyPublicVisibleFilter(wrapper);
        wrapper.orderByDesc("favorite_time")
                .orderByDesc("update_time")
                .last("limit " + offset + "," + normalizedSize);
        return savedItineraryMapper.selectList(wrapper);
    }

    /**
     * 根据 当前对象状态 查询列表数据，并按业务需要排序或分页。
     */
    public List<SavedItinerary> listPublicVisible() {
        QueryWrapper<SavedItinerary> wrapper = new QueryWrapper<>();
        applyPublicVisibleFilter(wrapper);
        wrapper.orderByDesc("is_global_pinned")
                .orderByDesc("global_pinned_at")
                .orderByDesc("update_time");
        return savedItineraryMapper.selectList(wrapper);
    }

    /**
     * 根据 当前对象状态 查询列表数据，并按业务需要排序或分页。
     */
    public List<SavedItinerary> listAll() {
        QueryWrapper<SavedItinerary> wrapper = new QueryWrapper<>();
        wrapper.orderByDesc("update_time").orderByDesc("id");
        return savedItineraryMapper.selectList(wrapper);
    }

    /**
     * 保存 entity 对应的业务数据，并返回持久化后的结果。
     */
    public void saveOrUpdate(SavedItinerary entity) {
        if (entity.getId() == null) {
            savedItineraryMapper.insert(entity);
        } else {
            savedItineraryMapper.updateById(entity);
        }
    }

    /**
     * 按行程 ID 重新读取 saved_itinerary 记录，确保保存或更新后拿到最新字段。
     */
    public SavedItinerary reload(Long itineraryId) {
        return itineraryId == null ? null : savedItineraryMapper.selectById(itineraryId);
    }

    /**
     * 根据 entity 判断当前业务条件是否成立。
     */
    public boolean isPublicVisible(SavedItinerary entity) {
        return entity != null
                && Integer.valueOf(1).equals(entity.getIsPublic())
                && !Integer.valueOf(1).equals(entity.getIsDeleted());
    }

    /**
     * 把 wrapper 中计算出的状态或展示字段写回目标对象。
     */
    private void applyPublicVisibleFilter(QueryWrapper<SavedItinerary> wrapper) {
        wrapper.eq("is_public", 1)
                .and(nested -> nested.isNull("is_deleted").or().eq("is_deleted", 0));
    }
}
