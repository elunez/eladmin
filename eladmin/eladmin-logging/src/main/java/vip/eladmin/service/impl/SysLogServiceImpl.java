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
package vip.eladmin.service.impl;

import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import lombok.RequiredArgsConstructor;
import vip.eladmin.domain.SysLog;
import vip.eladmin.domain.vo.SysLogExportVo;
import vip.eladmin.repository.LogRepository;
import vip.eladmin.service.SysLogService;
import vip.eladmin.service.dto.SysLogQueryCriteria;
import vip.eladmin.service.dto.SysLogSmallDto;
import vip.eladmin.service.mapstruct.LogErrorMapper;
import vip.eladmin.service.mapstruct.LogSmallMapper;
import vip.eladmin.utils.*;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.multipart.MultipartFile;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.*;

/**
 * @author Zheng Jie
 * @date 2018-11-24
 */
@Service
@RequiredArgsConstructor
public class SysLogServiceImpl implements SysLogService {

    private final LogRepository logRepository;
    private final LogErrorMapper logErrorMapper;
    private final LogSmallMapper logSmallMapper;
    // 定义敏感字段集合（按小写匹配并递归脱敏）
    private static final Set<String> SENSITIVE_KEYS = new HashSet<>(Arrays.asList(
            "password", "pwd", "pass", "oldpass", "newpass",
            "privatekey", "secretkey", "accesskey", "token", "jdbcurl"
    ));

    @Override
    public Object queryAll(SysLogQueryCriteria criteria, Pageable pageable) {
        Page<SysLog> page = logRepository.findAll(((root, criteriaQuery, cb) -> QueryHelp.getPredicate(root, criteria, cb)), pageable);
        String status = "ERROR";
        if (status.equals(criteria.getLogType())) {
            return PageUtil.toPage(page.map(logErrorMapper::toDto));
        }
        return PageUtil.toPage(page);
    }

    @Override
    public List<SysLog> queryAll(SysLogQueryCriteria criteria) {
        return logRepository.findAll(((root, criteriaQuery, cb) -> QueryHelp.getPredicate(root, criteria, cb)));
    }

    @Override
    public PageResult<SysLogSmallDto> queryAllByUser(SysLogQueryCriteria criteria, Pageable pageable) {
        Page<SysLog> page = logRepository.findAll(((root, criteriaQuery, cb) -> QueryHelp.getPredicate(root, criteria, cb)), pageable);
        return PageUtil.toPage(page.map(logSmallMapper::toDto));
    }

    /**
     * 在主线程中提前从 {@link ProceedingJoinPoint} 解析方法名、操作描述、脱敏请求参数及兜底用户名，
     * 避免异步落库线程访问已脱离请求周期的入参或懒加载实体。
     *
     * @param joinPoint 切点连接对象
     * @param sysLog    日志实体
     */
    public static void populateRequestMetadata(ProceedingJoinPoint joinPoint, SysLog sysLog) {
        if (joinPoint == null || sysLog == null) {
            return;
        }
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        vip.eladmin.annotation.Log aopLog = method.getAnnotation(vip.eladmin.annotation.Log.class);

        String methodName = joinPoint.getTarget().getClass().getName() + "." + signature.getName() + "()";
        JSONObject params = getParameter(method, joinPoint.getArgs());

        sysLog.setMethod(methodName);
        sysLog.setParams(JSON.toJSONString(params));
        sysLog.setDescription(aopLog != null ? aopLog.value() : "");

        if (StringUtils.isBlank(sysLog.getUsername())) {
            sysLog.setUsername(params.getString("username"));
        }
    }

    @Async
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void save(String username, String browser, String ip, ProceedingJoinPoint joinPoint, SysLog sysLog) {
        if (sysLog == null) {
            throw new IllegalArgumentException("Log 不能为 null!");
        }
        if (joinPoint != null && StringUtils.isBlank(sysLog.getMethod())) {
            populateRequestMetadata(joinPoint, sysLog);
        }

        // 填充请求与地理信息
        sysLog.setRequestIp(ip);
        sysLog.setAddress(StringUtils.getCityInfo(sysLog.getRequestIp()));
        sysLog.setBrowser(browser);
        if (StringUtils.isNotBlank(username)) {
            sysLog.setUsername(username);
        }

        // 保存
        logRepository.save(sysLog);
    }

