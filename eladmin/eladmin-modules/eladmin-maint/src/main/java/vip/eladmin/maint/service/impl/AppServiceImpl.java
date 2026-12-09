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
package vip.eladmin.maint.service.impl;

import lombok.RequiredArgsConstructor;
import vip.eladmin.common.config.AuthorityConfig;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.maint.model.entity.App;
import vip.eladmin.maint.model.resp.AppExportVo;
import vip.eladmin.maint.repository.AppRepository;
import vip.eladmin.maint.service.AppService;
import vip.eladmin.maint.model.resp.AppDto;
import vip.eladmin.maint.model.query.AppQueryCriteria;
import vip.eladmin.maint.convert.AppMapper;
import vip.eladmin.maint.utils.DeployFilePaths;
import vip.eladmin.common.utils.ExcelUtil;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.common.utils.PageUtil;
import vip.eladmin.common.utils.QueryHelp;
import vip.eladmin.common.utils.ValidationUtil;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.*;

/**
* @author zhanghouying
* @date 2019-08-24
*/
@Service
@RequiredArgsConstructor
public class AppServiceImpl implements AppService {

    private final AuthorityConfig authorityConfig;
    private final AppRepository appRepository;
    private final AppMapper appMapper;

    @Override
    public PageResult<AppDto> queryAll(AppQueryCriteria criteria, Pageable pageable){
        Page<App> page = appRepository.findAll((root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root,criteria,criteriaBuilder),pageable);
        return PageUtil.toPage(page.map(appMapper::toDto));
    }

    @Override
    public List<AppDto> queryAll(AppQueryCriteria criteria){
        return appMapper.toDto(appRepository.findAll((root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root,criteria,criteriaBuilder)));
    }

    @Override
    public AppDto findById(Long id) {
        App app = appRepository.findById(id).orElseGet(App::new);
        ValidationUtil.isNull(app.getId(),"App","id",id);
        return appMapper.toDto(app);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(App resources) {
        checkScriptPermission(hasScript(resources.getStartScript()) || hasScript(resources.getDeployScript()));
        validatePaths(resources);
        resources.setId(null);
        appRepository.save(resources);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(App resources) {
        if (resources.getId() == null) {
            throw new BadRequestException("请选择要修改的应用");
        }
        App app = appRepository.findByIdForUpdate(resources.getId())
                .orElseThrow(() -> new BadRequestException("应用信息不存在"));
        checkScriptPermission(scriptChanged(resources.getStartScript(), app.getStartScript())
                || scriptChanged(resources.getDeployScript(), app.getDeployScript()));
        app.copy(resources);
        validatePaths(app);
        appRepository.save(app);
    }

    private void checkScriptPermission(boolean scriptsChanged) {
        if (scriptsChanged && !authorityConfig.isSuperAdmin()) {
            throw new BadRequestException(HttpStatus.FORBIDDEN, "只有超级管理员可以新增或修改部署脚本和启动脚本");
        }
    }

    private boolean hasScript(String script) {
        return script != null && !script.trim().isEmpty();
    }

    private boolean scriptChanged(String submitted, String saved) {
        return submitted != null && !Objects.equals(submitted, saved);
    }

    private void validatePaths(App app) {
        DeployFilePaths.appName(app.getName());
        app.setUploadPath(DeployFilePaths.directory(app.getUploadPath()));
        app.setDeployPath(DeployFilePaths.directory(app.getDeployPath()));
        app.setBackupPath(DeployFilePaths.directory(app.getBackupPath()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Set<Long> ids) {
        for (Long id : ids) {
            appRepository.deleteById(id);
        }
    }

    @Override
    public void download(List<AppDto> queryAll, HttpServletResponse response) throws IOException {
        List<AppExportVo> list = new ArrayList<>();
        for (AppDto appDto : queryAll) {
            AppExportVo vo = new AppExportVo();
            vo.setName(appDto.getName());
            vo.setPort(appDto.getPort());
            vo.setUploadPath(appDto.getUploadPath());
            vo.setDeployPath(appDto.getDeployPath());
            vo.setBackupPath(appDto.getBackupPath());
            vo.setStartScript(appDto.getStartScript());
            vo.setDeployScript(appDto.getDeployScript());
            vo.setCreateTime(appDto.getCreateTime());
            list.add(vo);
        }
        ExcelUtil.exportExcel(list, AppExportVo.class, response);
    }
}
