/*
 *  Copyright 2019-2026 Zheng Jie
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
package vip.eladmin.system.convert;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import vip.eladmin.common.base.BaseMapper;
import vip.eladmin.system.model.entity.SysConfig;
import vip.eladmin.system.model.resp.SysConfigDto;

/**
 * 系统参数配置对象转换 Mapper
 *
 * @author Zheng Jie
 * @date 2026-12-11
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface SysConfigMapper extends BaseMapper<SysConfigDto, SysConfig> {
}
