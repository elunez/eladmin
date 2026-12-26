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
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import lombok.RequiredArgsConstructor;
import vip.eladmin.system.auth.service.UserCacheManager;
import vip.eladmin.system.model.entity.Menu;
import vip.eladmin.system.model.entity.Role;
import vip.eladmin.system.model.entity.User;
import vip.eladmin.system.model.resp.MenuExportVo;
import vip.eladmin.system.model.resp.MenuMetaVo;
import vip.eladmin.system.model.resp.MenuVo;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.exception.EntityExistException;
import vip.eladmin.system.repository.MenuRepository;
import vip.eladmin.system.repository.UserRepository;
import vip.eladmin.system.service.MenuService;
import vip.eladmin.system.service.RoleService;
import vip.eladmin.system.model.resp.MenuDto;
import vip.eladmin.system.model.query.MenuQueryCriteria;
import vip.eladmin.system.model.resp.RoleSmallDto;
import vip.eladmin.system.convert.MenuMapper;
import vip.eladmin.common.constant.CacheKey;
import vip.eladmin.common.constant.ElConstant;
import vip.eladmin.common.utils.ExcelUtil;
import vip.eladmin.common.utils.QueryHelp;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.common.utils.StringUtils;
import vip.eladmin.common.utils.ValidationUtil;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * @author Zheng Jie
 */
@Service
@RequiredArgsConstructor
public class MenuServiceImpl implements MenuService {

    private final MenuRepository menuRepository;
    private final UserRepository userRepository;
    private final MenuMapper menuMapper;
    private final RoleService roleService;
    private final RedisUtils redisUtils;
    private final UserCacheManager userCacheManager;

    private static final String HTTP_PRE = "http://";
    private static final String HTTPS_PRE = "https://";
    private static final String YES_STR = "是";
    private static final String NO_STR = "否";
    private static final String BAD_REQUEST = "外链必须以http://或者https://开头";
    
    @Override
    public List<MenuDto> queryAll(MenuQueryCriteria criteria, Boolean isQuery) throws Exception {
        Sort sort = Sort.by(Sort.Direction.ASC, "menuSort");
        if(Boolean.TRUE.equals(isQuery)){
            criteria.setPidIsNull(true);
            List<Field> fields = QueryHelp.getAllFields(criteria.getClass(), new ArrayList<>());
            for (Field field : fields) {
                //设置对象的访问权限，保证对private的属性的访问
                field.setAccessible(true);
                Object val = field.get(criteria);
                if("pidIsNull".equals(field.getName())){
                    continue;
                }
                if (ObjectUtil.isNotNull(val)) {
                    criteria.setPidIsNull(null);
                    break;
                }
            }
        }
        return menuMapper.toDto(menuRepository.findAll((root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root,criteria,criteriaBuilder),sort));
    }

    @Override
    public MenuDto findById(long id) {
        String key = CacheKey.MENU_ID + id;
        Menu menu = redisUtils.get(key, Menu.class);
        if(menu == null){
            menu = menuRepository.findById(id).orElseGet(Menu::new);
            ValidationUtil.isNull(menu.getId(),"菜单","id",id);
            redisUtils.set(key, menu, 1, TimeUnit.DAYS);
        }
        return menuMapper.toDto(menu);
    }

