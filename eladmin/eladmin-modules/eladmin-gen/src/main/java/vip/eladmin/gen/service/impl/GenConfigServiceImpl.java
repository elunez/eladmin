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
package vip.eladmin.gen.service.impl;

import lombok.RequiredArgsConstructor;
import vip.eladmin.gen.model.entity.GenConfig;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.gen.repository.GenConfigRepository;
import vip.eladmin.gen.service.GenConfigService;
import vip.eladmin.gen.utils.GeneratorPaths;
import vip.eladmin.common.utils.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * @author Zheng Jie
 * @date 2019-01-14
 */
@Service
@RequiredArgsConstructor
public class GenConfigServiceImpl implements GenConfigService {

    private final GenConfigRepository genConfigRepository;

    @Value("${generator.default-author:ELADMIN}")
    private String defaultAuthor;

    @Override
    public GenConfig find(String tableName) {
        GeneratorPaths.validateTableName(tableName);
        String comment = genConfigRepository.findTableComment(tableName)
                .orElseThrow(() -> new BadRequestException("表 " + tableName + " 不存在"));
        GenConfig genConfig = genConfigRepository.findByTableName(tableName);
        if (genConfig != null) {
            return genConfig;
        }
        genConfig = new GenConfig(tableName);
        genConfig.setApiAlias(StringUtils.defaultIfBlank(comment, tableName));
        genConfig.setModuleName("eladmin-system");
        genConfig.setPack("vip.eladmin.generated");
        genConfig.setPath("generated/" + tableName);
        genConfig.setApiPath(GeneratorPaths.FRONTEND_API_PATH);
        genConfig.setAuthor(defaultAuthor);
        genConfig.setPrefix("");
        return genConfig;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public GenConfig update(String tableName, GenConfig genConfig) {
        GeneratorPaths.validateConfig(genConfig);
        if (StringUtils.isNotBlank(tableName) && !tableName.equals(genConfig.getTableName())) {
            throw new BadRequestException("表名不一致");
        }
        genConfigRepository.findTableComment(genConfig.getTableName())
                .orElseThrow(() -> new BadRequestException("表 " + genConfig.getTableName() + " 不存在"));
        GenConfig existing = genConfigRepository.findByTableName(genConfig.getTableName());
        if (existing != null) {
            genConfig.setId(existing.getId());
        }
        genConfig.setPath(GeneratorPaths.frontendViewPath(genConfig.getPath()));
        genConfig.setApiPath(GeneratorPaths.FRONTEND_API_PATH);
        return genConfigRepository.save(genConfig);
    }
}
