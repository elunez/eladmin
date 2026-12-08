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

import cn.hutool.core.util.StrUtil;
import lombok.RequiredArgsConstructor;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.maint.model.entity.ServerDeploy;
import vip.eladmin.maint.model.resp.ServerDeployExportVo;
import vip.eladmin.maint.repository.ServerDeployRepository;
import vip.eladmin.maint.service.ServerDeployService;
import vip.eladmin.maint.model.resp.ServerDeployDto;
import vip.eladmin.maint.model.query.ServerDeployQueryCriteria;
import vip.eladmin.maint.convert.ServerDeployMapper;
import vip.eladmin.maint.utils.ExecuteShellUtil;
import vip.eladmin.common.utils.ExcelUtil;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.common.utils.PageUtil;
import vip.eladmin.common.utils.QueryHelp;
import vip.eladmin.common.utils.ValidationUtil;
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
public class ServerDeployServiceImpl implements ServerDeployService {

    private final ServerDeployRepository serverDeployRepository;
    private final ServerDeployMapper serverDeployMapper;

    @Override
    public PageResult<ServerDeployDto> queryAll(ServerDeployQueryCriteria criteria, Pageable pageable){
        Page<ServerDeploy> page = serverDeployRepository.findAll((root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root,criteria,criteriaBuilder),pageable);
        return PageUtil.toPage(page.map(serverDeployMapper::toDto));
    }

    @Override
    public List<ServerDeployDto> queryAll(ServerDeployQueryCriteria criteria){
        return serverDeployMapper.toDto(serverDeployRepository.findAll((root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root,criteria,criteriaBuilder)));
    }

    @Override
    public ServerDeployDto findById(Long id) {
        ServerDeploy server = serverDeployRepository.findById(id).orElseGet(ServerDeploy::new);
        ValidationUtil.isNull(server.getId(),"ServerDeploy","id",id);
        return serverDeployMapper.toDto(server);
    }

    @Override
    public ServerDeployDto findByIp(String ip) {
        ServerDeploy deploy = serverDeployRepository.findByIp(ip);
        return serverDeployMapper.toDto(deploy);
    }

    @Override
    public Boolean testConnect(ServerDeploy resources) {
        ServerDeploy connection = resources;
        if (resources.getId() != null && StrUtil.isEmpty(resources.getPassword())) {
            connection = serverDeployRepository.findById(resources.getId())
                    .orElseThrow(() -> new BadRequestException("服务器配置不存在"));
            validateStoredConnection(connection, resources);
        }
        ExecuteShellUtil executeShellUtil = null;
        try {
            executeShellUtil = new ExecuteShellUtil(connection.getIp(), connection.getAccount(), connection.getPassword(), connection.getPort());
            return executeShellUtil.execute("ls")==0;
        } catch (Exception e) {
            return false;
        }finally {
            if (executeShellUtil != null) {
                executeShellUtil.close();
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(ServerDeploy resources) {
		serverDeployRepository.save(resources);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(ServerDeploy resources) {
        ServerDeploy serverDeploy = serverDeployRepository.findByIdForUpdate(resources.getId())
                .orElseThrow(() -> new BadRequestException("服务器配置不存在"));
        if (StrUtil.isEmpty(resources.getPassword())) {
            validateStoredConnection(serverDeploy, resources);
            resources.setPassword(null);
        }
        serverDeploy.copy(resources);
        serverDeployRepository.save(serverDeploy);
    }

    private void validateStoredConnection(ServerDeploy saved, ServerDeploy resources) {
        if ((resources.getIp() != null && !Objects.equals(resources.getIp(), saved.getIp()))
                || (resources.getPort() != null && !Objects.equals(resources.getPort(), saved.getPort()))
                || (resources.getAccount() != null && !Objects.equals(resources.getAccount(), saved.getAccount()))) {
            throw new BadRequestException("修改服务器地址、端口或账号时，请重新填写密码");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Set<Long> ids) {
        for (Long id : ids) {
            serverDeployRepository.deleteById(id);
        }
    }

    @Override
    public void download(List<ServerDeployDto> queryAll, HttpServletResponse response) throws IOException {
        List<ServerDeployExportVo> list = new ArrayList<>();
        for (ServerDeployDto deployDto : queryAll) {
            ServerDeployExportVo vo = new ServerDeployExportVo();
            vo.setName(deployDto.getName());
            vo.setIp(deployDto.getIp());
            vo.setPort(deployDto.getPort());
            vo.setAccount(deployDto.getAccount());
            vo.setCreateTime(deployDto.getCreateTime());
            list.add(vo);
        }
        ExcelUtil.exportExcel(list, ServerDeployExportVo.class, response);
    }
}