    /**
     * 用户角色改变时需清理缓存
     * @param currentUserId /
     * @return /
     */
    @Override
    public List<MenuDto> findByUser(Long currentUserId) {
        String key = userCacheManager.authorizationCacheKey(CacheKey.MENU_USER, currentUserId);
        List<Menu> menus = redisUtils.getList(key, Menu.class);
        if (CollUtil.isEmpty(menus)){
            List<RoleSmallDto> roles = roleService.findByUsersId(currentUserId);
            boolean isSuperAdmin = roles != null && roles.stream()
                    .anyMatch(role -> role != null && Role.isSuperAdminCode(role.getCode()));
            if (isSuperAdmin) {
                menus = menuRepository.findByTypeNotOrderByMenuSortAsc(2);
            } else {
                Set<Long> roleIds = roles.stream().map(RoleSmallDto::getId).collect(Collectors.toSet());
                if (roleIds.isEmpty()) {
                    return Collections.emptyList();
                }
                LinkedHashSet<Menu> data = menuRepository.findByRoleIdsAndTypeNot(roleIds, 2);
                menus = new ArrayList<>(data);
            }
            redisUtils.set(key, menus, 1, TimeUnit.DAYS);
        }
        return menus.stream().map(menuMapper::toDto).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(Menu resources) {
        normalizeMenuFields(resources);
        if(menuRepository.findByTitle(resources.getTitle()) != null){
            throw new EntityExistException("菜单标题 [" + resources.getTitle() + "] 已存在");
        }
        if(StringUtils.isNotBlank(resources.getComponentName())){
            if(menuRepository.findByComponentName(resources.getComponentName()) != null){
                throw new EntityExistException("组件名称 [" + resources.getComponentName() + "] 已存在");
            }
        }
        validateParentAndHierarchy(resources, null);
        // 计算子节点数目
        resources.setSubCount(0);
        menuRepository.save(resources);
        // 更新父节点菜单数目
        updateSubCnt(resources.getPid());
        clearSuperAdminMenuCaches();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Menu resources) {
        if(resources.getId().equals(resources.getPid())) {
            throw new BadRequestException("上级不能为自己");
        }
        normalizeMenuFields(resources);
        Menu menu = menuRepository.findById(resources.getId()).orElseGet(Menu::new);
        ValidationUtil.isNull(menu.getId(),"菜单","id",resources.getId());
        validateParentAndHierarchy(resources, menu);

        Menu menu1 = menuRepository.findByTitle(resources.getTitle());
        if(menu1 != null && !menu1.getId().equals(menu.getId())){
            throw new EntityExistException("菜单标题 [" + resources.getTitle() + "] 已存在");
        }

        Long parentId = resources.getPid();
        Set<Long> visited = new HashSet<>();
        while (parentId != null && parentId != 0L) {
            if (parentId.equals(resources.getId()) || !visited.add(parentId)) {
                throw new BadRequestException("菜单上级不能形成循环");
            }
            Menu parent = menuRepository.findById(parentId).orElse(null);
            if (parent == null) {
                break;
            }
            parentId = parent.getPid();
        }

        // 记录的父节点ID
        Long oldPid = menu.getPid();
        Long newPid = resources.getPid();

        if(StringUtils.isNotBlank(resources.getComponentName())){
            menu1 = menuRepository.findByComponentName(resources.getComponentName());
            if(menu1 != null && !menu1.getId().equals(menu.getId())){
                throw new EntityExistException("组件名称 [" + resources.getComponentName() + "] 已存在");
            }
        }
        menu.setTitle(resources.getTitle());
        menu.setComponent(resources.getComponent());
        menu.setPath(resources.getPath());
        menu.setIcon(resources.getIcon());
        menu.setIFrame(resources.getIFrame());
        menu.setPid(resources.getPid());
        menu.setMenuSort(resources.getMenuSort());
        menu.setCache(resources.getCache());
        menu.setHidden(resources.getHidden());
        menu.setComponentName(resources.getComponentName());
        menu.setPermission(resources.getPermission());
        menu.setType(resources.getType());
        menuRepository.save(menu);
        // 计算父级菜单节点数目
        updateSubCnt(oldPid);
        updateSubCnt(newPid);
        // 清理缓存
        delCaches(resources.getId());
    }

    @Override
    public Set<Menu> getChildMenus(List<Menu> menuList, Set<Menu> menuSet) {
        for (Menu menu : menuList) {
            if (!menuSet.add(menu)) {
                continue;
            }
            List<Menu> menus = menuRepository.findByPidOrderByMenuSort(menu.getId());
            if(CollUtil.isNotEmpty(menus)){
                getChildMenus(menus, menuSet);
            }
        }
        return menuSet;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Set<Menu> menuSet) {
        for (Menu menu : menuSet) {
            // 清理缓存
            delCaches(menu.getId());
            roleService.untiedMenu(menu.getId());
            menuRepository.deleteById(menu.getId());
            updateSubCnt(menu.getPid());
        }
    }

    @Override
    public List<MenuDto> getMenus(Long pid) {
        List<Menu> menus;
        if(pid != null && !pid.equals(0L)){
            menus = menuRepository.findByPidOrderByMenuSort(pid);
        } else {
            menus = menuRepository.findByPidIsNullOrderByMenuSort();
        }
        return menuMapper.toDto(menus);
    }

    @Override
    public List<MenuDto> getSuperior(MenuDto menuDto, List<Menu> menus) {
        Set<Long> visited = new HashSet<>();
        while (menuDto.getPid() != null) {
            Long parentId = menuDto.getPid();
            if (!visited.add(parentId)) {
                throw new BadRequestException("菜单上级存在循环");
            }
            menus.addAll(menuRepository.findByPidOrderByMenuSort(parentId));
            menuDto = findById(parentId);
        }
        menus.addAll(menuRepository.findByPidIsNullOrderByMenuSort());
        return menuMapper.toDto(menus);
    }

    @Override
    public List<MenuDto> buildTree(List<MenuDto> menuDtos) {
        if (CollUtil.isEmpty(menuDtos)) {
            return Collections.emptyList();
        }
        Map<Long, MenuDto> nodeMap = new LinkedHashMap<>(menuDtos.size());
        for (MenuDto menuDTO : menuDtos) {
            if (menuDTO != null && menuDTO.getId() != null) {
                menuDTO.setChildren(null);
                nodeMap.put(menuDTO.getId(), menuDTO);
            }
        }
        List<MenuDto> trees = new ArrayList<>();
        for (MenuDto menuDTO : menuDtos) {
            if (menuDTO == null) {
                continue;
            }
            Long pid = menuDTO.getPid();
            MenuDto parent = pid == null ? null : nodeMap.get(pid);
            if (parent != null && !Objects.equals(parent.getId(), menuDTO.getId())) {
                if (parent.getChildren() == null) {
                    parent.setChildren(new ArrayList<>());
                }
                parent.getChildren().add(menuDTO);
            } else {
                trees.add(menuDTO);
            }
        }
        return trees;
    }

    @Override
    public List<MenuVo> buildMenus(List<MenuDto> menuDtos) {
        List<MenuVo> list = new LinkedList<>();
        menuDtos.forEach(menuDTO -> {
                    if (menuDTO!=null){
                        List<MenuDto> menuDtoList = menuDTO.getChildren();
                        MenuVo menuVo = new MenuVo();
                        menuVo.setName(ObjectUtil.isNotEmpty(menuDTO.getComponentName())  ? menuDTO.getComponentName() : menuDTO.getTitle());
                        // 一级目录需要加斜杠，不然会报警告
                        menuVo.setPath(menuDTO.getPid() == null ? "/" + menuDTO.getPath() :menuDTO.getPath());
                        menuVo.setHidden(menuDTO.getHidden());
                        // 如果不是外链
                        if(!menuDTO.getIFrame()){
                            if(menuDTO.getPid() == null){
                                menuVo.setComponent(StringUtils.isEmpty(menuDTO.getComponent())?"Layout":menuDTO.getComponent());
                                // 如果不是一级菜单，并且菜单类型为目录，则代表是多级菜单
                            }else if(menuDTO.getType() == 0){
                                menuVo.setComponent(StringUtils.isEmpty(menuDTO.getComponent())?"ParentView":menuDTO.getComponent());
                            }else if(StringUtils.isNoneBlank(menuDTO.getComponent())){
                                menuVo.setComponent(menuDTO.getComponent());
                            }
                        }
                        menuVo.setMeta(new MenuMetaVo(menuDTO.getTitle(),menuDTO.getIcon(),!menuDTO.getCache()));
                        if(CollectionUtil.isNotEmpty(menuDtoList)){
                            menuVo.setAlwaysShow(true);
                            menuVo.setRedirect("noredirect");
                            menuVo.setChildren(buildMenus(menuDtoList));
                            // 处理是一级菜单并且没有子菜单的情况
                        } else if(menuDTO.getPid() == null){
                            MenuVo menuVo1 = getMenuVo(menuDTO, menuVo);
                            menuVo.setName(null);
                            menuVo.setMeta(null);
                            menuVo.setComponent("Layout");
                            List<MenuVo> list1 = new ArrayList<>();
                            list1.add(menuVo1);
                            menuVo.setChildren(list1);
                        }
                        list.add(menuVo);
                    }
                }
        );
        return list;
    }

    @Override
    public Menu findOne(Long id) {
        Menu menu = menuRepository.findById(id).orElseGet(Menu::new);
        ValidationUtil.isNull(menu.getId(),"菜单","id",id);
        return menu;
    }

    @Override
    public void download(List<MenuDto> menuDtos, HttpServletResponse response) throws IOException {
        List<MenuExportVo> list = new ArrayList<>();
        for (MenuDto menuDTO : menuDtos) {
            MenuExportVo vo = new MenuExportVo();
            vo.setTitle(menuDTO.getTitle());
            vo.setType(menuDTO.getType() == null || menuDTO.getType() == 0 ? "目录" : menuDTO.getType() == 1 ? "菜单" : "按钮");
            vo.setPermission(menuDTO.getPermission());
            vo.setIFrame(Boolean.TRUE.equals(menuDTO.getIFrame()) ? YES_STR : NO_STR);
            vo.setVisible(Boolean.TRUE.equals(menuDTO.getHidden()) ? NO_STR : YES_STR);
            vo.setCache(Boolean.TRUE.equals(menuDTO.getCache()) ? YES_STR : NO_STR);
            vo.setCreateTime(menuDTO.getCreateTime());
            list.add(vo);
        }
        ExcelUtil.exportExcel(list, MenuExportVo.class, response);
    }

    /**
     * 规范化菜单类型、空白及隐藏字段并校验外链格式与权限标识
     *
     * @param resources 待保存的菜单对象
     */
    private void normalizeMenuFields(Menu resources) {
        if (resources.getType() == null) {
            resources.setType(0);
        }
        int type = resources.getType();
        if (type != 0 && type != 1 && type != 2) {
            throw new BadRequestException("不支持的菜单类型");
        }
        if (Long.valueOf(0L).equals(resources.getPid())) {
            resources.setPid(null);
        }
        resources.setTitle(trimToNull(resources.getTitle()));
        resources.setPath(trimToNull(resources.getPath()));
        resources.setComponent(trimToNull(resources.getComponent()));
        resources.setComponentName(trimToNull(resources.getComponentName()));
        resources.setPermission(trimToNull(resources.getPermission()));
        resources.setIcon(trimToNull(resources.getIcon()));

        if (type == 2) {
            resources.setIcon(null);
            resources.setPath(null);
            resources.setComponent(null);
            resources.setComponentName(null);
            resources.setIFrame(false);
            resources.setCache(false);
            resources.setHidden(false);
        } else {
            boolean iFrame = Boolean.TRUE.equals(resources.getIFrame());
            resources.setIFrame(iFrame);
            resources.setHidden(Boolean.TRUE.equals(resources.getHidden()));
            if (type == 0) {
                resources.setPermission(null);
                resources.setComponent(null);
                resources.setComponentName(null);
                resources.setCache(false);
            } else {
                resources.setCache(Boolean.TRUE.equals(resources.getCache()));
                if (iFrame) {
                    resources.setPermission(null);
                    resources.setComponent(null);
                    resources.setComponentName(null);
                    resources.setCache(false);
                }
            }
            if (iFrame) {
                String path = resources.getPath();
                if (StringUtils.isBlank(path)
                        || !(path.toLowerCase(Locale.ROOT).startsWith(HTTP_PRE)
                        || path.toLowerCase(Locale.ROOT).startsWith(HTTPS_PRE))) {
                    throw new BadRequestException(BAD_REQUEST);
                }
            }
        }
        validatePermission(resources.getPermission());
    }

    /**
     * 校验父节点存在性与层级合法性（禁止在按钮下挂载节点，且含子节点时禁止改设为按钮）
     *
     * @param resources 本次提交的菜单参数
     * @param existing  已存在的菜单记录（新增时为 null）
     */
    private void validateParentAndHierarchy(Menu resources, Menu existing) {
        if (resources.getPid() != null) {
            Menu parent = menuRepository.findById(resources.getPid()).orElse(null);
            if (parent == null) {
                throw new BadRequestException("上级菜单不存在");
            }
            if (Integer.valueOf(2).equals(parent.getType())) {
                throw new BadRequestException("按钮类型下不能挂载子菜单或按钮");
            }
        }
        if (existing != null && Integer.valueOf(2).equals(resources.getType())
                && menuRepository.countByPid(existing.getId()) > 0) {
            throw new BadRequestException("存在下级菜单，不能修改为按钮类型");
        }
    }

    private String trimToNull(String value) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        return value.trim();
    }

