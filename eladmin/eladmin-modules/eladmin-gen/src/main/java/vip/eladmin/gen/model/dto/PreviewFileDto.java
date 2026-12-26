package vip.eladmin.gen.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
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

    @Schema(description = "模板名称")
    private String name;

    @Schema(description = "相对生成路径")
    private String path;

    @Schema(description = "代码语言标识")
    private String language;

    @Schema(description = "渲染后的代码内容")
    private String content;
}
