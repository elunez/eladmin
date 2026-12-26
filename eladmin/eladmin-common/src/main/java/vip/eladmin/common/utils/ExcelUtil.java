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
package vip.eladmin.common.utils;

import org.apache.fesod.sheet.ExcelWriter;
import org.apache.fesod.sheet.FesodSheet;
import org.apache.fesod.sheet.converters.Converter;
import org.apache.fesod.sheet.converters.ConverterKeyBuild;
import org.apache.fesod.sheet.converters.ReadConverterContext;
import org.apache.fesod.sheet.converters.WriteConverterContext;
import org.apache.fesod.sheet.enums.CellDataTypeEnum;
import org.apache.fesod.sheet.metadata.data.ReadCellData;
import org.apache.fesod.sheet.metadata.data.WriteCellData;
import org.apache.fesod.sheet.metadata.property.ExcelContentProperty;
import org.apache.fesod.sheet.read.listener.PageReadListener;
import org.apache.fesod.sheet.read.listener.ReadListener;
import org.apache.fesod.sheet.write.handler.CellWriteHandler;
import org.apache.fesod.sheet.write.handler.SheetWriteHandler;
import org.apache.fesod.sheet.write.handler.context.CellWriteHandlerContext;
import org.apache.fesod.sheet.write.handler.context.SheetWriteHandlerContext;
import org.apache.fesod.sheet.write.metadata.WriteSheet;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.DefaultIndexedColorMap;
import org.apache.poi.xssf.usermodel.IndexedColorMap;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.springframework.web.multipart.MultipartFile;
import vip.eladmin.common.exception.BadRequestException;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * 基于 Apache Fesod（原 FastExcel）的通用 Excel 导入导出工具类
 *
 * @author Zheng Jie
 */
public final class ExcelUtil {

    private static final String DEFAULT_FILE_NAME = "file";
    private static final String DEFAULT_SHEET_NAME = "数据";
    private static final int DEFAULT_BATCH_SIZE = 100;
    private static final String DEFAULT_DATE_TIME_PATTERN = "yyyy-MM-dd HH:mm:ss";
    private static final DateTimeFormatter DEFAULT_DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern(DEFAULT_DATE_TIME_PATTERN);
    private static final DateTimeFormatter SLASH_DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss");
    private static final DateTimeFormatter DEFAULT_DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private static final TimestampConverter TIMESTAMP_CONVERTER = new TimestampConverter();
    private static final DateStringConverter DATE_CONVERTER = new DateStringConverter();
    private static final FormulaSanitizingCellWriteHandler FORMULA_SANITIZING_HANDLER = new FormulaSanitizingCellWriteHandler();
    private static final FreezeHeaderSheetWriteHandler FREEZE_HEADER_HANDLER = new FreezeHeaderSheetWriteHandler();

    private ExcelUtil() {
    }

    /**
     * 导出强类型 Excel（基于 {@code @ExcelProperty} 模型），流式直写响应并自动防公式注入与自适应列宽
     *
     * @param data     待导出数据列表
     * @param head     导出模型类型
     * @param response HTTP 响应对象
     * @param <T>      导出模型泛型
     * @throws IOException 写入响应流失败时抛出
     */
    public static <T> void exportExcel(List<T> data, Class<T> head, HttpServletResponse response) throws IOException {
        exportExcel(data, head, DEFAULT_FILE_NAME, DEFAULT_SHEET_NAME, response);
    }

