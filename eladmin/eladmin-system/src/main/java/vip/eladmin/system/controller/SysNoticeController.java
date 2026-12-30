package vip.eladmin.system.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import vip.eladmin.common.annotation.AllowedSortFields;
import vip.eladmin.common.annotation.Log;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.system.model.entity.SysNotice;
import vip.eladmin.system.model.query.SysNoticeQueryCriteria;
import vip.eladmin.system.model.query.UserNoticeQueryCriteria;
import vip.eladmin.system.model.req.NoticeSaveReq;
import vip.eladmin.system.model.resp.NoticeReaderVo;
import vip.eladmin.system.model.resp.NoticeUserOptionVo;
import vip.eladmin.system.model.resp.UserNoticeVo;
import vip.eladmin.system.service.SysNoticeService;

import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * 系统通知公告与个人站内信控制器
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "系统：通知公告管理")
@RequestMapping("/api/notices")
public class SysNoticeController {

    private final SysNoticeService sysNoticeService;

    @GetMapping
    @Operation(summary = "分页查询通知公告")
    @PreAuthorize("@el.check('notice:list')")
    public ResponseEntity<PageResult<SysNotice>> queryNotice(
            SysNoticeQueryCriteria criteria,
            @AllowedSortFields({"id", "title", "type", "level", "targetType", "status", "publishTime", "createTime"})
            Pageable pageable) {
        return new ResponseEntity<>(sysNoticeService.queryAll(criteria, pageable), HttpStatus.OK);
    }

    @GetMapping("/{id}")
    @Operation(summary = "查询通知公告详情")
    @PreAuthorize("@el.check('notice:list')")
    public ResponseEntity<SysNotice> getNoticeDetail(@PathVariable Long id) {
        return new ResponseEntity<>(sysNoticeService.getDetail(id), HttpStatus.OK);
    }

    @GetMapping("/{id}/readers")
    @Operation(summary = "分页查询通知已读用户")
    @PreAuthorize("@el.check('notice:list')")
    public ResponseEntity<PageResult<NoticeReaderVo>> queryNoticeReaders(
            @PathVariable Long id,
            @RequestParam(value = "blurry", required = false) String blurry,
            @RequestParam(defaultValue = "false") boolean history,
            @AllowedSortFields({"readTime", "id"})
            Pageable pageable) {
        return new ResponseEntity<>(sysNoticeService.queryReaders(id, blurry, history, pageable), HttpStatus.OK);
    }

    @GetMapping("/users")
    @Operation(summary = "搜索通知可选接收用户")
    @PreAuthorize("@el.check('notice:add', 'notice:edit')")
    public ResponseEntity<List<NoticeUserOptionVo>> searchSelectableUsers(
            @RequestParam(value = "blurry", required = false) String blurry) {
        return new ResponseEntity<>(sysNoticeService.searchSelectableUsers(blurry), HttpStatus.OK);
    }

    @Log(value = "新增通知公告", excludeParams = {"content"})
    @PostMapping
    @Operation(summary = "新增通知公告")
    @PreAuthorize("@el.check('notice:add')")
    public ResponseEntity<Object> createNotice(@Validated @RequestBody NoticeSaveReq req) {
        if (req.getId() != null) {
            throw new BadRequestException("新增通知公告不能包含 ID");
        }
        sysNoticeService.create(req);
        return new ResponseEntity<>(HttpStatus.CREATED);
    }

    @Log(value = "新增并发布通知公告", excludeParams = {"content"})
    @PostMapping("/publish")
    @Operation(summary = "新增通知公告并立即发布")
    @PreAuthorize("@el.check('notice:add') and @el.check('notice:publish')")
    public ResponseEntity<Object> createAndPublishNotice(@Validated @RequestBody NoticeSaveReq req) {
        if (req.getId() != null) {
            throw new BadRequestException("新增通知公告不能包含 ID");
        }
        sysNoticeService.createAndPublish(req);
        return new ResponseEntity<>(HttpStatus.CREATED);
    }

    @Log(value = "修改通知公告", excludeParams = {"content"})
    @PutMapping
    @Operation(summary = "修改通知公告")
    @PreAuthorize("@el.check('notice:edit')")
    public ResponseEntity<Object> updateNotice(@Validated @RequestBody NoticeSaveReq req) {
        sysNoticeService.update(req);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @Log(value = "修改并发布通知公告", excludeParams = {"content"})
    @PutMapping("/publish")
    @Operation(summary = "修改通知公告并立即发布")
    @PreAuthorize("@el.check('notice:edit') and @el.check('notice:publish')")
    public ResponseEntity<Object> updateAndPublishNotice(@Validated @RequestBody NoticeSaveReq req) {
        sysNoticeService.updateAndPublish(req);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @Log("发布通知公告")
    @PutMapping("/{id}/publish")
    @Operation(summary = "发布通知公告")
    @PreAuthorize("@el.check('notice:publish')")
    public ResponseEntity<Object> publishNotice(@PathVariable Long id) {
        sysNoticeService.publish(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @Log("撤回通知公告")
    @PutMapping("/{id}/revoke")
    @Operation(summary = "撤回通知公告")
    @PreAuthorize("@el.check('notice:publish')")
    public ResponseEntity<Object> revokeNotice(@PathVariable Long id) {
        sysNoticeService.revoke(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @Log("删除通知公告")
    @DeleteMapping
    @Operation(summary = "删除通知公告")
    @PreAuthorize("@el.check('notice:del')")
    public ResponseEntity<Object> deleteNotice(@RequestBody Set<Long> ids) {
        sysNoticeService.delete(ids);
        return new ResponseEntity<>(HttpStatus.OK);
    }

    @GetMapping("/mine")
    @Operation(summary = "查询当前用户站内信")
    public ResponseEntity<PageResult<UserNoticeVo>> queryMyNotices(
            UserNoticeQueryCriteria criteria,
            @AllowedSortFields({"id", "publishTime", "createTime"})
            Pageable pageable) {
        return new ResponseEntity<>(sysNoticeService.queryMine(criteria, pageable), HttpStatus.OK);
    }

    @GetMapping("/mine/unread-count")
    @Operation(summary = "查询当前用户未读消息数")
    public ResponseEntity<Object> countUnread() {
        return new ResponseEntity<>(Collections.singletonMap("count", sysNoticeService.countUnread()), HttpStatus.OK);
    }

    @GetMapping("/mine/{id}")
    @Operation(summary = "查看当前用户单条消息详情并自动标已读")
    public ResponseEntity<UserNoticeVo> getMyNoticeDetail(@PathVariable Long id) {
        return new ResponseEntity<>(sysNoticeService.getMineDetail(id), HttpStatus.OK);
    }

    @PutMapping("/mine/{id}/read")
    @Operation(summary = "标记单条消息为已读")
    public ResponseEntity<Object> markRead(@PathVariable Long id) {
        sysNoticeService.markRead(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @PutMapping("/mine/read-all")
    @Operation(summary = "将全部消息标为已读")
    public ResponseEntity<Object> markAllRead() {
        sysNoticeService.markAllRead();
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
}
