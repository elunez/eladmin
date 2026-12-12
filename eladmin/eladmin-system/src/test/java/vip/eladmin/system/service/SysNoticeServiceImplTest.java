package vip.eladmin.system.service;

import cn.hutool.jwt.JWTUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.system.model.entity.SysNotice;
import vip.eladmin.system.model.req.NoticeSaveReq;
import vip.eladmin.system.model.resp.NoticeReaderVo;
import vip.eladmin.system.model.resp.UserNoticeVo;
import vip.eladmin.system.repository.SysNoticeRepository;
import vip.eladmin.system.repository.SysNoticeUserRepository;
import vip.eladmin.system.service.impl.SysNoticeServiceImpl;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * {@link SysNoticeServiceImpl} 状态流转、定向校验与已读处理单元测试
 */
@ExtendWith(MockitoExtension.class)
class SysNoticeServiceImplTest {

    @Mock
    private SysNoticeRepository sysNoticeRepository;

    @Mock
    private SysNoticeUserRepository sysNoticeUserRepository;

    private SysNoticeServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new SysNoticeServiceImpl(sysNoticeRepository, sysNoticeUserRepository);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createValidatesTargetUsersAndClearsForAll() {
        NoticeSaveReq invalidTargetReq = buildSaveReq(null, "测试通知", "NOTICE", "NORMAL", "正文", "USER", null);
        assertThrows(BadRequestException.class, () -> service.create(invalidTargetReq));

        NoticeSaveReq invalidTypeReq = buildSaveReq(null, "测试通知", "OTHER", "NORMAL", "正文", "ALL", null);
        assertThrows(BadRequestException.class, () -> service.create(invalidTypeReq));

        NoticeSaveReq allReq = buildSaveReq(null, "全员公告", "ANNOUNCEMENT", "IMPORTANT", "欢迎使用", "ALL", Arrays.asList(1L, 2L));
        when(sysNoticeRepository.save(any(SysNotice.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SysNotice created = service.create(allReq);
        assertEquals(SysNoticeServiceImpl.STATUS_DRAFT, created.getStatus());
        assertNull(created.getTargetUserIds());
        verify(sysNoticeRepository).save(created);
    }

    @Test
    void updateAndDeleteRejectPublishedNotices() {
        SysNotice published = new SysNotice();
        published.setId(5L);
        published.setStatus(SysNoticeServiceImpl.STATUS_PUBLISHED);

        when(sysNoticeRepository.findForUpdate(5L)).thenReturn(Optional.of(published));
        NoticeSaveReq editReq = buildSaveReq(5L, "改标题", "NOTICE", "NORMAL", "内容", "ALL", null);
        assertThrows(BadRequestException.class, () -> service.update(editReq));

        when(sysNoticeRepository.findAllForUpdate(Collections.singleton(5L))).thenReturn(Collections.singletonList(published));
        assertThrows(BadRequestException.class, () -> service.delete(Collections.singleton(5L)));
        verify(sysNoticeRepository, never()).deleteAllByIdIn(any());
    }

    @Test
    void republishCreatesNewRecipientRecordsWithoutRemovingHistory() {
        SysNotice draft = new SysNotice();
        draft.setId(8L);
        draft.setTitle("定向站内信");
        draft.setType(SysNoticeServiceImpl.TYPE_NOTICE);
        draft.setLevel(SysNoticeServiceImpl.LEVEL_URGENT);
        draft.setContent("请尽快确认任务");
        draft.setTargetType(SysNoticeServiceImpl.TARGET_USER);
        draft.setTargetUserIds("2,3");
        draft.setStatus(SysNoticeServiceImpl.STATUS_DRAFT);

        when(sysNoticeRepository.findForUpdate(8L)).thenReturn(Optional.of(draft));
        when(sysNoticeRepository.findEnabledUsersByIds(Arrays.asList(2L, 3L))).thenReturn(Arrays.asList(
                new Object[]{2L, "u2", "用户2", "研发部"},
                new Object[]{3L, "u3", "用户3", "测试部"}
        ));

        when(sysNoticeRepository.save(draft)).thenReturn(draft);

        service.publish(8L);

        assertEquals(SysNoticeServiceImpl.STATUS_PUBLISHED, draft.getStatus());
        assertNotNull(draft.getPublishTime());
        verify(sysNoticeUserRepository).insertIgnoreRecord(8L, 1, 2L);
        verify(sysNoticeUserRepository).insertIgnoreRecord(8L, 1, 3L);
        verify(sysNoticeRepository).save(draft);

        service.revoke(8L);
        assertEquals(SysNoticeServiceImpl.STATUS_REVOKED, draft.getStatus());
        assertNotNull(draft.getRevokeTime());

        draft.setTargetUserIds("3");
        when(sysNoticeRepository.findEnabledUsersByIds(Collections.singletonList(3L))).thenReturn(
                Collections.<Object[]>singletonList(new Object[]{3L, "u3", "用户3", "测试部"}));
        service.publish(8L);

        assertEquals(2, draft.getPublishVersion());
        assertNull(draft.getRevokeTime());
        verify(sysNoticeUserRepository).insertIgnoreRecord(8L, 2, 3L);
        verify(sysNoticeUserRepository, never()).insertIgnoreRecord(8L, 2, 2L);
        verify(sysNoticeUserRepository, never()).deleteAllByNoticeIdIn(any());
    }

    @Test
    void getMineDetailEnforcesVisibilityAndMarksRead() {
        String token = JWTUtil.createToken(Collections.<String, Object>singletonMap("userId", 10L),
                "test-secret".getBytes(StandardCharsets.UTF_8));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("alice", token, AuthorityUtils.NO_AUTHORITIES));

        when(sysNoticeRepository.findMineById(99L, 10L)).thenReturn(Collections.emptyList());
        assertThrows(BadRequestException.class, () -> service.getMineDetail(99L));

        Object[] row = new Object[]{
                1L, "公告", "ANNOUNCEMENT", "NORMAL", "内容正文", "ALL",
                new Timestamp(System.currentTimeMillis()), "admin", 0, null, 0
        };
        when(sysNoticeRepository.findMineById(1L, 10L)).thenReturn(Collections.<Object[]>singletonList(row));

        UserNoticeVo detail = service.getMineDetail(1L);
        assertEquals(Boolean.TRUE, detail.getRead());
        assertNotNull(detail.getReadTime());
        verify(sysNoticeUserRepository).upsertRead(eq(1L), eq(10L), eq(0));

        service.markAllRead();
        verify(sysNoticeUserRepository).markExistingReadByUser(10L);
        verify(sysNoticeUserRepository).insertUnreadAllNoticesByUser(10L);
    }

    @Test
    void deleteRemovesDraftAndReadRecords() {
        SysNotice draft = new SysNotice();
        draft.setId(6L);
        draft.setStatus(SysNoticeServiceImpl.STATUS_REVOKED);
        HashSet<Long> ids = new HashSet<>(Collections.singletonList(6L));
        when(sysNoticeRepository.findAllForUpdate(ids)).thenReturn(Collections.singletonList(draft));

        service.delete(ids);

        verify(sysNoticeUserRepository).deleteAllByNoticeIdIn(ids);
        verify(sysNoticeRepository).deleteAllByIdIn(ids);
    }

    @Test
    void createSanitizesHtmlAndRejectsEmptyRichText() {
        NoticeSaveReq emptyRichReq = buildSaveReq(null, "空白公告", "ANNOUNCEMENT", "NORMAL", "<p><br>&nbsp;</p>", "ALL", null);
        assertThrows(BadRequestException.class, () -> service.create(emptyRichReq));

        when(sysNoticeRepository.save(any(SysNotice.class))).thenAnswer(invocation -> invocation.getArgument(0));
        NoticeSaveReq xssReq = buildSaveReq(null, "含脚本公告", "NOTICE", "IMPORTANT",
                "<script>alert(1)</script><p onclick=\"alert(2)\">安全<strong>正文</strong></p>", "ALL", null);
        SysNotice saved = service.create(xssReq);
        assertFalse(saved.getContent().contains("<script"));
        assertFalse(saved.getContent().contains("onclick"));
        assertTrue(saved.getContent().contains("<strong>正文</strong>"));

        NoticeSaveReq imageOnlyReq = buildSaveReq(null, "图片公告", "NOTICE", "NORMAL",
                "<p><img src=\"/file/pic/demo.png\" onerror=\"alert(1)\"></p>", "ALL", null);
        SysNotice savedImage = service.create(imageOnlyReq);
        assertTrue(savedImage.getContent().contains("<img"));
        assertFalse(savedImage.getContent().contains("onerror"));
    }

    @Test
    void queryReadersValidatesNoticeAndMapsRows() {
        Pageable pageable = PageRequest.of(0, 10);
        when(sysNoticeRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(BadRequestException.class, () -> service.queryReaders(99L, "admin", false, pageable));

        SysNotice existing = new SysNotice();
        existing.setId(1L);
        when(sysNoticeRepository.findById(1L)).thenReturn(Optional.of(existing));

        Timestamp readTime = new Timestamp(System.currentTimeMillis());
        Object[] row = new Object[]{1L, "admin", "管理员", "研发部", readTime, 0};
        PageImpl<Object[]> repoPage = new PageImpl<>(Collections.<Object[]>singletonList(row), pageable, 1);
        when(sysNoticeUserRepository.queryReaders(1L, "admin", false, pageable)).thenReturn(repoPage);

        PageResult<NoticeReaderVo> result = service.queryReaders(1L, " admin ", false, pageable);
        assertEquals(1L, result.getTotalElements());
        assertEquals(1, result.getContent().size());
        NoticeReaderVo reader = result.getContent().get(0);
        assertEquals(1L, reader.getUserId());
        assertEquals("admin", reader.getUsername());
        assertEquals("管理员", reader.getNickName());
        assertEquals("研发部", reader.getDeptName());
        assertEquals(readTime, reader.getReadTime());
        verify(sysNoticeUserRepository).queryReaders(1L, "admin", false, pageable);
    }

    @Test
    void createAndPublishAndUpdateAndPublishWorkAtomically() {
        when(sysNoticeRepository.findEnabledUsersByIds(Collections.singletonList(2L)))
                .thenReturn(Collections.<Object[]>singletonList(new Object[]{2L, "test", "测试", "研发部"}));
        when(sysNoticeRepository.save(any(SysNotice.class))).thenAnswer(invocation -> {
            SysNotice entity = invocation.getArgument(0);
            if (entity.getId() == null) {
                entity.setId(10L);
            }
            return entity;
        });

        NoticeSaveReq createReq = buildSaveReq(null, "即时发布", "NOTICE", "IMPORTANT",
                "<p>立即送达</p>", "USER", Collections.singletonList(2L));
        SysNotice created = service.createAndPublish(createReq);

        assertEquals(SysNoticeServiceImpl.STATUS_PUBLISHED, created.getStatus());
        assertNotNull(created.getPublishTime());
        verify(sysNoticeUserRepository).insertIgnoreRecord(10L, 1, 2L);
        verify(sysNoticeRepository, times(2)).save(any(SysNotice.class));

        SysNotice draft = new SysNotice();
        draft.setId(11L);
        draft.setStatus(SysNoticeServiceImpl.STATUS_DRAFT);
        when(sysNoticeRepository.findForUpdate(11L)).thenReturn(Optional.of(draft));

        NoticeSaveReq updateReq = buildSaveReq(11L, "修订后发布", "ANNOUNCEMENT", "NORMAL",
                "<p>全员可见</p>", "ALL", null);
        service.updateAndPublish(updateReq);

        assertEquals(SysNoticeServiceImpl.STATUS_PUBLISHED, draft.getStatus());
        assertEquals("修订后发布", draft.getTitle());
        assertNotNull(draft.getPublishTime());
    }

    private NoticeSaveReq buildSaveReq(Long id, String title, String type, String level,
                                       String content, String targetType, java.util.List<Long> targetUserIds) {
        NoticeSaveReq req = new NoticeSaveReq();
        req.setId(id);
        req.setTitle(title);
        req.setType(type);
        req.setLevel(level);
        req.setContent(content);
        req.setTargetType(targetType);
        req.setTargetUserIds(targetUserIds);
        return req;
    }
}