    /**
     * 导出强类型 Excel（支持自定义文件名与 Sheet 名）
     *
     * @param data      待导出数据列表
     * @param head      导出模型类型
     * @param fileName  下载文件名（无需携带 .xlsx 后缀）
     * @param sheetName 工作表名称
     * @param response  HTTP 响应对象
     * @param <T>       导出模型泛型
     * @throws IOException 写入响应流失败时抛出
     */
    public static <T> void exportExcel(List<T> data, Class<T> head, String fileName, String sheetName,
                                       HttpServletResponse response) throws IOException {
        prepareExcelResponse(response, fileName);
        List<T> safeData = data == null ? Collections.emptyList() : data;
        ExcelWriter excelWriter = null;
        try {
            excelWriter = FesodSheet.write(response.getOutputStream(), head)
                    .autoCloseStream(false)
                    .useDefaultStyle(false)
                    .registerConverter(TIMESTAMP_CONVERTER)
                    .registerConverter(DATE_CONVERTER)
                    .registerWriteHandler(FORMULA_SANITIZING_HANDLER)
                    .registerWriteHandler(FREEZE_HEADER_HANDLER)
                    .registerWriteHandler(new ModernTableStyleHandler())
                    .build();
            registerDateTimeWriteConverters(excelWriter);
            WriteSheet writeSheet = FesodSheet.writerSheet(resolveSheetName(sheetName)).build();
            excelWriter.write(safeData, writeSheet);
            excelWriter.finish();
        } catch (Exception e) {
            finishQuietly(excelWriter);
            resetResponseIfUncommitted(response);
            throw e;
        }
    }

    /**
     * 导出动态表头 Excel（用于兼容历史 {@code List<Map<String, Object>>} 调用场景）
     *
     * @param list     按行组织的键值数据，建议每行使用 {@code LinkedHashMap} 保持列顺序
     * @param response HTTP 响应对象
     * @throws IOException 写入响应流失败时抛出
     */
    public static void exportDynamicExcel(List<Map<String, Object>> list, HttpServletResponse response) throws IOException {
        exportDynamicExcel(list, DEFAULT_FILE_NAME, DEFAULT_SHEET_NAME, response);
    }

    /**
     * 导出动态表头 Excel（支持自定义文件名与 Sheet 名）
     *
     * @param list      按行组织的键值数据
     * @param fileName  下载文件名（无需携带 .xlsx 后缀）
     * @param sheetName 工作表名称
     * @param response  HTTP 响应对象
     * @throws IOException 写入响应流失败时抛出
     */
    public static void exportDynamicExcel(List<Map<String, Object>> list, String fileName, String sheetName,
                                          HttpServletResponse response) throws IOException {
        prepareExcelResponse(response, fileName);
        List<List<String>> heads = new ArrayList<>();
        List<List<Object>> rows = new ArrayList<>();
        if (list != null && !list.isEmpty()) {
            List<String> keys = new ArrayList<>(list.get(0).keySet());
            for (String key : keys) {
                heads.add(Collections.singletonList(key));
            }
            for (Map<String, Object> item : list) {
                List<Object> row = new ArrayList<>(keys.size());
                for (String key : keys) {
                    row.add(normalizeDynamicCellValue(item.get(key)));
                }
                rows.add(row);
            }
        }
        ExcelWriter excelWriter = null;
        try {
            excelWriter = FesodSheet.write(response.getOutputStream())
                    .head(heads)
                    .autoCloseStream(false)
                    .useDefaultStyle(false)
                    .registerConverter(TIMESTAMP_CONVERTER)
                    .registerConverter(DATE_CONVERTER)
                    .registerWriteHandler(FORMULA_SANITIZING_HANDLER)
                    .registerWriteHandler(FREEZE_HEADER_HANDLER)
                    .registerWriteHandler(new ModernTableStyleHandler())
                    .build();
            registerDateTimeWriteConverters(excelWriter);
            WriteSheet writeSheet = FesodSheet.writerSheet(resolveSheetName(sheetName)).build();
            excelWriter.write(rows, writeSheet);
            excelWriter.finish();
        } catch (Exception e) {
            finishQuietly(excelWriter);
            resetResponseIfUncommitted(response);
            throw e;
        }
    }