    /**
     * 根据方法和传入的参数获取请求参数
     */
    private static JSONObject getParameter(Method method, Object[] args) {
        JSONObject params = new JSONObject();
        Parameter[] parameters = method.getParameters();
        for (int i = 0; i < parameters.length; i++) {
            // 过滤掉 MultiPartFile
            if (args[i] instanceof MultipartFile) {
                continue;
            }
            // 过滤掉 HttpServletResponse
            if (args[i] instanceof HttpServletResponse) {
                continue;
            }
            // 过滤掉 HttpServletRequest
            if (args[i] instanceof HttpServletRequest) {
                continue;
            }
            // 将RequestBody注解修饰的参数作为请求参数
            RequestBody requestBody = parameters[i].getAnnotation(RequestBody.class);
            if (requestBody != null) {
                // [el-async-1] ERROR o.s.a.i.SimpleAsyncUncaughtExceptionHandler - Unexpected exception occurred invoking async method: public void vip.eladmin.service.impl.SysLogServiceImpl.save(java.lang.String,java.lang.String,java.lang.String,org.aspectj.lang.ProceedingJoinPoint,vip.eladmin.domain.SysLog)
                // java.lang.ClassCastException: com.alibaba.fastjson2.JSONArray cannot be cast to com.alibaba.fastjson2.JSONObject
                Object json = JSON.toJSON(args[i]);
                if (json instanceof JSONArray) {
                    params.put("reqBodyList", json);
                } else if (json instanceof JSONObject) {
                    params.putAll((JSONObject) json);
                } else if (json != null) {
                    params.put(parameters[i].getName(), json);
                }
            } else {
                String key = parameters[i].getName();
                params.put(key, JSON.toJSON(args[i]));
            }
        }
        // 递归脱敏所有敏感字段
        maskSensitiveFields(params);
        // 返回参数
        return params;
    }

    /**
     * 递归脱敏 JSON 对象和数组中的敏感凭据字段
     */
    private static void maskSensitiveFields(Object node) {
        if (node instanceof JSONObject) {
            JSONObject obj = (JSONObject) node;
            for (String key : new ArrayList<>(obj.keySet())) {
                if (key != null && SENSITIVE_KEYS.contains(key.toLowerCase(Locale.ROOT))) {
                    obj.put(key, "******");
                } else {
                    maskSensitiveFields(obj.get(key));
                }
            }
        } else if (node instanceof JSONArray) {
            JSONArray array = (JSONArray) node;
            for (Object item : array) {
                maskSensitiveFields(item);
            }
        }
    }

    @Override
    public Object findByErrDetail(Long id) {
        SysLog sysLog = logRepository.findById(id).orElseGet(SysLog::new);
        ValidationUtil.isNull(sysLog.getId(), "Log", "id", id);
        byte[] details = sysLog.getExceptionDetail();
        return Dict.create().set("exception", new String(ObjectUtil.isNotNull(details) ? details : "".getBytes()));
    }

    @Override
    public void download(List<SysLog> sysLogs, HttpServletResponse response) throws IOException {
        List<SysLogExportVo> list = new ArrayList<>();
        for (SysLog sysLog : sysLogs) {
            SysLogExportVo vo = new SysLogExportVo();
            vo.setUsername(sysLog.getUsername());
            vo.setRequestIp(sysLog.getRequestIp());
            vo.setAddress(sysLog.getAddress());
            vo.setDescription(sysLog.getDescription());
            vo.setBrowser(sysLog.getBrowser());
            vo.setTime(sysLog.getTime());
            vo.setExceptionDetail(new String(ObjectUtil.isNotNull(sysLog.getExceptionDetail()) ? sysLog.getExceptionDetail() : "".getBytes()));
            vo.setCreateTime(sysLog.getCreateTime());
            list.add(vo);
        }
        ExcelUtil.exportExcel(list, SysLogExportVo.class, response);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delAllByError() {
        logRepository.deleteByLogType("ERROR");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delAllByInfo() {
        logRepository.deleteByLogType("INFO");
    }
}