    /**
     * 校验菜单权限标识合法性，禁止使用系统内置超级管理员保留标识或 {@code ROLE_} 前缀
     *
     * @param permission 菜单权限标识
     */
    private void validatePermission(String permission) {
        if (StringUtils.isNotBlank(permission)) {
            String trimmed = permission.trim();
            if ("admin".equalsIgnoreCase(trimmed)
                    || ElConstant.SUPER_ADMIN_ROLE.equalsIgnoreCase(trimmed)
                    || trimmed.toUpperCase(Locale.ROOT).startsWith(ElConstant.ROLE_PREFIX)) {
                throw new BadRequestException("权限标识不能使用系统保留值或以 ROLE_ 开头");
            }
        }
    }

    /**
     * 清理全部超级管理员用户的菜单缓存，确保新增/变更/删除菜单后超管侧边栏实时生效
     */
    private void clearSuperAdminMenuCaches() {
        List<Long> superAdminIds = userRepository.findIdsByRoleCode(ElConstant.SUPER_ADMIN_ROLE);
        if (CollUtil.isNotEmpty(superAdminIds)) {
            final Set<Long> ids = new LinkedHashSet<>();
            for (Long id : superAdminIds) {
                if (id != null) {
                    ids.add(id);
                }
            }
            if (!ids.isEmpty()) {
                UserCacheManager.runAfterCommit(() -> ids.forEach(userCacheManager::advanceAuthorizationRevision));
            }
        }
    }