    /**
     * 同步读取 Excel 首个工作表为对象列表（适合中小体量数据导入）
     *
     * @param inputStream Excel 文件输入流
     * @param head        导入模型类型
     * @param <T>         导入模型泛型
     * @return 解析后的对象列表
     */
    public static <T> List<T> readExcel(InputStream inputStream, Class<T> head) {
        return FesodSheet.read(inputStream)
                .head(head)
                .registerConverter(TIMESTAMP_CONVERTER)
                .registerConverter(DATE_CONVERTER)
                .sheet()
                .doReadSync();
    }

    /**
     * 同步读取上传的 Excel 文件为对象列表（适合中小体量数据导入）
     *
     * @param file 上传的 Excel 文件
     * @param head 导入模型类型
     * @param <T>  导入模型泛型
     * @return 解析后的对象列表
     * @throws IOException 读取文件流失败时抛出
     */
    public static <T> List<T> readExcel(MultipartFile file, Class<T> head) throws IOException {
        validateMultipartFile(file);
        try (InputStream inputStream = file.getInputStream()) {
            return readExcel(inputStream, head);
        }
    }

    /**
     * 流式分批读取 Excel（基于 {@link PageReadListener}，适合大文件低内存导入）
     *
     * @param inputStream   Excel 文件输入流
     * @param head          导入模型类型
     * @param batchConsumer 每批次数据消费回调
     * @param batchSize     每批次条数（小于等于 0 时默认 100）
     * @param <T>           导入模型泛型
     */
    public static <T> void readExcel(InputStream inputStream, Class<T> head,
                                     Consumer<List<T>> batchConsumer, int batchSize) {
        int resolvedBatchSize = batchSize > 0 ? batchSize : DEFAULT_BATCH_SIZE;
        readExcel(inputStream, head, new PageReadListener<>(batchConsumer, resolvedBatchSize));
    }

    /**
     * 流式分批读取上传的 Excel 文件（适合大文件低内存导入）
     *
     * @param file          上传的 Excel 文件
     * @param head          导入模型类型
     * @param batchConsumer 每批次数据消费回调
     * @param batchSize     每批次条数（小于等于 0 时默认 100）
     * @param <T>           导入模型泛型
     * @throws IOException 读取文件流失败时抛出
     */
    public static <T> void readExcel(MultipartFile file, Class<T> head,
                                     Consumer<List<T>> batchConsumer, int batchSize) throws IOException {
        validateMultipartFile(file);
        try (InputStream inputStream = file.getInputStream()) {
            readExcel(inputStream, head, batchConsumer, batchSize);
        }
    }

    /**
     * 使用自定义监听器流式读取 Excel（适合需要逐行校验或错误汇总的复杂导入场景）
     *
     * @param inputStream  Excel 文件输入流
     * @param head         导入模型类型
     * @param readListener 自定义读取监听器
     * @param <T>          导入模型泛型
     */
    public static <T> void readExcel(InputStream inputStream, Class<T> head, ReadListener<T> readListener) {
        FesodSheet.read(inputStream, head, readListener)
                .registerConverter(TIMESTAMP_CONVERTER)
                .registerConverter(DATE_CONVERTER)
                .sheet()
                .doRead();
    }

    private static void registerDateTimeWriteConverters(ExcelWriter excelWriter) {
        excelWriter.writeContext().writeWorkbookHolder().converterMap()
                .put(ConverterKeyBuild.buildKey(Timestamp.class, (CellDataTypeEnum) null), TIMESTAMP_CONVERTER);
        excelWriter.writeContext().writeWorkbookHolder().converterMap()
                .put(ConverterKeyBuild.buildKey(Timestamp.class, CellDataTypeEnum.STRING), TIMESTAMP_CONVERTER);
        excelWriter.writeContext().writeWorkbookHolder().converterMap()
                .put(ConverterKeyBuild.buildKey(Timestamp.class, CellDataTypeEnum.DATE), TIMESTAMP_CONVERTER);
        excelWriter.writeContext().writeWorkbookHolder().converterMap()
                .put(ConverterKeyBuild.buildKey(Date.class, (CellDataTypeEnum) null), DATE_CONVERTER);
        excelWriter.writeContext().writeWorkbookHolder().converterMap()
                .put(ConverterKeyBuild.buildKey(Date.class, CellDataTypeEnum.STRING), DATE_CONVERTER);
        excelWriter.writeContext().writeWorkbookHolder().converterMap()
                .put(ConverterKeyBuild.buildKey(Date.class, CellDataTypeEnum.DATE), DATE_CONVERTER);
    }

