package vip.eladmin.gen.model.dto;

import io.swagger.annotations.ApiModelProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.List;

/**
 * 代码生成器环境与模块元信息
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class GeneratorMetaDto {

    @ApiModelProperty(value = "是否允许直接生成到本地源码目录")
    private Boolean generatorEnabled;

    @ApiModelProperty(value = "可选后端模块列表")
    private List<String> modules;
}
