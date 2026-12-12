package vip.eladmin.gen.model.dto;

import io.swagger.annotations.ApiModelProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 代码预览文件信息
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PreviewFileDto {

    @ApiModelProperty(value = "模板名称")
    private String name;

    @ApiModelProperty(value = "相对生成路径")
    private String path;

    @ApiModelProperty(value = "代码语言标识")
    private String language;

    @ApiModelProperty(value = "渲染后的代码内容")
    private String content;
}
