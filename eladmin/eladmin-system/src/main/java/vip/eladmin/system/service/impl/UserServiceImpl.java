/*
 *  Copyright 2019-2025 Zheng Jie
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package vip.eladmin.system.service.impl;

import cn.hutool.core.collection.CollUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import vip.eladmin.common.api.ConfigApi;
import vip.eladmin.common.config.properties.FileProperties;
import vip.eladmin.common.constant.SysConfigKeys;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.exception.EntityExistException;
import vip.eladmin.common.exception.EntityNotFoundException;
import vip.eladmin.system.auth.service.OnlineUserService;
import vip.eladmin.system.auth.service.UserCacheManager;
import vip.eladmin.system.model.entity.Dept;
import vip.eladmin.system.model.entity.Job;
import vip.eladmin.system.model.entity.Role;
import vip.eladmin.system.model.entity.User;
import vip.eladmin.system.model.resp.UserExportVo;
import vip.eladmin.system.model.resp.UserImportResultVo;
import vip.eladmin.system.model.req.UserImportVo;
import vip.eladmin.system.repository.DeptRepository;
import vip.eladmin.system.repository.JobRepository;
import vip.eladmin.system.repository.RoleRepository;
import vip.eladmin.system.repository.UserRepository;
import vip.eladmin.system.service.AuthorizationService;
import vip.eladmin.system.service.DataScopePermissions;
import vip.eladmin.system.service.UserService;
import vip.eladmin.system.model.resp.JobSmallDto;
import vip.eladmin.system.model.resp.PasswordResetResult;
import vip.eladmin.system.model.resp.RoleSmallDto;
import vip.eladmin.system.model.resp.UserDto;
import vip.eladmin.system.model.query.UserQueryCriteria;
import vip.eladmin.system.convert.UserMapper;
import vip.eladmin.common.constant.CacheKey;
import vip.eladmin.common.utils.ExcelUtil;
import vip.eladmin.common.utils.FileUtil;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.common.utils.PageUtil;
import vip.eladmin.common.utils.QueryHelp;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.common.utils.SecurityUtils;
import vip.eladmin.common.utils.StringUtils;
import vip.eladmin.common.utils.ValidationUtil;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.NotBlank;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 用户业务服务实现
 *
 * @author Zheng Jie
 * @date 2018-11-23
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private static final List<String> AVATAR_EXTENSIONS = Arrays.asList("gif", "jpg", "png", "jpeg");
    private static final List<String> EXCEL_EXTENSIONS = Arrays.asList("xlsx", "xls");
    private static final long IMPORT_MAX_SIZE_MB = 5L;
    private static final int IMPORT_MAX_ROWS = 2000;
    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final SecureRandom PASSWORD_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final DeptRepository deptRepository;
    private final JobRepository jobRepository;
    private final RoleRepository roleRepository;
    private final UserMapper userMapper;
    private final AuthorizationService authorizationService;
    private final FileProperties properties;
    private final RedisUtils redisUtils;
    private final UserCacheManager userCacheManager;
    private final OnlineUserService onlineUserService;
    private final PasswordEncoder passwordEncoder;
    private final TransactionTemplate transactionTemplate;
    private final ConfigApi configApi;

    /**
     * 按条件分页查询用户（数据权限过滤由 {@link UserQueryCriteria} 上的 {@code @DataScope} 自动生效）
     *
     * @param criteria 查询条件
     * @param pageable 分页与排序参数
     * @return 用户分页结果
     */
    @Override
    public PageResult<UserDto> queryAll(UserQueryCriteria criteria, Pageable pageable) {
        Page<User> page = userRepository.findAll((root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root, criteria, criteriaBuilder), pageable);
        return PageUtil.toPage(page.map(user -> sanitizeUserDto(userMapper.toDto(user))));
    }

    /**
     * 按条件查询全部匹配用户（不分页，供导出使用，受 {@code @DataScope} 数据权限约束）
     *
     * @param criteria 查询条件
     * @return 用户 DTO 列表
     */
    @Override
    public List<UserDto> queryAll(UserQueryCriteria criteria) {
        List<User> users = userRepository.findAll((root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root, criteria, criteriaBuilder));
        List<UserDto> dtos = userMapper.toDto(users);
        if (dtos != null) {
            for (UserDto dto : dtos) {
                sanitizeUserDto(dto);
            }
        }
        return dtos;
    }

    /**
     * 清理用户列表与导出响应中的敏感字段（不影响登录缓存与改密路径）
     *
     * @param dto 用户 DTO
     * @return 脱敏后的用户 DTO
     */
    private UserDto sanitizeUserDto(UserDto dto) {
        if (dto != null) {
            dto.setPassword(null);
            dto.setAvatarPath(null);
        }
        return dto;
    }

    /**
     * 按用户 ID 查询详情（优先走 Redis 缓存）
     *
     * @param id 用户 ID
     * @return 用户 DTO
     */
    @Override
    public UserDto findById(long id) {
        String key = CacheKey.USER_ID + id;
        UserDto userDto = redisUtils.get(key, UserDto.class);
        if (userDto == null) {
            User user = userRepository.findById(id).orElseGet(User::new);
            ValidationUtil.isNull(user.getId(), "用户", "id", id);
            userDto = userMapper.toDto(user);
            redisUtils.set(key, userDto, 1, TimeUnit.DAYS);
        }
        return userDto;
    }

    /**
     * 新增用户，先校验部门操作范围、可选初始角色白名单以及用户名/邮箱/手机号唯一性再落库
     *
     * @param resources 待新增的用户对象
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(User resources) {
        if (resources == null) {
            throw new BadRequestException("用户信息不能为空");
        }
        if (resources.getId() != null) {
            throw new BadRequestException("新增用户不能包含 ID");
        }
        User operator = authorizationService.getCurrentOperator();
        authorizationService.checkUserCreate(operator, resources);
        if (userRepository.findByUsername(resources.getUsername()) != null) {
            throw new EntityExistException("用户名 [" + resources.getUsername() + "] 已存在");
        }
        if (userRepository.findByEmail(resources.getEmail()) != null) {
            throw new EntityExistException("邮箱 [" + resources.getEmail() + "] 已存在");
        }
        if (userRepository.findByPhone(resources.getPhone()) != null) {
            throw new EntityExistException("手机号 [" + resources.getPhone() + "] 已存在");
        }
        User newUser = new User();
        newUser.setUsername(resources.getUsername());
        newUser.setNickName(resources.getNickName());
        newUser.setEmail(resources.getEmail());
        newUser.setPhone(resources.getPhone());
        newUser.setGender(resources.getGender());
        newUser.setEnabled(resources.getEnabled());
        newUser.setPassword(resources.getPassword());
        newUser.setDept(resources.getDept());
        newUser.setJobs(resources.getJobs() == null ? new LinkedHashSet<>() : new LinkedHashSet<>(resources.getJobs()));
        newUser.setRoles(resources.getRoles() == null ? new LinkedHashSet<>() : new LinkedHashSet<>(resources.getRoles()));
        userRepository.save(newUser);
    }

    /**
     * 更新用户基础信息与岗位关联（不修改角色），校验部门范围、白名单及唯一性，禁用或修改用户名时强制下线并清理缓存
     *
     * @param resources 待更新的用户信息
     * @throws Exception 更新过程中发生异常时抛出
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(User resources) throws Exception {
        User user = userRepository.findById(resources.getId()).orElse(null);
        if (user == null) {
            throw new BadRequestException("用户不存在");
        }
        User operator = authorizationService.getCurrentOperator();
        Set<Role> targetRoles = roleRepository.findByUserId(user.getId());
        authorizationService.checkUserUpdate(operator, user, targetRoles, resources);

        String previousUsername = user.getUsername();
        User user1 = userRepository.findByUsername(resources.getUsername());
        User user2 = userRepository.findByEmail(resources.getEmail());
        User user3 = userRepository.findByPhone(resources.getPhone());
        if (user1 != null && !user.getId().equals(user1.getId())) {
            throw new EntityExistException("用户名 [" + resources.getUsername() + "] 已存在");
        }
        if (user2 != null && !user.getId().equals(user2.getId())) {
            throw new EntityExistException("邮箱 [" + resources.getEmail() + "] 已存在");
        }
        if (user3 != null && !user.getId().equals(user3.getId())) {
            throw new EntityExistException("手机号 [" + resources.getPhone() + "] 已存在");
        }
        user.setUsername(resources.getUsername());
        user.setEmail(resources.getEmail());
        user.setEnabled(resources.getEnabled());
        user.setDept(resources.getDept());
        if (resources.getJobs() != null) {
            user.setJobs(resources.getJobs());
        }
        user.setPhone(resources.getPhone());
        user.setNickName(resources.getNickName());
        user.setGender(resources.getGender());
        // 角色分配走独立的 assignRoles 接口，此处不覆盖 user.roles
        userRepository.save(user);
        boolean usernameChanged = !Objects.equals(previousUsername, user.getUsername());
        boolean shouldKickOut = !Boolean.TRUE.equals(resources.getEnabled()) || usernameChanged;
        Long userId = user.getId();
        String currentUsername = user.getUsername();
        UserCacheManager.runAfterCommit(() -> {
            if (shouldKickOut) {
                userCacheManager.advanceAuthorizationRevision(userId);
            }
            delCaches(userId, currentUsername);
            if (usernameChanged) {
                flushCache(previousUsername);
            }
            if (shouldKickOut) {
                onlineUserService.kickOutForUsername(previousUsername);
            }
        });
    }

    /**
     * 独立分配用户角色，校验操作人的角色分配权限与白名单后替换角色绑定并刷新权限缓存
     *
     * @param userId  目标用户 ID
     * @param roleIds 新的角色 ID 集合（传空集合表示清空角色）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignRoles(Long userId, Set<Long> roleIds) {
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            throw new BadRequestException("用户不存在");
        }
        User operator = authorizationService.getCurrentOperator();
        Set<Role> existingRoles = roleRepository.findByUserId(userId);
        authorizationService.checkUserAssignRoles(operator, user, existingRoles, roleIds);

        Set<Role> managedRoles = CollUtil.isEmpty(roleIds)
                ? new LinkedHashSet<>()
                : new LinkedHashSet<>(roleRepository.findAllById(roleIds));
        user.setRoles(managedRoles);
        userRepository.save(user);

        final String username = user.getUsername();
        UserCacheManager.runAfterCommit(() -> {
            userCacheManager.advanceAuthorizationRevision(userId);
            delCaches(userId, username);
        });
    }

    /**
     * 个人中心自助修改昵称、手机号与性别
     *
     * @param resources 待修改的个人资料
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateCenter(User resources) {
        User user = userRepository.findById(resources.getId()).orElseGet(User::new);
        ValidationUtil.isNull(user.getId(), "用户", "id", resources.getId());
        User user1 = userRepository.findByPhone(resources.getPhone());
        if (user1 != null && !user.getId().equals(user1.getId())) {
            throw new EntityExistException("手机号 [" + resources.getPhone() + "] 已存在");
        }
        user.setNickName(resources.getNickName());
        user.setPhone(resources.getPhone());
        user.setGender(resources.getGender());
        userRepository.save(user);
        // 清理缓存
        delCaches(user.getId(), user.getUsername());
    }

    /**
     * 批量删除用户，校验操作权限与白名单后清理缓存、强制下线并删除用户记录
     *
     * @param ids 待删除的用户 ID 集合
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Set<Long> ids) {
        if (ids == null || ids.isEmpty() || ids.stream().anyMatch(Objects::isNull)) {
            throw new BadRequestException("请选择需要删除的用户");
        }
        List<User> targets = userRepository.findAllById(ids);
        if (targets.size() != ids.size()) {
            throw new BadRequestException("所选用户不存在或已被删除");
        }
        User operator = authorizationService.getCurrentOperator();
        authorizationService.checkUserDelete(operator, targets);

        Map<Long, String> deletedSnapshots = new LinkedHashMap<>(targets.size());
        for (User user : targets) {
            deletedSnapshots.put(user.getId(), user.getUsername());
        }
        userRepository.deleteAll(targets);
        UserCacheManager.runAfterCommit(() -> {
            for (Map.Entry<Long, String> entry : deletedSnapshots.entrySet()) {
                Long deletedId = entry.getKey();
                String deletedUsername = entry.getValue();
                delCaches(deletedId, deletedUsername);
                userCacheManager.advanceAuthorizationRevision(deletedId);
                onlineUserService.kickOutForUsername(deletedUsername);
            }
        });
    }

    /**
     * 按用户名查询用户 DTO（不存在时抛出异常）
     *
     * @param userName 用户名
     * @return 用户 DTO
     */
    @Override
    public UserDto findByName(String userName) {
        User user = userRepository.findByUsername(userName);
        if (user == null) {
            throw new EntityNotFoundException("用户 [" + userName + "] 不存在");
        } else {
            return userMapper.toDto(user);
        }
    }

    /**
     * 按用户名加载登录认证所需用户 DTO（不存在时返回 null）
     *
     * @param userName 用户名
     * @return 用户 DTO
     */
    @Override
    public UserDto getLoginData(String userName) {
        User user = userRepository.findByUsername(userName);
        if (user == null) {
            return null;
        } else {
            return userMapper.toDto(user);
        }
    }

    /**
     * 更新指定用户密码，并在事务提交后推进授权版本、清理缓存并强制下线既有在线会话
     *
     * @param username 用户名
     * @param pass     加密后的新密码
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updatePass(String username, String pass) {
        Long userId = null;
        String canonicalUsername = username;
        // 轻量查询账号 ID 与规范用户名，避免触发 User 实体的 EAGER 角色/岗位关联查询
        List<Object[]> basicRows = userRepository.findBasicByUsername(username);
        if (basicRows != null && !basicRows.isEmpty()) {
            Object[] row = basicRows.get(0);
            if (row != null && row.length >= 2) {
                if (row[0] instanceof Number) {
                    userId = ((Number) row[0]).longValue();
                }
                if (row[1] != null) {
                    String resolvedUsername = String.valueOf(row[1]);
                    if (StringUtils.isNotBlank(resolvedUsername)) {
                        canonicalUsername = resolvedUsername;
                    }
                }
            }
        }
        userRepository.updatePass(canonicalUsername, pass, new Date());
        final Long targetUserId = userId;
        final String targetUsername = canonicalUsername;
        // 事务提交后再推进授权版本、清缓存并踢出在线会话，避免提交前并发读将旧密码回填到新版本
        UserCacheManager.runAfterCommit(() -> {
            if (targetUserId != null) {
                userCacheManager.advanceAuthorizationRevision(targetUserId);
                delCaches(targetUserId, targetUsername);
            } else {
                flushCache(targetUsername);
            }
            if (!Objects.equals(username, targetUsername)) {
                flushCache(username);
            }
            onlineUserService.kickOutForUsername(targetUsername);
        });
    }

    /**
     * 批量重置目标用户密码为高强度随机密码，事务提交后推进授权版本、清理缓存、强制下线并返回各账号的一次性明文新密码
     *
     * @param ids 待重置密码的用户 ID 集合
     * @return 各账号重置结果列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<PasswordResetResult> resetPwd(Set<Long> ids) {
        if (ids == null || ids.isEmpty() || ids.stream().anyMatch(Objects::isNull)) {
            throw new BadRequestException("请选择需要重置密码的用户");
        }
        List<User> users = userRepository.findAllById(ids);
        if (users.size() != ids.size()) {
            throw new BadRequestException("没有权限重置所选用户的密码");
        }
        User operator = authorizationService.getCurrentOperator();
        authorizationService.checkUserResetPwd(operator, users);

        Date resetTime = new Date();
        List<PasswordResetResult> result = new ArrayList<>(users.size());
        Map<Long, String> resetSnapshots = new LinkedHashMap<>(users.size());
        for (User user : users) {
            byte[] random = new byte[18];
            PASSWORD_RANDOM.nextBytes(random);
            String password = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
            if (userRepository.resetPwd(user.getId(), passwordEncoder.encode(password), resetTime) != 1) {
                throw new BadRequestException("用户状态已变更，请刷新后重试");
            }
            resetSnapshots.put(user.getId(), user.getUsername());
            result.add(new PasswordResetResult(user.getUsername(), password));
        }
        // 事务提交后再失效旧版本缓存与在线会话，避免并发回填旧密码或回滚导致状态偏离
        UserCacheManager.runAfterCommit(() -> {
            for (Map.Entry<Long, String> entry : resetSnapshots.entrySet()) {
                Long resetUserId = entry.getKey();
                String resetUsername = entry.getValue();
                userCacheManager.advanceAuthorizationRevision(resetUserId);
                delCaches(resetUserId, resetUsername);
                onlineUserService.kickOutForUsername(resetUsername);
            }
        });
        return result;
    }

    /**
     * 上传并替换当前登录用户头像，校验文件大小与扩展名后删除旧头像文件
     *
     * @param multipartFile 上传的头像文件
     * @return 包含新头像文件名的结果 Map
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, String> updateAvatar(MultipartFile multipartFile) {
        // 文件大小验证
        long fallbackAvatarMaxSize = properties.getAvatarMaxSize() != null && properties.getAvatarMaxSize() > 0
                ? properties.getAvatarMaxSize()
                : 5L;
        int configuredAvatarMaxSize = configApi.getInt(SysConfigKeys.FILE_AVATAR_MAX_SIZE, (int) fallbackAvatarMaxSize);
        long avatarMaxSize = configuredAvatarMaxSize > 0 ? configuredAvatarMaxSize : fallbackAvatarMaxSize;
        FileUtil.checkSize(avatarMaxSize, multipartFile.getSize());
        // 验证文件上传的格式
        String filename = multipartFile.getOriginalFilename();
        int extensionStart = filename == null ? -1 : filename.lastIndexOf('.');
        if (extensionStart <= 0
                || !AVATAR_EXTENSIONS.contains(filename.substring(extensionStart + 1).toLowerCase(Locale.ROOT))) {
            throw new BadRequestException("文件格式错误，仅支持 gif jpg png jpeg 格式");
        }
        User user = userRepository.findByUsername(SecurityUtils.getCurrentUsername());
        String oldPath = user.getAvatarPath();
        File file = FileUtil.upload(multipartFile, properties.getPath().getAvatar());
        user.setAvatarPath(file.getPath());
        user.setAvatarName(file.getName());
        userRepository.save(user);
        deleteOldAvatarIfManaged(oldPath, file);
        @NotBlank String username = user.getUsername();
        flushCache(username);
        return new HashMap<String, String>(1) {{
            put("avatar", file.getName());
        }};
    }

    /**
     * 仅当旧头像路径位于系统配置的头像根目录内且为普通文件时执行删除，防止任意文件或目录删除
     *
     * @param oldPath   旧头像路径
     * @param newAvatar 本次新上传的头像文件
     */
    private void deleteOldAvatarIfManaged(String oldPath, File newAvatar) {
        if (StringUtils.isBlank(oldPath)) {
            return;
        }
        String avatarDirConfig = properties.getPath() == null ? null : properties.getPath().getAvatar();
        if (StringUtils.isBlank(avatarDirConfig)) {
            return;
        }
        try {
            Path rootDir = Paths.get(avatarDirConfig).toAbsolutePath().normalize();
            Path rawPath = Paths.get(oldPath);
            Path stored = rawPath.isAbsolute() ? rawPath.normalize() : rootDir.resolve(rawPath).normalize();
            if (!rawPath.isAbsolute() && !stored.startsWith(rootDir)) {
                log.warn("跳过删除非受管旧头像路径: {}", oldPath);
                return;
            }
            if (Files.notExists(stored, LinkOption.NOFOLLOW_LINKS)) {
                return;
            }
            if (!Files.isRegularFile(stored, LinkOption.NOFOLLOW_LINKS)) {
                log.warn("跳过删除非普通文件旧头像路径: {}", oldPath);
                return;
            }
            Path realRoot = rootDir.toRealPath();
            Path realFile = stored.toRealPath();
            if (!realFile.startsWith(realRoot) || realFile.equals(realRoot)) {
                log.warn("跳过删除超出头像目录范围的旧头像路径: {}", oldPath);
                return;
            }
            if (newAvatar != null && realFile.equals(newAvatar.toPath().toRealPath())) {
                return;
            }
            Files.deleteIfExists(realFile);
        } catch (IOException | InvalidPathException e) {
            log.warn("删除旧头像文件失败: {}", oldPath, e);
        }
    }

    /**
     * 更新指定用户邮箱并刷新登录缓存
     *
     * @param username 用户名
     * @param email    新邮箱地址
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateEmail(String username, String email) {
        userRepository.updateEmail(username, email);
        flushCache(username);
    }

    /**
     * 将用户列表导出为 Excel
     *
     * @param queryAll 待导出的用户 DTO 列表
     * @param response HTTP 响应对象
     * @throws IOException 写入响应流失败时抛出
     */
    @Override
    public void download(List<UserDto> queryAll, HttpServletResponse response) throws IOException {
        List<UserExportVo> list = new ArrayList<>();
        for (UserDto userDTO : queryAll) {
            List<String> roles = userDTO.getRoles() == null ? Collections.emptyList()
                    : userDTO.getRoles().stream().map(RoleSmallDto::getName).collect(Collectors.toList());
            List<String> jobs = userDTO.getJobs() == null ? Collections.emptyList()
                    : userDTO.getJobs().stream().map(JobSmallDto::getName).collect(Collectors.toList());
            UserExportVo vo = new UserExportVo();
            vo.setUsername(userDTO.getUsername());
            vo.setRoles(String.join("、", roles));
            vo.setDept(userDTO.getDept() == null ? "" : userDTO.getDept().getName());
            vo.setJobs(String.join("、", jobs));
            vo.setEmail(userDTO.getEmail());
            vo.setEnabled(Boolean.TRUE.equals(userDTO.getEnabled()) ? "启用" : "禁用");
            vo.setPhone(userDTO.getPhone());
            vo.setPwdResetTime(userDTO.getPwdResetTime());
            vo.setCreateTime(userDTO.getCreateTime());
            list.add(vo);
        }
        ExcelUtil.exportExcel(list, UserExportVo.class, response);
    }

    /**
     * 导出用户批量导入模板（附带一条可直接参考的示例数据）
     *
     * @param response HTTP 响应对象
     * @throws IOException 写入响应流失败时抛出
     */
    @Override
    public void downloadImportTemplate(HttpServletResponse response) throws IOException {
        UserImportVo sample = new UserImportVo();
        sample.setUsername("zhangsan");
        sample.setNickName("张三");
        sample.setGender("男");
        sample.setPhone("13800138000");
        sample.setEmail("zhangsan@example.com");
        sample.setDeptName("研发部");
        sample.setJobNames("全栈开发");
        sample.setEnabled("启用");
        sample.setRoleNames("普通用户");
        ExcelUtil.exportExcel(Collections.singletonList(sample), UserImportVo.class, "用户导入模板", "用户导入模板", response);
    }

    /**
     * 批量导入用户，严格复用新增/修改的数据权限、角色白名单与唯一性校验，按行原子落库并返回逐行失败明细
     *
     * @param file          上传的 Excel 文件
     * @param updateSupport 是否覆盖更新已存在的用户
     * @return 导入结果汇总对象
     */
    @Override
    public UserImportResultVo importUsers(MultipartFile file, boolean updateSupport) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("请上传非空的 Excel 文件");
        }
        String extension = FileUtil.getUploadExtension(file.getOriginalFilename()).toLowerCase(Locale.ROOT);
        if (!EXCEL_EXTENSIONS.contains(extension)) {
            throw new BadRequestException("仅支持导入 .xlsx 或 .xls 格式的 Excel 文件");
        }
        FileUtil.checkSize(IMPORT_MAX_SIZE_MB, file.getSize());

        User operator = authorizationService.getCurrentOperator();
        if (updateSupport && !authorizationService.hasPermission(operator, DataScopePermissions.USER_EDIT)) {
            throw new BadRequestException("当前账号缺少用户编辑权限，无法勾选覆盖更新");
        }

        List<UserImportVo> rows;
        try {
            rows = ExcelUtil.readExcel(file, UserImportVo.class);
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            throw new BadRequestException("解析 Excel 文件失败，请使用标准用户导入模板填写");
        }
        if (rows == null || rows.isEmpty()) {
            throw new BadRequestException("导入文件中未读取到有效用户数据，请先下载标准模板填写");
        }

        List<Map.Entry<Integer, UserImportVo>> validRows = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            UserImportVo row = rows.get(i);
            if (!isBlankImportRow(row)) {
                validRows.add(new AbstractMap.SimpleEntry<>(i + 2, row));
            }
        }
        if (validRows.isEmpty()) {
            throw new BadRequestException("导入文件中未读取到有效用户数据，请先下载标准模板填写");
        }
        if (validRows.size() > IMPORT_MAX_ROWS) {
            throw new BadRequestException("单次最多导入 " + IMPORT_MAX_ROWS + " 条用户数据");
        }

        Map<String, List<Dept>> deptByName = new HashMap<>();
        for (Dept dept : deptRepository.findAll()) {
            if (dept != null && StringUtils.isNotBlank(dept.getName())) {
                deptByName.computeIfAbsent(dept.getName().trim(), k -> new ArrayList<>()).add(dept);
            }
        }
        Map<String, Job> jobByName = new HashMap<>();
        Map<String, Job> jobByCode = new HashMap<>();
        for (Job job : jobRepository.findAll()) {
            if (job == null) {
                continue;
            }
            if (StringUtils.isNotBlank(job.getName())) {
                jobByName.put(job.getName().trim(), job);
            }
            if (StringUtils.isNotBlank(job.getJobCode())) {
                jobByCode.put(job.getJobCode().trim(), job);
            }
        }
        Map<String, Role> roleByName = new HashMap<>();
        for (Role role : roleRepository.findAll()) {
            if (role != null && StringUtils.isNotBlank(role.getName())) {
                roleByName.put(role.getName().trim(), role);
            }
        }

        String initPassword = configApi.getValue(SysConfigKeys.USER_INIT_PASSWORD, "123456");
        String defaultEncodedPassword = passwordEncoder.encode(initPassword);
        Set<String> seenUsernames = new HashSet<>();
        Set<String> seenEmails = new HashSet<>();
        Set<String> seenPhones = new HashSet<>();

        UserImportResultVo result = new UserImportResultVo();
        result.setTotalCount(validRows.size());

        for (Map.Entry<Integer, UserImportVo> entry : validRows) {
            int rowNum = entry.getKey();
            UserImportVo row = entry.getValue();
            String username = trimText(row.getUsername());
            try {
                processImportRow(rowNum, row, operator, updateSupport, defaultEncodedPassword,
                        deptByName, jobByName, jobByCode, roleByName,
                        seenUsernames, seenEmails, seenPhones, result);
            } catch (BadRequestException | EntityExistException e) {
                result.addError(rowNum, username, e.getMessage());
            } catch (Exception e) {
                result.addError(rowNum, username, "保存失败：" + e.getMessage());
            }
        }
        return result;
    }

    private void processImportRow(int rowNum, UserImportVo row, User operator, boolean updateSupport,
                                  String defaultEncodedPassword,
                                  Map<String, List<Dept>> deptByName,
                                  Map<String, Job> jobByName,
                                  Map<String, Job> jobByCode,
                                  Map<String, Role> roleByName,
                                  Set<String> seenUsernames,
                                  Set<String> seenEmails,
                                  Set<String> seenPhones,
                                  UserImportResultVo result) {
        String username = trimText(row.getUsername());
        String nickName = trimText(row.getNickName());
        String genderRaw = trimText(row.getGender());
        String phone = normalizePhone(row.getPhone());
        String email = trimText(row.getEmail());
        String deptName = trimText(row.getDeptName());
        String jobNamesRaw = trimText(row.getJobNames());
        String enabledRaw = trimText(row.getEnabled());
        String roleNamesRaw = trimText(row.getRoleNames());

        if (StringUtils.isBlank(username) || username.length() < 2 || username.length() > 20 || username.matches(".*\\s+.*")) {
            throw new BadRequestException("用户名不能为空，长度需在 2~20 位且不能包含空白字符");
        }
        if (StringUtils.isBlank(nickName) || nickName.length() < 2 || nickName.length() > 20) {
            throw new BadRequestException("昵称不能为空，长度需在 2~20 位");
        }
        final String gender = StringUtils.isBlank(genderRaw) ? "男" : genderRaw;
        if (!"男".equals(gender) && !"女".equals(gender)) {
            throw new BadRequestException("性别仅支持填写“男”或“女”");
        }
        if (StringUtils.isBlank(phone) || !PHONE_PATTERN.matcher(phone).matches()) {
            throw new BadRequestException("手机号码格式不正确，请填写 11 位大陆手机号");
        }
        if (StringUtils.isBlank(email) || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new BadRequestException("邮箱格式不正确");
        }
        Boolean enabled = parseEnabledFlag(enabledRaw);
        Dept dept = resolveDept(deptName, deptByName);
        Set<Job> jobs = resolveJobs(jobNamesRaw, jobByName, jobByCode);

        String usernameKey = username.toLowerCase(Locale.ROOT);
        String emailKey = email.toLowerCase(Locale.ROOT);
        if (seenUsernames.contains(usernameKey)) {
            throw new BadRequestException("导入文件中用户名 [" + username + "] 重复");
        }
        if (seenEmails.contains(emailKey)) {
            throw new BadRequestException("导入文件中邮箱 [" + email + "] 重复");
        }
        if (seenPhones.contains(phone)) {
            throw new BadRequestException("导入文件中手机号 [" + phone + "] 重复");
        }

        User existing = userRepository.findByUsername(username);
        if (existing == null) {
            Set<Role> roles = resolveRoles(roleNamesRaw, roleByName);
            User newUser = new User();
            newUser.setUsername(username);
            newUser.setNickName(nickName);
            newUser.setGender(gender);
            newUser.setPhone(phone);
            newUser.setEmail(email);
            newUser.setEnabled(enabled);
            newUser.setDept(dept);
            newUser.setJobs(jobs);
            newUser.setRoles(roles);
            newUser.setPassword(defaultEncodedPassword);

            authorizationService.checkUserCreate(operator, newUser);
            if (userRepository.findByEmail(email) != null) {
                throw new BadRequestException("邮箱 [" + email + "] 已被其他用户使用");
            }
            if (userRepository.findByPhone(phone) != null) {
                throw new BadRequestException("手机号 [" + phone + "] 已被其他用户使用");
            }
            transactionTemplate.executeWithoutResult(status -> userRepository.save(newUser));
            seenUsernames.add(usernameKey);
            seenEmails.add(emailKey);
            seenPhones.add(phone);
            result.setCreatedCount(result.getCreatedCount() + 1);
            return;
        }

        if (!updateSupport) {
            throw new BadRequestException("用户名 [" + username + "] 已存在，如需覆盖更新请勾选对应选项");
        }
        Set<Role> targetRoles = roleRepository.findByUserId(existing.getId());
        if (authorizationService.isAdminRoles(targetRoles)) {
            throw new BadRequestException("不允许通过批量导入覆盖超级管理员账号");
        }
        if (operator != null && Objects.equals(operator.getId(), existing.getId())) {
            throw new BadRequestException("不允许通过批量导入覆盖当前登录账号");
        }

        User candidate = new User();
        candidate.setId(existing.getId());
        candidate.setUsername(username);
        candidate.setNickName(nickName);
        candidate.setGender(gender);
        candidate.setPhone(phone);
        candidate.setEmail(email);
        candidate.setEnabled(enabled);
        candidate.setDept(dept);
        candidate.setJobs(jobs);

        authorizationService.checkUserUpdate(operator, existing, targetRoles, candidate);

        User emailOwner = userRepository.findByEmail(email);
        if (emailOwner != null && !existing.getId().equals(emailOwner.getId())) {
            throw new BadRequestException("邮箱 [" + email + "] 已被其他用户使用");
        }
        User phoneOwner = userRepository.findByPhone(phone);
        if (phoneOwner != null && !existing.getId().equals(phoneOwner.getId())) {
            throw new BadRequestException("手机号 [" + phone + "] 已被其他用户使用");
        }

        transactionTemplate.executeWithoutResult(status -> {
            User managed = userRepository.findById(existing.getId())
                    .orElseThrow(() -> new BadRequestException("用户不存在"));
            managed.setNickName(nickName);
            managed.setGender(gender);
            managed.setPhone(phone);
            managed.setEmail(email);
            managed.setEnabled(enabled);
            managed.setDept(dept);
            managed.setJobs(jobs);
            userRepository.save(managed);
        });
        if (!Boolean.TRUE.equals(enabled)) {
            userCacheManager.advanceAuthorizationRevision(existing.getId());
            onlineUserService.kickOutForUsername(existing.getUsername());
        }
        delCaches(existing.getId(), existing.getUsername());
        seenUsernames.add(usernameKey);
        seenEmails.add(emailKey);
        seenPhones.add(phone);
        result.setUpdatedCount(result.getUpdatedCount() + 1);
    }

    private boolean isBlankImportRow(UserImportVo row) {
        if (row == null) {
            return true;
        }
        return StringUtils.isBlank(row.getUsername())
                && StringUtils.isBlank(row.getNickName())
                && StringUtils.isBlank(row.getGender())
                && StringUtils.isBlank(row.getPhone())
                && StringUtils.isBlank(row.getEmail())
                && StringUtils.isBlank(row.getDeptName())
                && StringUtils.isBlank(row.getJobNames())
                && StringUtils.isBlank(row.getEnabled())
                && StringUtils.isBlank(row.getRoleNames());
    }

    private String trimText(String value) {
        return value == null ? "" : value.trim();
    }

    private String normalizePhone(String raw) {
        String phone = trimText(raw);
        if (phone.endsWith(".0")) {
            phone = phone.substring(0, phone.length() - 2);
        }
        return phone;
    }

    private Boolean parseEnabledFlag(String enabledRaw) {
        if (StringUtils.isBlank(enabledRaw)
                || "启用".equals(enabledRaw) || "激活".equals(enabledRaw)
                || "正常".equals(enabledRaw) || "是".equals(enabledRaw)
                || "true".equalsIgnoreCase(enabledRaw) || "1".equals(enabledRaw)) {
            return Boolean.TRUE;
        }
        if ("禁用".equals(enabledRaw) || "停用".equals(enabledRaw)
                || "锁定".equals(enabledRaw) || "否".equals(enabledRaw)
                || "false".equalsIgnoreCase(enabledRaw) || "0".equals(enabledRaw)) {
            return Boolean.FALSE;
        }
        throw new BadRequestException("状态值 [" + enabledRaw + "] 无效，请填写“启用”或“禁用”");
    }

    private Dept resolveDept(String deptName, Map<String, List<Dept>> deptByName) {
        if (StringUtils.isBlank(deptName)) {
            throw new BadRequestException("部门不能为空");
        }
        List<Dept> matched = deptByName.get(deptName);
        if (matched == null || matched.isEmpty()) {
            throw new BadRequestException("部门 [" + deptName + "] 不存在");
        }
        if (matched.size() > 1) {
            throw new BadRequestException("存在多个同名部门 [" + deptName + "]，请先区分部门名称");
        }
        return matched.get(0);
    }

    private Set<Job> resolveJobs(String jobNamesRaw, Map<String, Job> jobByName, Map<String, Job> jobByCode) {
        if (StringUtils.isBlank(jobNamesRaw)) {
            throw new BadRequestException("岗位不能为空");
        }
        Set<Job> jobs = new LinkedHashSet<>();
        for (String token : jobNamesRaw.split("[,，、;；]")) {
            String key = token.trim();
            if (key.isEmpty()) {
                continue;
            }
            Job job = jobByName.get(key);
            if (job == null) {
                job = jobByCode.get(key);
            }
            if (job == null) {
                throw new BadRequestException("岗位 [" + key + "] 不存在");
            }
            jobs.add(job);
        }
        if (jobs.isEmpty()) {
            throw new BadRequestException("请至少填写一个有效岗位");
        }
        return jobs;
    }

    private Set<Role> resolveRoles(String roleNamesRaw, Map<String, Role> roleByName) {
        if (StringUtils.isBlank(roleNamesRaw)) {
            return new LinkedHashSet<>();
        }
        Set<Role> roles = new LinkedHashSet<>();
        for (String token : roleNamesRaw.split("[,，、;；]")) {
            String key = token.trim();
            if (key.isEmpty()) {
                continue;
            }
            Role role = roleByName.get(key);
            if (role == null) {
                throw new BadRequestException("角色 [" + key + "] 不存在");
            }
            roles.add(role);
        }
        return roles;
    }

    /**
     * 清理用户详情缓存与登录缓存
     *
     * @param id       用户 ID
     * @param username 用户名
     */
    public void delCaches(Long id, String username) {
        redisUtils.del(CacheKey.USER_ID + id);
        flushCache(username);
    }

    /**
     * 清理登录时的用户缓存信息
     *
     * @param username 用户名
     */
    private void flushCache(String username) {
        userCacheManager.cleanUserCache(username);
    }
}
