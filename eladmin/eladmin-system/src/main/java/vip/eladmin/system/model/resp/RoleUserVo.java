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
package vip.eladmin.system.model.resp;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;
import java.sql.Timestamp;

/**
 * 角色关联/待分配用户脱敏视图对象
 *
 * @author Zheng Jie
 * @date 2026-12-11
 */
@Data
public class RoleUserVo implements Serializable {

    @Schema(description = "用户 ID")
    private Long id;

    @Schema(description = "用户名")
    private String username;

    @Schema(description = "昵称")
    private String nickName;

    @Schema(description = "手机号")
    private String phone;

    @Schema(description = "部门 ID")
    private Long deptId;

    @Schema(description = "部门名称")
    private String deptName;

    @Schema(description = "启用状态")
    private Boolean enabled;

    @Schema(description = "创建日期")
    private Timestamp createTime;

    @Schema(description = "是否允许从当前角色取消授权")
    private Boolean canCancel;

    @Schema(description = "禁止取消授权原因")
    private String cancelDisabledReason;

    @Schema(description = "是否允许向当前角色分配")
    private Boolean canAssign;

    @Schema(description = "禁止分配原因")
    private String assignDisabledReason;
}