    private void updateSubCnt(Long menuId){
        if(menuId != null){
            int count = menuRepository.countByPid(menuId);
            menuRepository.updateSubCntById(count, menuId);
        }
    }

    /**
     * 清理缓存
     * @param id 菜单ID
     */
    public void delCaches(Long id){
        List<User> users = userRepository.findByMenuId(id);
        final Set<Long> revisionUserIds = new LinkedHashSet<>();
        final Set<String> usernames = new LinkedHashSet<>();
        if (CollUtil.isNotEmpty(users)) {
            for (User user : users) {
                if (user == null) {
                    continue;
                }
                if (user.getId() != null) {
                    revisionUserIds.add(user.getId());
                }
                if (StringUtils.isNotBlank(user.getUsername())) {
                    usernames.add(user.getUsername());
                }
            }
        }
        List<Long> superAdminIds = userRepository.findIdsByRoleCode(ElConstant.SUPER_ADMIN_ROLE);
        if (CollUtil.isNotEmpty(superAdminIds)) {
            for (Long superAdminId : superAdminIds) {
                if (superAdminId != null) {
                    revisionUserIds.add(superAdminId);
                }
            }
        }
        // 清除 Role 缓存
        List<Role> roles = roleService.findInMenuId(Collections.singletonList(id));
        final Set<Long> roleIds = roles == null
                ? Collections.emptySet()
                : roles.stream().map(Role::getId).filter(Objects::nonNull).collect(Collectors.toSet());
        UserCacheManager.runAfterCommit(() -> {
            redisUtils.del(CacheKey.MENU_ID + id);
            revisionUserIds.forEach(userCacheManager::advanceAuthorizationRevision);
            usernames.forEach(userCacheManager::cleanUserCache);
            redisUtils.delByKeys(CacheKey.ROLE_ID, roleIds);
        });
    }

    /**
     * 构建前端路由
     * @param menuDTO /
     * @param menuVo /
     * @return /
     */
    private static MenuVo getMenuVo(MenuDto menuDTO, MenuVo menuVo) {
        MenuVo menuVo1 = new MenuVo();
        menuVo1.setMeta(menuVo.getMeta());
        // 非外链
        if(!menuDTO.getIFrame()){
            menuVo1.setPath("index");
            menuVo1.setName(menuVo.getName());
            menuVo1.setComponent(menuVo.getComponent());
        } else {
            menuVo1.setPath(menuDTO.getPath());
        }
        return menuVo1;
    }
}
