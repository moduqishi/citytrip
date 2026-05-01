package com.citytrip.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.citytrip.model.entity.Poi;
import com.citytrip.model.vo.AdminCommunityPostVO;
import com.citytrip.model.vo.AdminUserVO;

/**
 * 后台管理服务接口，定义用户启停、POI 维护和社区内容管理能力。
 */
public interface AdminService {
    /**
     * 根据 page、size、username 读取业务数据，返回给调用方继续组装页面结果。
     */
    Page<AdminUserVO> getUserPage(int page, int size, String username);
    /**
     * 根据 userId、status 更新已有业务记录，并返回最新状态。
     */
    void updateUserStatus(Long userId, Integer status);
    /**
     * 根据 page、size、name 读取业务数据，返回给调用方继续组装页面结果。
     */
    Page<Poi> getPoiPage(int page, int size, String name);
    /**
     * 接收 poi 创建新业务记录，并返回保存后的数据。
     */
    Poi createPoi(Poi poi);
    /**
     * 根据 poi 更新已有业务记录，并返回最新状态。
     */
    void updatePoi(Poi poi);
    /**
     * 根据 poiId 删除或标记删除对应业务记录。
     */
    void deletePoi(Long poiId);
    /**
     * 根据 poiId、temporarilyClosed、statusNote 更新已有业务记录，并返回最新状态。
     */
    void updatePoiTemporaryStatus(Long poiId, Integer temporarilyClosed, String statusNote);
    /**
     * 根据 page、size、keyword、pinned、deleted 读取业务数据，返回给调用方继续组装页面结果。
     */
    Page<AdminCommunityPostVO> getCommunityPostPage(int page, int size, String keyword, Integer pinned, Integer deleted);
    /**
     * 根据 adminUserId、itineraryId、pinned 更新已有业务记录，并返回最新状态。
     */
    void updateCommunityPostPin(Long adminUserId, Long itineraryId, boolean pinned);
    /**
     * 根据 adminUserId、itineraryId 删除或标记删除对应业务记录。
     */
    void deleteCommunityPost(Long adminUserId, Long itineraryId);
}