    private static void finishQuietly(ExcelWriter excelWriter) {
        if (excelWriter != null) {
            try {
                excelWriter.finish();
            } catch (Exception ignored) {
                // 保留原始导出异常，避免清理阶段异常掩盖根因
            }
        }
    }

    private static void resetResponseIfUncommitted(HttpServletResponse response) {
        if (!response.isCommitted()) {
            response.reset();
        }
    }

    private static void validateMultipartFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("请上传非空的 Excel 文件");
        }
    }

    private static void prepareExcelResponse(HttpServletResponse response, String fileName) {
        String resolvedName = resolveFileName(fileName);
        String encodedName = encodeFileName(resolvedName);
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Content-Disposition",
                "attachment;filename=" + encodedName + ".xlsx;filename*=utf-8''" + encodedName + ".xlsx");
    }

    private static String resolveFileName(String fileName) {
        if (fileName == null || fileName.trim().isEmpty()) {
            return DEFAULT_FILE_NAME;
        }
        String trimmed = fileName.trim();
        if (trimmed.toLowerCase().endsWith(".xlsx")) {
            trimmed = trimmed.substring(0, trimmed.length() - 5);
        }
        return trimmed.isEmpty() ? DEFAULT_FILE_NAME : trimmed;
    }

    private static String resolveSheetName(String sheetName) {
        return (sheetName == null || sheetName.trim().isEmpty()) ? DEFAULT_SHEET_NAME : sheetName.trim();
    }

    private static String encodeFileName(String fileName) {
        try {
            return URLEncoder.encode(fileName, StandardCharsets.UTF_8.name()).replaceAll("\\+", "%20");
        } catch (UnsupportedEncodingException e) {
            return DEFAULT_FILE_NAME;
        }
    }

    private static Object normalizeDynamicCellValue(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Timestamp) {
            return DEFAULT_DATE_TIME_FORMATTER.format(((Timestamp) value).toLocalDateTime());
        }
        if (value instanceof Date) {
            LocalDateTime ldt = ((Date) value).toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
            return DEFAULT_DATE_TIME_FORMATTER.format(ldt);
        }
        if (value instanceof LocalDateTime) {
            return DEFAULT_DATE_TIME_FORMATTER.format((LocalDateTime) value);
        }
        if (value instanceof LocalDate) {
            return DEFAULT_DATE_FORMATTER.format((LocalDate) value);
        }
        if (value instanceof Collection<?>) {
            return ((Collection<?>) value).stream()
                    .map(item -> item == null ? "" : String.valueOf(item))
                    .collect(Collectors.joining("、"));
        }
        if (value instanceof String || value instanceof Number || value instanceof Boolean) {
            return value;
        }
        return String.valueOf(value);
    }

    private static String extractDateFormatPattern(ExcelContentProperty contentProperty) {
        if (contentProperty != null
                && contentProperty.getDateTimeFormatProperty() != null
                && contentProperty.getDateTimeFormatProperty().getFormat() != null
                && !contentProperty.getDateTimeFormatProperty().getFormat().trim().isEmpty()) {
            return contentProperty.getDateTimeFormatProperty().getFormat().trim();
        }
        return null;
    }

    private static DateTimeFormatter resolveDateTimeFormatter(ExcelContentProperty contentProperty) {
        String customFormat = extractDateFormatPattern(contentProperty);
        return customFormat == null ? DEFAULT_DATE_TIME_FORMATTER : DateTimeFormatter.ofPattern(customFormat);
    }

    private static LocalDateTime parseReadDateTime(ReadCellData<?> cellData, ExcelContentProperty contentProperty) {
        if (cellData == null) {
            return null;
        }
        if (cellData.getType() == CellDataTypeEnum.NUMBER && cellData.getNumberValue() != null) {
            BigDecimal serial = cellData.getNumberValue();
            long days = serial.longValue();
            double fraction = serial.doubleValue() - days;
            long nanos = Math.round(fraction * 86_400_000_000_000L);
            return LocalDate.of(1899, 12, 30)
                    .atStartOfDay()
                    .plusDays(days)
                    .plusNanos(nanos);
        }
        String text = cellData.getStringValue();
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        String trimmed = text.trim();
        String customFormat = extractDateFormatPattern(contentProperty);
        if (customFormat != null) {
            return LocalDateTime.parse(trimmed, DateTimeFormatter.ofPattern(customFormat));
        }
        try {
            return LocalDateTime.parse(trimmed, DEFAULT_DATE_TIME_FORMATTER);
        } catch (DateTimeParseException ignored) {
            // 继续尝试斜杠与纯日期格式
        }
        try {
            return LocalDateTime.parse(trimmed, SLASH_DATE_TIME_FORMATTER);
        } catch (DateTimeParseException ignored) {
            // 继续尝试纯日期格式
        }
        return LocalDate.parse(trimmed, DEFAULT_DATE_FORMATTER).atStartOfDay();
    }

    /**
     * 写单元格公式注入防护处理器（OWASP CWE-1236）
     */
    private static final class FormulaSanitizingCellWriteHandler implements CellWriteHandler {

        @Override
        public void afterCellDataConverted(CellWriteHandlerContext context) {
            if (Boolean.TRUE.equals(context.getHead())) {
                return;
            }
            WriteCellData<?> cellData = context.getFirstCellData();
            if (cellData != null
                    && cellData.getType() == CellDataTypeEnum.STRING
                    && cellData.getStringValue() != null) {
                cellData.setStringValue(FileUtil.sanitizeCellValue(cellData.getStringValue()));
            }
        }
    }

    /**
     * 自动冻结首行表头，提升长表格浏览体验
     */
    private static final class FreezeHeaderSheetWriteHandler implements SheetWriteHandler {

        @Override
        public void afterSheetCreate(SheetWriteHandlerContext context) {
            context.getWriteSheetHolder().getSheet().createFreezePane(0, 1);
        }
    }

    /**
     * 现代化后台表格样式与中英文精准自适应列宽处理器（每次导出独立实例化，单工作簿仅缓存 3 个样式）
     */
    private static final class ModernTableStyleHandler implements CellWriteHandler {

        private static final int STYLE_HANDLER_ORDER = 60000;
        private static final String FONT_NAME = "Microsoft YaHei";
        private static final float HEAD_ROW_HEIGHT = 28f;
        private static final float CONTENT_ROW_HEIGHT = 22f;
        private static final int MIN_COLUMN_WIDTH = 10;
        private static final int MAX_COLUMN_WIDTH = 48;

        private final IndexedColorMap colorMap = new DefaultIndexedColorMap();
        private CellStyle headStyle;
        private CellStyle contentOddStyle;
        private CellStyle contentEvenStyle;
        private final Map<Integer, Integer> maxColumnWidths = new HashMap<>();

        @Override
        public int order() {
            // 排在框架内置 FillStyleCellWriteHandler（50000）之后执行，避免自定义 CellStyle 被覆写
            return STYLE_HANDLER_ORDER;
        }

        @Override
        public void afterCellDispose(CellWriteHandlerContext context) {
            Cell cell = context.getCell();
            if (cell == null) {
                return;
            }
            if (context.getFirstCellData() != null) {
                context.getFirstCellData().setWriteCellStyle(null);
            }
            boolean isHead = Boolean.TRUE.equals(context.getHead());
            Workbook workbook = context.getWriteWorkbookHolder().getWorkbook();
            ensureStyles(workbook);

            Row row = cell.getRow();
            if (row != null) {
                row.setHeightInPoints(isHead ? HEAD_ROW_HEIGHT : CONTENT_ROW_HEIGHT);
            }
            if (isHead) {
                cell.setCellStyle(headStyle);
            } else {
                cell.setCellStyle((cell.getRowIndex() % 2 == 0) ? contentEvenStyle : contentOddStyle);
            }

            adjustColumnWidth(context.getWriteSheetHolder().getSheet(), cell, context.getFirstCellData(), isHead);
        }

        private void ensureStyles(Workbook workbook) {
            if (headStyle != null) {
                return;
            }
            headStyle = createStyle(workbook, true, rgb(0xEA, 0xEF, 0xF5), rgb(0x1F, 0x29, 0x37),
                    rgb(0xD5, 0xDD, 0xE6), HorizontalAlignment.CENTER, (short) 11);
            contentOddStyle = createStyle(workbook, false, null, rgb(0x30, 0x31, 0x33),
                    rgb(0xE5, 0xEA, 0xF2), HorizontalAlignment.LEFT, (short) 10);
            contentEvenStyle = createStyle(workbook, false, rgb(0xF8, 0xFA, 0xFC), rgb(0x30, 0x31, 0x33),
                    rgb(0xE5, 0xEA, 0xF2), HorizontalAlignment.LEFT, (short) 10);
        }

        private CellStyle createStyle(Workbook workbook, boolean bold, XSSFColor fillColor, XSSFColor fontColor,
                                      XSSFColor borderColor, HorizontalAlignment alignment, short fontSize) {
            CellStyle style = workbook.createCellStyle();
            Font font = workbook.createFont();
            font.setFontName(FONT_NAME);
            font.setFontHeightInPoints(fontSize);
            font.setBold(bold);
            if (font instanceof XSSFFont) {
                ((XSSFFont) font).setColor(fontColor);
            }
            style.setFont(font);
            style.setAlignment(alignment);
            style.setVerticalAlignment(VerticalAlignment.CENTER);
            style.setWrapText(false);
            style.setBorderTop(BorderStyle.THIN);
            style.setBorderBottom(BorderStyle.THIN);
            style.setBorderLeft(BorderStyle.THIN);
            style.setBorderRight(BorderStyle.THIN);
            if (style instanceof XSSFCellStyle) {
                XSSFCellStyle xssfStyle = (XSSFCellStyle) style;
                if (fillColor != null) {
                    xssfStyle.setFillForegroundColor(fillColor);
                    xssfStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                }
                xssfStyle.setTopBorderColor(borderColor);
                xssfStyle.setBottomBorderColor(borderColor);
                xssfStyle.setLeftBorderColor(borderColor);
                xssfStyle.setRightBorderColor(borderColor);
            }
            return style;
        }

        private void adjustColumnWidth(Sheet sheet, Cell cell, WriteCellData<?> cellData, boolean isHead) {
            String displayText = extractDisplayText(cell, cellData, isHead);
            int width = computeVisualWidth(displayText, isHead);
            int columnIndex = cell.getColumnIndex();
            Integer currentMax = maxColumnWidths.get(columnIndex);
            if (currentMax == null || width > currentMax) {
                maxColumnWidths.put(columnIndex, width);
                sheet.setColumnWidth(columnIndex, width * 256);
            }
        }

        private String extractDisplayText(Cell cell, WriteCellData<?> cellData, boolean isHead) {
            if (isHead) {
                return cell.getStringCellValue();
            }
            if (cellData == null || cellData.getType() == null) {
                return "";
            }
            switch (cellData.getType()) {
                case STRING:
                    return cellData.getStringValue();
                case NUMBER:
                    return cellData.getNumberValue() == null ? "" : cellData.getNumberValue().toPlainString();
                case BOOLEAN:
                    return cellData.getBooleanValue() == null ? "" : String.valueOf(cellData.getBooleanValue());
                default:
                    return cellData.getStringValue() == null ? "" : cellData.getStringValue();
            }
        }

        private int computeVisualWidth(String text, boolean isHead) {
            if (text == null || text.isEmpty()) {
                return MIN_COLUMN_WIDTH;
            }
            double maxLineWidth = 0d;
            String[] lines = text.split("\\r?\\n");
            for (String line : lines) {
                double lineWidth = 0d;
                for (int i = 0; i < line.length(); i++) {
                    char ch = line.charAt(i);
                    lineWidth += (ch <= 0x00FF) ? 1.15d : 2.25d;
                }
                if (lineWidth > maxLineWidth) {
                    maxLineWidth = lineWidth;
                }
            }
            int padding = isHead ? 5 : 4;
            int width = (int) Math.ceil(maxLineWidth) + padding;
            if (width < MIN_COLUMN_WIDTH) {
                return MIN_COLUMN_WIDTH;
            }
            return Math.min(width, MAX_COLUMN_WIDTH);
        }

        private XSSFColor rgb(int r, int g, int b) {
            return new XSSFColor(new byte[]{(byte) r, (byte) g, (byte) b}, colorMap);
        }
    }

    /**
     * 全局 {@link Timestamp} 双向转换器（支持字段上的 {@code @DateTimeFormat} 自定义格式）
     */
    private static final class TimestampConverter implements Converter<Timestamp> {

        @Override
        public Class<?> supportJavaTypeKey() {
            return Timestamp.class;
        }

        @Override
        public CellDataTypeEnum supportExcelTypeKey() {
            return CellDataTypeEnum.STRING;
        }

        @Override
        public WriteCellData<?> convertToExcelData(WriteConverterContext<Timestamp> context) {
            Timestamp value = context.getValue();
            if (value == null) {
                return new WriteCellData<>("");
            }
            DateTimeFormatter formatter = resolveDateTimeFormatter(context.getContentProperty());
            return new WriteCellData<>(formatter.format(value.toLocalDateTime()));
        }

        @Override
        public Timestamp convertToJavaData(ReadConverterContext<?> context) {
            LocalDateTime dateTime = parseReadDateTime(context.getReadCellData(), context.getContentProperty());
            return dateTime == null ? null : Timestamp.valueOf(dateTime);
        }
    }

    /**
     * 全局 {@link Date} 文本双向转换器（统一输出可读日期文本，避免 Excel 列宽不足显示 {@code ####}）
     */
    private static final class DateStringConverter implements Converter<Date> {

        @Override
        public Class<?> supportJavaTypeKey() {
            return Date.class;
        }

        @Override
        public CellDataTypeEnum supportExcelTypeKey() {
            return CellDataTypeEnum.STRING;
        }

        @Override
        public WriteCellData<?> convertToExcelData(WriteConverterContext<Date> context) {
            Date value = context.getValue();
            if (value == null) {
                return new WriteCellData<>("");
            }
            LocalDateTime dateTime = value instanceof Timestamp
                    ? ((Timestamp) value).toLocalDateTime()
                    : value.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
            DateTimeFormatter formatter = resolveDateTimeFormatter(context.getContentProperty());
            return new WriteCellData<>(formatter.format(dateTime));
        }

        @Override
        public Date convertToJavaData(ReadConverterContext<?> context) {
            LocalDateTime dateTime = parseReadDateTime(context.getReadCellData(), context.getContentProperty());
            return dateTime == null ? null : Date.from(dateTime.atZone(ZoneId.systemDefault()).toInstant());
        }
    }
}
