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

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.ZipUtil;
import cn.hutool.core.exceptions.UtilException;
import cn.hutool.extra.template.TemplateException;
import lombok.RequiredArgsConstructor;
import vip.eladmin.gen.model.entity.GenConfig;
import vip.eladmin.gen.model.entity.ColumnInfo;
import vip.eladmin.gen.model.dto.TableInfo;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.gen.repository.ColumnInfoRepository;
import vip.eladmin.gen.service.GeneratorService;
import vip.eladmin.common.utils.FileUtil;
import vip.eladmin.gen.utils.GenUtil;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.common.utils.PageUtil;
import vip.eladmin.common.utils.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.persistence.Query;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @author Zheng Jie
 * @date 2019-01-02
 */
@Service
@RequiredArgsConstructor
@SuppressWarnings({"unchecked","all"})
public class GeneratorServiceImpl implements GeneratorService {
    private static final Logger log = LoggerFactory.getLogger(GeneratorServiceImpl.class);
    @PersistenceContext
    private EntityManager em;

    private final ColumnInfoRepository columnInfoRepository;

    @Value("${generator.backend-root:}")
    private String backendRoot;

    @Value("${generator.frontend-root:}")
    private String frontendRoot;

    @Override
    public Object getTables() {
        // 使用预编译防止sql注入
        String sql = "select table_name ,create_time , engine, table_collation, table_comment from information_schema.tables " +
                "where table_schema = (select database()) " +
                "order by create_time desc";
        Query query = em.createNativeQuery(sql);
        return query.getResultList();
    }

    @Override
    public PageResult<TableInfo> getTables(String name, int[] startEnd) {
        // 使用预编译防止sql注入
        String sql = "select table_name ,create_time , engine, table_collation, table_comment from information_schema.tables " +
                "where table_schema = (select database()) " +
                "and table_name like :table order by create_time desc";
        Query query = em.createNativeQuery(sql);
        query.setFirstResult(startEnd[0]);
        query.setMaxResults(startEnd[1] - startEnd[0]);
        query.setParameter("table", StringUtils.isNotBlank(name) ? ("%" + name + "%") : "%%");
        List result = query.getResultList();
        List<TableInfo> tableInfos = new ArrayList<>();
        for (Object obj : result) {
            Object[] arr = (Object[]) obj;
            tableInfos.add(new TableInfo(arr[0], arr[1], arr[2], arr[3], ObjectUtil.isNotEmpty(arr[4]) ? arr[4] : "-"));
        }
        String countSql = "select count(1) from information_schema.tables " +
                "where table_schema = (select database()) and table_name like :table";
        Query queryCount = em.createNativeQuery(countSql);
        queryCount.setParameter("table", StringUtils.isNotBlank(name) ? ("%" + name + "%") : "%%");
        BigInteger totalElements = (BigInteger) queryCount.getSingleResult();
        return PageUtil.toPage(tableInfos, totalElements.longValue());
    }

    @Override
    public List<ColumnInfo> getColumns(String tableName) {
        List<ColumnInfo> columnInfos = columnInfoRepository.findByTableNameOrderByIdAsc(tableName);
        return CollectionUtil.isNotEmpty(columnInfos) ? columnInfos : columnInfoRepository.saveAll(query(tableName));
    }

    private List<ColumnInfo> getColumnsForRender(String tableName) {
        List<ColumnInfo> columnInfos = columnInfoRepository.findByTableNameOrderByIdAsc(tableName);
        return CollectionUtil.isNotEmpty(columnInfos) ? columnInfos : query(tableName);
    }

    @Override
    public List<ColumnInfo> query(String tableName) {
        // 使用预编译防止sql注入
        String sql = "select column_name, is_nullable, data_type, column_comment, column_key, extra from information_schema.columns " +
                "where table_name = ? and table_schema = (select database()) order by ordinal_position";
        Query query = em.createNativeQuery(sql);
        query.setParameter(1, tableName);
        List result = query.getResultList();
        List<ColumnInfo> columnInfos = new ArrayList<>();
        for (Object obj : result) {
            Object[] arr = (Object[]) obj;
            columnInfos.add(
                    new ColumnInfo(
                            tableName,
                            arr[0].toString(),
                            "NO".equals(arr[1]),
                            arr[2].toString(),
                            ObjectUtil.isNotNull(arr[3]) ? arr[3].toString() : null,
                            ObjectUtil.isNotNull(arr[4]) ? arr[4].toString() : null,
                            ObjectUtil.isNotNull(arr[5]) ? arr[5].toString() : null)
            );
        }
        return columnInfos;
    }

