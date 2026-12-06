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
import lombok.RequiredArgsConstructor;
import vip.eladmin.modules.maint.domain.DeployHistory;
import vip.eladmin.modules.maint.domain.vo.DeployHistoryExportVo;
import vip.eladmin.modules.maint.repository.DeployHistoryRepository;
import vip.eladmin.modules.maint.service.DeployHistoryService;
import vip.eladmin.modules.maint.service.dto.DeployHistoryDto;
import vip.eladmin.modules.maint.service.dto.DeployHistoryQueryCriteria;
import vip.eladmin.modules.maint.service.mapstruct.DeployHistoryMapper;
import vip.eladmin.utils.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.Timestamp;
import java.util.*;

/**
* @author zhanghouying
* @date 2019-08-24
*/
@Service
@RequiredArgsConstructor
public class DeployHistoryServiceImpl implements DeployHistoryService {

    private final DeployHistoryRepository deployhistoryRepository;
    private final DeployHistoryMapper deployhistoryMapper;

    @Override
    public PageResult<DeployHistoryDto> queryAll(DeployHistoryQueryCriteria criteria, Pageable pageable){
        Page<DeployHistory> page = deployhistoryRepository.findAll((root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root,criteria,criteriaBuilder),pageable);
        return PageUtil.toPage(page.map(deployhistoryMapper::toDto));
    }

    @Override
    public List<DeployHistoryDto> queryAll(DeployHistoryQueryCriteria criteria){
        return deployhistoryMapper.toDto(deployhistoryRepository.findAll((root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root,criteria,criteriaBuilder)));
    }

    @Override
    public DeployHistoryDto findById(String id) {
        DeployHistory deployhistory = deployhistoryRepository.findById(id).orElseGet(DeployHistory::new);
        ValidationUtil.isNull(deployhistory.getId(),"DeployHistory","id",id);
        return deployhistoryMapper.toDto(deployhistory);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(DeployHistory resources) {
        resources.setId(IdUtil.simpleUUID());
        if (resources.getDeployDate() == null) {
            resources.setDeployDate(new Timestamp(System.currentTimeMillis()));
        }
        deployhistoryRepository.save(resources);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Set<String> ids) {
        for (String id : ids) {
            deployhistoryRepository.deleteById(id);
        }
    }

    @Override
    public void download(List<DeployHistoryDto> queryAll, HttpServletResponse response) throws IOException {
        List<DeployHistoryExportVo> list = new ArrayList<>();
        for (DeployHistoryDto deployHistoryDto : queryAll) {
            DeployHistoryExportVo vo = new DeployHistoryExportVo();
            vo.setDeployId(deployHistoryDto.getDeployId());
            vo.setAppName(deployHistoryDto.getAppName());
            vo.setIp(deployHistoryDto.getIp());
            vo.setDeployDate(deployHistoryDto.getDeployDate());
            vo.setDeployUser(deployHistoryDto.getDeployUser());
            list.add(vo);
        }
        ExcelUtil.exportExcel(list, DeployHistoryExportVo.class, response);
    }
}
