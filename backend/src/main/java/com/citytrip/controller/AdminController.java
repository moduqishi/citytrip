package com.citytrip.controller;

import com.citytrip.annotation.AdminRequired;
import com.citytrip.common.BaseContext;
import com.citytrip.model.entity.Poi;
import com.citytrip.model.vo.AdminCommunityPostVO;
import com.citytrip.model.vo.AdminUserVO;
import com.citytrip.service.AdminService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

/**
 * 后台管理接口，接收管理员前端的用户、POI 和社区内容维护请求，并转交 AdminService。
 */
@RestController
@RequestMapping("/api/admin")
@AdminRequired
public class AdminController {

    private final AdminService adminService;

    /**
     * 接收 adminService 服务依赖并保存，后续接口方法通过它转发前端请求。
     */
    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    /**
     * 接收后台用户分页、用户名关键词和状态筛选，调用 AdminService 查询 user 表并返回分页结果。
     */
    @GetMapping("/users")
    public Page<AdminUserVO> getUserPage(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String username) {
        return adminService.getUserPage(page, size, username);
    }

    /**
     * 接收用户 ID 和 status，调用 AdminService 启用或禁用指定用户账号。
     */
    @PatchMapping("/users/{userId}/status")
    public void updateUserStatus(@PathVariable Long userId, @RequestParam Integer status) {
        adminService.updateUserStatus(userId, status);
    }

    /**
     * REST 风格别名：把用户状态视为用户资源的一部分更新，旧的 /status 路径继续兼容前端。
     */
    @PatchMapping("/users/{userId}")
    public void patchUser(@PathVariable Long userId, @RequestParam Integer status) {
        adminService.updateUserStatus(userId, status);
    }

    /**
     * 接收 POI 分页和名称关键词，调用 AdminService 查询 poi 表供后台维护。
     */
    @GetMapping("/pois")
    public Page<Poi> getPoiPage(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String name) {
        return adminService.getPoiPage(page, size, name);
    }

    /**
     * 接收后台新增 POI 请求体，调用 AdminService 写入 poi 表并返回新景点。
     */
    @PostMapping("/pois")
    @ResponseStatus(HttpStatus.CREATED)
    public Poi createPoi(@RequestBody Poi poi) {
        return adminService.createPoi(poi);
    }

    /**
     * 接收 POI ID 和修改后的景点数据，调用 AdminService 更新 poi 表记录。
     */
    @PutMapping("/pois")
    public void updatePoi(@RequestBody Poi poi) {
        adminService.updatePoi(poi);
    }

    /**
     * REST 风格别名：通过路径中的 POI ID 定位要更新的资源。
     */
    @PutMapping("/pois/{poiId}")
    public void updatePoiById(@PathVariable Long poiId, @RequestBody Poi poi) {
        poi.setId(poiId);
        adminService.updatePoi(poi);
    }

    /**
     * 接收 POI ID，调用 AdminService 删除后台选中的景点记录。
     */
    @DeleteMapping("/pois/{poiId}")
    public void deletePoi(@PathVariable Long poiId) {
        adminService.deletePoi(poiId);
    }

    /**
     * 接收 POI 临时关闭状态和说明，调用 AdminService 更新前台营业状态提示。
     */
    @PatchMapping("/pois/{poiId}/status")
    public void updatePoiTemporaryStatus(@PathVariable Long poiId,
                                         @RequestParam Integer temporarilyClosed,
                                         @RequestParam(required = false) String statusNote) {
        adminService.updatePoiTemporaryStatus(poiId, temporarilyClosed, statusNote);
    }

    /**
     * REST 风格别名：把临时关闭状态视为 POI 资源的局部更新。
     */
    @PatchMapping("/pois/{poiId}")
    public void patchPoi(@PathVariable Long poiId,
                         @RequestParam Integer temporarilyClosed,
                         @RequestParam(required = false) String statusNote) {
        adminService.updatePoiTemporaryStatus(poiId, temporarilyClosed, statusNote);
    }

    /**
     * 接收社区帖子分页、关键词、置顶和删除筛选，返回后台审核列表。
     */
    @GetMapping("/community/posts")
    public Page<AdminCommunityPostVO> getCommunityPostPage(@RequestParam(defaultValue = "1") int page,
                                                           @RequestParam(defaultValue = "10") int size,
                                                           @RequestParam(required = false) String keyword,
                                                           @RequestParam(required = false) Integer pinned,
                                                           @RequestParam(required = false) Integer deleted) {
        return adminService.getCommunityPostPage(page, size, keyword, pinned, deleted);
    }

    /**
     * 接收帖子 ID 和置顶状态，调用 AdminService 更新社区帖子置顶标记。
     */
    @PatchMapping("/community/posts/{id}/pin")
    public void updateCommunityPostPin(@PathVariable Long id,
                                       @RequestParam boolean pinned) {
        adminService.updateCommunityPostPin(BaseContext.getCurrentUserId(), id, pinned);
    }

    /**
     * REST 风格别名：把置顶状态视为社区帖子资源的局部更新。
     */
    @PatchMapping("/community/posts/{id}")
    public void patchCommunityPost(@PathVariable Long id,
                                   @RequestParam boolean pinned) {
        adminService.updateCommunityPostPin(BaseContext.getCurrentUserId(), id, pinned);
    }

    /**
     * 接收公开内容 ID，校验所有者或管理员权限后删除社区公开内容。
     */
    @DeleteMapping("/community/posts/{id}")
    public void deleteCommunityPost(@PathVariable Long id) {
        adminService.deleteCommunityPost(BaseContext.getCurrentUserId(), id);
    }
}
