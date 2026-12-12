package vip.eladmin.system.service;

import org.springframework.data.domain.Pageable;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.system.model.entity.SysNotice;
import vip.eladmin.system.model.query.SysNoticeQueryCriteria;
import vip.eladmin.system.model.query.UserNoticeQueryCriteria;
import vip.eladmin.system.model.req.NoticeSaveReq;
import vip.eladmin.system.model.resp.NoticeReaderVo;
import vip.eladmin.system.model.resp.NoticeUserOptionVo;
import vip.eladmin.system.model.resp.UserNoticeVo;

import java.util.List;
import java.util.Set;

/**
 * 系统通知公告与站内信服务接口
 */
public interface SysNoticeService {

    /**
     * 管理端分页查询通知公告
     */
    PageResult<SysNotice> queryAll(SysNoticeQueryCriteria criteria, Pageable pageable);

    /**
     * 查询单条通知公告详情（含指定接收人列表与已读统计）
     */
    SysNotice getDetail(Long id);

    /**
     * 分页查询指定通知的已读用户明细，history 为 true 时包含历史发布轮次。
     */
    PageResult<NoticeReaderVo> queryReaders(Long id, String blurry, boolean history, Pageable pageable);

    /**
     * 搜索启用的接收人选项
     */
    List<NoticeUserOptionVo> searchSelectableUsers(String blurry);

    /**
     * 新增通知公告（默认草稿状态）
     */
    SysNotice create(NoticeSaveReq req);

    /**
     * 新增通知公告并立即发布推送
     */
    SysNotice createAndPublish(NoticeSaveReq req);

    /**
     * 修改未发布或已撤回的通知公告
     */
    void update(NoticeSaveReq req);

    /**
     * 修改未发布或已撤回的通知公告并立即发布推送
     */
    void updateAndPublish(NoticeSaveReq req);

    /**
     * 发布通知公告并通过 WebSocket 实时推送
     */
    void publish(Long id);

    /**
     * 撤回已发布的通知公告并推送在线角标刷新
     */
    void revoke(Long id);

    /**
     * 批量删除非已发布状态的通知公告
     */
    void delete(Set<Long> ids);

    /**
     * 分页查询当前登录用户的个人站内信
     */
    PageResult<UserNoticeVo> queryMine(UserNoticeQueryCriteria criteria, Pageable pageable);

    /**
     * 统计当前登录用户未读消息总数
     */
    long countUnread();

    /**
     * 查看单条个人消息详情并自动标记为已读
     */
    UserNoticeVo getMineDetail(Long id);

    /**
     * 标记单条个人消息为已读
     */
    void markRead(Long id);

    /**
     * 将当前登录用户的全部可见消息标为已读
     */
    void markAllRead();
}
