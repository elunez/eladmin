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
package vip.eladmin.tools.model.req;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import javax.validation.constraints.NotBlank;

/**
 * 支付宝网页支付测试下单参数
 *
 * @author Zheng Jie
 * @date 2018-12-31
 */
@Data
public class TradeVo {

    @NotBlank(message = "商品描述不能为空")
    @ApiModelProperty(value = "商品描述")
    private String body;

    @NotBlank(message = "商品名称不能为空")
    @ApiModelProperty(value = "商品名称")
    private String subject;

    @ApiModelProperty(value = "商户订单号", hidden = true)
    private String outTradeNo;

    @NotBlank(message = "商品价格不能为空")
    @ApiModelProperty(value = "价格")
    private String totalAmount;
}