    @Override
    public void sync(List<ColumnInfo> columnInfos, List<ColumnInfo> columnInfoList) {
        // 第一种情况，数据库类字段改变或者新增字段
        for (ColumnInfo columnInfo : columnInfoList) {
            // 根据字段名称查找
            List<ColumnInfo> columns = columnInfos.stream().filter(c -> c.getColumnName().equals(columnInfo.getColumnName())).collect(Collectors.toList());
            // 如果能找到，就修改部分可能被字段
            if (CollectionUtil.isNotEmpty(columns)) {
                ColumnInfo column = columns.get(0);
                column.setColumnType(columnInfo.getColumnType());
                column.setExtra(columnInfo.getExtra());
                column.setKeyType(columnInfo.getKeyType());
                if (StringUtils.isBlank(column.getRemark())) {
                    column.setRemark(columnInfo.getRemark());
                }
                columnInfoRepository.save(column);
            } else {
                // 如果找不到，则保存新字段信息
                columnInfoRepository.save(columnInfo);
            }
        }
        // 第二种情况，数据库字段删除了
        for (ColumnInfo columnInfo : columnInfos) {
            // 根据字段名称查找
            List<ColumnInfo> columns = columnInfoList.stream().filter(c -> c.getColumnName().equals(columnInfo.getColumnName())).collect(Collectors.toList());
            // 如果找不到，就代表字段被删除了，则需要删除该字段
            if (CollectionUtil.isEmpty(columns)) {
                columnInfoRepository.delete(columnInfo);
            }
        }
    }

    @Override
    public void save(List<ColumnInfo> columnInfos) {
        columnInfoRepository.saveAll(columnInfos);
    }

    @Override
    public void generator(GenConfig genConfig) {
        if (genConfig.getId() == null) {
            throw new BadRequestException("请先保存生成配置");
        }
        try {
            GenUtil.generatorCode(getColumnsForRender(genConfig.getTableName()), genConfig, backendRoot, frontendRoot);
        } catch (IOException | TemplateException e) {
            log.error(e.getMessage(), e);
            throw new BadRequestException("生成失败，请手动处理已生成的文件");
        }
    }

    @Override
    public ResponseEntity<Object> preview(GenConfig genConfig) {
        List<Map<String, Object>> genList = GenUtil.preview(getColumnsForRender(genConfig.getTableName()), genConfig);
        return new ResponseEntity<>(genList, HttpStatus.OK);
    }

    @Override
    public void download(GenConfig genConfig, HttpServletRequest request, HttpServletResponse response) {
        downloadArchive(Collections.singletonList(genConfig), false, request, response);
    }

    @Override
    public void downloadBatch(List<GenConfig> configs, HttpServletRequest request, HttpServletResponse response) {
        downloadArchive(configs, true, request, response);
    }

    private void downloadArchive(List<GenConfig> configs, boolean batch, HttpServletRequest request, HttpServletResponse response) {
        Path workspace = null;
        try {
            workspace = Files.createTempDirectory("eladmin-gen-");
            Path sources = Files.createDirectory(workspace.resolve("sources"));
            Map<String, Boolean> archivePaths = batch ? new HashMap<>() : null;
            for (GenConfig config : configs) {
                try {
                    GenUtil.download(getColumnsForRender(config.getTableName()), config, sources, archivePaths);
                } catch (BadRequestException e) {
                    if (!batch) {
                        throw e;
                    }
                    throw new BadRequestException("表 " + config.getTableName() + " 导出失败：" + e.getMessage());
                }
            }
            Path archive = workspace.resolve(batch ? "eladmin-batch.zip" : "eladmin.zip");
            ZipUtil.zip(sources.toString(), archive.toString(), false);
            FileUtil.downloadFile(request, response, archive.toFile(), false);
        } catch (IOException | TemplateException | UtilException e) {
            log.error("打包生成代码失败", e);
            throw new BadRequestException("打包失败");
        } finally {
            if (workspace != null) {
                try {
                    FileUtil.del(workspace.toFile());
                } catch (RuntimeException e) {
                    log.warn("清理代码生成临时目录失败", e);
                }
            }
        }
    }
}
