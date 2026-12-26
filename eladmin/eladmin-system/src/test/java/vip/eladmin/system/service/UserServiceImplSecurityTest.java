package vip.eladmin.system.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import vip.eladmin.common.api.ConfigApi;
import vip.eladmin.common.config.properties.FileProperties;
import vip.eladmin.common.constant.CacheKey;
import vip.eladmin.common.constant.SysConfigKeys;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.system.auth.service.OnlineUserService;
import vip.eladmin.system.auth.service.UserCacheManager;
import vip.eladmin.system.convert.UserMapper;
import vip.eladmin.system.model.entity.Dept;
import vip.eladmin.system.model.entity.Job;
import vip.eladmin.system.model.entity.Role;
import vip.eladmin.system.model.entity.User;
import vip.eladmin.system.model.resp.PasswordResetResult;
import vip.eladmin.system.model.resp.UserDto;
import vip.eladmin.system.repository.DeptRepository;
import vip.eladmin.system.repository.JobRepository;
import vip.eladmin.system.repository.RoleRepository;
import vip.eladmin.system.repository.UserRepository;
import vip.eladmin.system.service.impl.UserServiceImpl;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * {@link UserServiceImpl} 批量赋值防护与受管旧头像安全删除单元测试
 */
@ExtendWith(MockitoExtension.class)
class UserServiceImplSecurityTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private DeptRepository deptRepository;
    @Mock
    private JobRepository jobRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private UserMapper userMapper;
    @Mock
    private AuthorizationService authorizationService;
    @Mock
    private RedisUtils redisUtils;
    @Mock
    private UserCacheManager userCacheManager;
    @Mock
    private OnlineUserService onlineUserService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private TransactionTemplate transactionTemplate;
    @Mock
    private ConfigApi configApi;

    private FileProperties fileProperties;
    private UserServiceImpl userService;

    @BeforeEach
    void setUp() {
        fileProperties = new FileProperties();
        fileProperties.setAvatarMaxSize(5L);
        userService = new UserServiceImpl(
                userRepository, deptRepository, jobRepository, roleRepository,
                userMapper, authorizationService, fileProperties, redisUtils,
                userCacheManager, onlineUserService, passwordEncoder,
                transactionTemplate, configApi
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createRejectsNonNullId() {
        User payload = new User();
        payload.setId(1L);
        payload.setUsername("attacker");

        assertThrows(BadRequestException.class, () -> userService.create(payload));
        verifyNoInteractions(authorizationService, userRepository);
    }

    @Test
    void createOnlyCopiesWhitelistedFieldsAndDropsInternalFields() {
        User operator = new User();
        operator.setId(10L);
        when(authorizationService.getCurrentOperator()).thenReturn(operator);

        Dept dept = new Dept();
        dept.setId(2L);
        Job job = new Job();
        job.setId(3L);
        Role role = new Role();
        role.setId(4L);

        User payload = new User();
        payload.setUsername("alice");
        payload.setNickName("Alice");
        payload.setEmail("alice@example.com");
        payload.setPhone("13800138000");
        payload.setGender("女");
        payload.setEnabled(true);
        payload.setPassword("encoded_pwd");
        payload.setDept(dept);
        payload.setJobs(Collections.singleton(job));
        payload.setRoles(Collections.singleton(role));
        // 模拟客户端注入服务端内部字段
        payload.setAvatarPath("/etc/passwd");
        payload.setAvatarName("evil.png");
        payload.setPwdResetTime(new Date());
        payload.setCreateBy("forged");
        payload.setUpdateBy("forged");
        payload.setCreateTime(new Timestamp(System.currentTimeMillis()));
        payload.setUpdateTime(new Timestamp(System.currentTimeMillis()));

        userService.create(payload);

        ArgumentCaptor<User> savedCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(savedCaptor.capture());
        User saved = savedCaptor.getValue();

        assertNull(saved.getId());
        assertEquals("alice", saved.getUsername());
        assertEquals("Alice", saved.getNickName());
        assertEquals("alice@example.com", saved.getEmail());
        assertEquals("13800138000", saved.getPhone());
        assertEquals("女", saved.getGender());
        assertEquals(Boolean.TRUE, saved.getEnabled());
        assertEquals("encoded_pwd", saved.getPassword());
        assertSame(dept, saved.getDept());
        assertEquals(Collections.singleton(job), saved.getJobs());
        assertEquals(Collections.singleton(role), saved.getRoles());
        assertNull(saved.getAvatarPath());
        assertNull(saved.getAvatarName());
        assertNull(saved.getPwdResetTime());
        assertNull(saved.getCreateBy());
        assertNull(saved.getUpdateBy());
        assertNull(saved.getCreateTime());
        assertNull(saved.getUpdateTime());
    }

    @Test
    void updateAvatarOnlyDeletesRegularFilesInsideAvatarRoot(@TempDir Path tempDir) throws Exception {
        Path avatarDir = Files.createDirectories(tempDir.resolve("avatar"));
        Path outsideFile = Files.write(tempDir.resolve("delete-proof.txt"), "keep".getBytes(StandardCharsets.UTF_8));
        Path nestedDir = Files.createDirectories(avatarDir.resolve("sub-dir"));
        Path nestedFile = Files.write(nestedDir.resolve("keep.txt"), "keep".getBytes(StandardCharsets.UTF_8));
        Path managedOldAvatar = Files.write(avatarDir.resolve("old-avatar.png"), new byte[]{1, 2, 3});

        FileProperties.ElPath elPath = new FileProperties.ElPath();
        elPath.setAvatar(avatarDir.toAbsolutePath().toString() + File.separator);
        fileProperties.setMac(elPath);
        fileProperties.setLinux(elPath);
        fileProperties.setWindows(elPath);

        when(configApi.getInt(eq(SysConfigKeys.FILE_AVATAR_MAX_SIZE), anyInt())).thenReturn(5);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("alice", "N/A", Collections.emptyList()));

        // 1. 外部文件不得被删除
        User user = new User();
        user.setUsername("alice");
        user.setAvatarPath(outsideFile.toAbsolutePath().toString());
        when(userRepository.findByUsername("alice")).thenReturn(user);

        MockMultipartFile upload1 = new MockMultipartFile("avatar", "a.png", "image/png", new byte[]{9, 8, 7});
        Map<String, String> res1 = userService.updateAvatar(upload1);
        assertNotNull(res1.get("avatar"));
        assertTrue(Files.exists(outsideFile), "头像目录之外的文件不得被删除");

        // 2. 头像目录内的子目录不得被递归删除
        user.setAvatarPath(nestedDir.toAbsolutePath().toString());
        MockMultipartFile upload2 = new MockMultipartFile("avatar", "b.png", "image/png", new byte[]{6, 5, 4});
        userService.updateAvatar(upload2);
        assertTrue(Files.exists(nestedDir), "目录路径不得被删除");
        assertTrue(Files.exists(nestedFile), "目录内文件不得被递归删除");

        // 3. 头像目录内的受管旧头像普通文件应正常删除
        user.setAvatarPath(managedOldAvatar.toAbsolutePath().toString());
        MockMultipartFile upload3 = new MockMultipartFile("avatar", "c.png", "image/png", new byte[]{3, 2, 1});
        userService.updateAvatar(upload3);
        assertFalse(Files.exists(managedOldAvatar), "受管旧头像文件应正常删除");
    }

    @Test
    void updateKicksOutPreviousUsernameWhenUsernameChanged() throws Exception {
        User operator = new User();
        operator.setId(1L);
        when(authorizationService.getCurrentOperator()).thenReturn(operator);

        User existing = new User();
        existing.setId(2L);
        existing.setUsername("test");
        existing.setEmail("test@example.com");
        existing.setPhone("19999999999");
        existing.setEnabled(true);
        when(userRepository.findById(2L)).thenReturn(Optional.of(existing));
        when(roleRepository.findByUserId(2L)).thenReturn(Collections.emptySet());
        when(userRepository.findByUsername("test2")).thenReturn(null);
        when(userRepository.findByEmail("test@example.com")).thenReturn(existing);
        when(userRepository.findByPhone("19999999999")).thenReturn(existing);

        User resources = new User();
        resources.setId(2L);
        resources.setUsername("test2");
        resources.setNickName("测试");
        resources.setEmail("test@example.com");
        resources.setPhone("19999999999");
        resources.setGender("男");
        resources.setEnabled(true);

        userService.update(resources);

        verify(userCacheManager).advanceAuthorizationRevision(2L);
        verify(onlineUserService).kickOutForUsername("test");
        verify(userCacheManager).cleanUserCache("test");
        verify(userCacheManager).cleanUserCache("test2");
    }

    @Test
    void updateDoesNotKickOutWhenEnabledAndUsernameUnchanged() throws Exception {
        User operator = new User();
        operator.setId(1L);
        when(authorizationService.getCurrentOperator()).thenReturn(operator);

        User existing = new User();
        existing.setId(2L);
        existing.setUsername("test");
        existing.setEmail("test@example.com");
        existing.setPhone("19999999999");
        existing.setEnabled(true);
        when(userRepository.findById(2L)).thenReturn(Optional.of(existing));
        when(roleRepository.findByUserId(2L)).thenReturn(Collections.emptySet());
        when(userRepository.findByUsername("test")).thenReturn(existing);
        when(userRepository.findByEmail("test@example.com")).thenReturn(existing);
        when(userRepository.findByPhone("19999999999")).thenReturn(existing);

        User resources = new User();
        resources.setId(2L);
        resources.setUsername("test");
        resources.setNickName("测试改昵称");
        resources.setEmail("test@example.com");
        resources.setPhone("19999999999");
        resources.setGender("男");
        resources.setEnabled(true);

        userService.update(resources);

        verify(userCacheManager, never()).advanceAuthorizationRevision(anyLong());
        verify(onlineUserService, never()).kickOutForUsername(anyString());
        verify(userCacheManager).cleanUserCache("test");
    }

    private UserDto verifiedAccount() {
        UserDto user = new UserDto();
        user.setId(1L);
        user.setUsername("admin");
        user.setPassword("old-hash");
        return user;
    }

    @Test
    void updatePassRejectsConcurrentPasswordChange() {
        assertThrows(BadRequestException.class, () -> userService.updatePass(verifiedAccount(), "encoded-new-pass"));
        verify(userRepository).updatePass(eq(1L), eq("encoded-new-pass"), any(Date.class), eq("old-hash"));
        verifyNoInteractions(userCacheManager, redisUtils, onlineUserService);
    }

    @Test
    void updatePassAdvancesRevisionClearsCachesAndKicksOutAfterCommit() {
        when(userRepository.updatePass(eq(1L), eq("encoded-new-pass"), any(Date.class), eq("old-hash"))).thenReturn(1);

        TransactionSynchronizationManager.initSynchronization();
        try {
            userService.updatePass(verifiedAccount(), "encoded-new-pass");
            verify(userRepository, never()).findBasicByUsername(anyString());
            verifyNoInteractions(userCacheManager, redisUtils, onlineUserService);

            for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
                sync.afterCommit();
            }

            verify(userCacheManager).advanceAuthorizationRevision(1L);
            verify(redisUtils).del(CacheKey.USER_ID + 1L);
            verify(userCacheManager).cleanUserCache("admin");
            verify(onlineUserService).kickOutForUsername("admin");
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void resetPwdContinuesCleanupForAllAccountsWhenRevisionUpdateFails() {
        User first = new User();
        first.setId(2L);
        first.setUsername("first");
        User second = new User();
        second.setId(3L);
        second.setUsername("second");
        HashSet<Long> ids = new HashSet<>(Arrays.asList(2L, 3L));
        when(userRepository.findAllById(ids)).thenReturn(Arrays.asList(first, second));
        when(passwordEncoder.encode(anyString())).thenReturn("encoded-random");
        when(userRepository.resetPwd(anyLong(), eq("encoded-random"), any(Date.class))).thenReturn(1);
        doThrow(new IllegalStateException("Redis unavailable")).when(userCacheManager).advanceAuthorizationRevision(2L);

        TransactionSynchronizationManager.initSynchronization();
        try {
            userService.resetPwd(ids);
            BadRequestException error = assertThrows(BadRequestException.class, () ->
                    TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit));

            assertEquals(503, error.getStatus());
            assertTrue(error.getMessage().contains("密码已更新"));
            verify(userCacheManager).cleanUserCache("first");
            verify(onlineUserService).kickOutForUsername("first");
            verify(redisUtils).del(CacheKey.USER_ID + 2L);
            verify(userCacheManager).advanceAuthorizationRevision(3L);
            verify(userCacheManager).cleanUserCache("second");
            verify(onlineUserService).kickOutForUsername("second");
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void resetPwdAdvancesRevisionClearsCachesAndKicksOutAfterCommit() {
        User operator = new User();
        operator.setId(1L);
        when(authorizationService.getCurrentOperator()).thenReturn(operator);

        User target = new User();
        target.setId(2L);
        target.setUsername("test");
        when(userRepository.findAllById(Collections.singleton(2L))).thenReturn(Collections.singletonList(target));
        when(passwordEncoder.encode(anyString())).thenReturn("encoded-random");
        when(userRepository.resetPwd(eq(2L), eq("encoded-random"), any(Date.class))).thenReturn(1);

        TransactionSynchronizationManager.initSynchronization();
        try {
            List<PasswordResetResult> results = userService.resetPwd(Collections.singleton(2L));

            assertEquals(1, results.size());
            assertEquals("test", results.get(0).getUsername());
            assertNotNull(results.get(0).getPassword());
            verifyNoInteractions(userCacheManager, redisUtils, onlineUserService);

            for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
                sync.afterCommit();
            }

            verify(userCacheManager).advanceAuthorizationRevision(2L);
            verify(redisUtils).del(CacheKey.USER_ID + 2L);
            verify(userCacheManager).cleanUserCache("test");
            verify(onlineUserService).kickOutForUsername("test");
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
