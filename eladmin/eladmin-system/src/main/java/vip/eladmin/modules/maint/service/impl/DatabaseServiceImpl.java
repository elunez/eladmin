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
package vip.eladmin.modules.maint.service.impl;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import lombok.RequiredArgsConstructor;
import vip.eladmin.exception.BadRequestException;
import vip.eladmin.modules.maint.domain.Database;
import vip.eladmin.modules.maint.domain.vo.DatabaseExportVo;
import vip.eladmin.modules.maint.repository.DatabaseRepository;
import vip.eladmin.modules.maint.service.DatabaseService;
import vip.eladmin.modules.maint.service.dto.DatabaseDto;
import vip.eladmin.modules.maint.service.dto.DatabaseQueryCriteria;
import vip.eladmin.modules.maint.service.mapstruct.DatabaseMapper;
import vip.eladmin.modules.maint.util.SqlUtils;
import vip.eladmin.utils.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
public class DatabaseServiceImpl implements DatabaseService {

    private final DatabaseRepository databaseRepository;
    private final DatabaseMapper databaseMapper;
    private final SqlUtils sqlUtils;

    @Override
    public PageResult<DatabaseDto> queryAll(DatabaseQueryCriteria criteria, Pageable pageable){
        Page<Database> page = databaseRepository.findAll((root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root,criteria,criteriaBuilder),pageable);
        return PageUtil.toPage(page.map(database -> {
            DatabaseDto dto = databaseMapper.toDto(database);
            dto.setJdbcUrl(sqlUtils.visibleJdbcUrl(database.getJdbcUrl()));
            return dto;
        }));
    }

    @Override
    public List<DatabaseDto> queryAll(DatabaseQueryCriteria criteria){
        return databaseMapper.toDto(databaseRepository.findAll((root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root,criteria,criteriaBuilder)));
    }

    @Override
    public DatabaseDto findById(String id) {
        Database database = databaseRepository.findById(id).orElseGet(Database::new);
        ValidationUtil.isNull(database.getId(),"Database","id",id);
        return databaseMapper.toDto(database);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(Database resources) {
        sqlUtils.validateJdbcUrl(resources.getJdbcUrl());
        resources.setId(IdUtil.simpleUUID());
        databaseRepository.save(resources);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Database resources) {
        Database database = databaseRepository.findByIdForUpdate(resources.getId())
                .orElseThrow(() -> new BadRequestException("数据库配置不存在"));
        if (StrUtil.isEmpty(resources.getPwd())) {
            validateStoredConnection(database, resources);
            resources.setPwd(null);
        }
        if (StrUtil.isEmpty(resources.getJdbcUrl())) {
            resources.setJdbcUrl(null);
        }
        database.copy(resources);
        sqlUtils.validateJdbcUrl(database.getJdbcUrl());
        databaseRepository.save(database);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Set<String> ids) {
        for (String id : ids) {
            databaseRepository.deleteById(id);
        }
    }

    @Override
    public boolean testConnection(Database resources) {
        String jdbcUrl = resources.getJdbcUrl();
        String userName = resources.getUserName();
        String password = resources.getPwd();
        if (StrUtil.isNotEmpty(resources.getId()) && (StrUtil.isEmpty(jdbcUrl) || StrUtil.isEmpty(password))) {
            Database saved = databaseRepository.findById(resources.getId())
                    .orElseThrow(() -> new BadRequestException("数据库配置不存在"));
            if (StrUtil.isEmpty(password)) {
                validateStoredConnection(saved, resources);
                password = saved.getPwd();
            }
            jdbcUrl = StrUtil.isEmpty(jdbcUrl) ? saved.getJdbcUrl() : jdbcUrl;
            userName = userName == null ? saved.getUserName() : userName;
        }
        return sqlUtils.testConnection(jdbcUrl, userName, password);
    }

    private void validateStoredConnection(Database saved, Database resources) {
        if ((StrUtil.isNotEmpty(resources.getJdbcUrl()) && !Objects.equals(resources.getJdbcUrl(), saved.getJdbcUrl()))
                || (resources.getUserName() != null && !Objects.equals(resources.getUserName(), saved.getUserName()))) {
            throw new BadRequestException("修改 JDBC 连接地址或用户名时，请重新填写数据库密码");
        }
    }

    @Override
    public void download(List<DatabaseDto> queryAll, HttpServletResponse response) throws IOException {
        List<DatabaseExportVo> list = new ArrayList<>();
        for (DatabaseDto databaseDto : queryAll) {
            DatabaseExportVo vo = new DatabaseExportVo();
            vo.setName(databaseDto.getName());
            vo.setJdbcUrl(sqlUtils.visibleJdbcUrl(databaseDto.getJdbcUrl()));
            vo.setUserName(databaseDto.getUserName());
            vo.setCreateTime(databaseDto.getCreateTime());
            list.add(vo);
        }
        ExcelUtil.exportExcel(list, DatabaseExportVo.class, response);
    }
}
