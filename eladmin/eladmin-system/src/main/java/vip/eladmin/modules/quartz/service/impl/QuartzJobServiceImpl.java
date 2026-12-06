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
package vip.eladmin.modules.quartz.service.impl;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import lombok.RequiredArgsConstructor;
import vip.eladmin.exception.BadRequestException;
import vip.eladmin.modules.quartz.domain.QuartzJob;
import vip.eladmin.modules.quartz.domain.QuartzLog;
import vip.eladmin.modules.quartz.domain.vo.QuartzJobExportVo;
import vip.eladmin.modules.quartz.domain.vo.QuartzLogExportVo;
import vip.eladmin.modules.quartz.repository.QuartzJobRepository;
import vip.eladmin.modules.quartz.repository.QuartzLogRepository;
import vip.eladmin.modules.quartz.service.QuartzJobService;
import vip.eladmin.modules.quartz.service.dto.JobQueryCriteria;
import vip.eladmin.modules.quartz.task.QuartzTaskRegistry;
import vip.eladmin.modules.quartz.utils.QuartzManage;
import vip.eladmin.utils.*;
import org.quartz.CronExpression;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.*;

/**
 * @author Zheng Jie
 * @date 2019-01-07
 */
@RequiredArgsConstructor
@Service(value = "quartzJobService")
public class QuartzJobServiceImpl implements QuartzJobService {

    private final QuartzJobRepository quartzJobRepository;
    private final QuartzLogRepository quartzLogRepository;
    private final QuartzManage quartzManage;
    private final QuartzTaskRegistry taskRegistry;
    private final RedisUtils redisUtils;

    @Override
    public PageResult<QuartzJob> queryAll(JobQueryCriteria criteria, Pageable pageable){
        return PageUtil.toPage(quartzJobRepository.findAll((root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root,criteria,criteriaBuilder),pageable));
    }

    @Override
    public PageResult<QuartzLog> queryAllLog(JobQueryCriteria criteria, Pageable pageable){
        return PageUtil.toPage(quartzLogRepository.findAll((root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root,criteria,criteriaBuilder),pageable));
    }

    @Override
    public List<QuartzJob> queryAll(JobQueryCriteria criteria) {
        return quartzJobRepository.findAll((root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root,criteria,criteriaBuilder));
    }

    @Override
    public List<QuartzLog> queryAllLog(JobQueryCriteria criteria) {
        return quartzLogRepository.findAll((root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root,criteria,criteriaBuilder));
    }

    @Override
    public QuartzJob findById(Long id) {
        QuartzJob quartzJob = quartzJobRepository.findById(id).orElseGet(QuartzJob::new);
        ValidationUtil.isNull(quartzJob.getId(),"QuartzJob","id",id);
        return quartzJob;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(QuartzJob resources) {
        taskRegistry.validate(resources);
        if (!CronExpression.isValidExpression(resources.getCronExpression())){
            throw new BadRequestException("cron表达式格式错误");
        }
        resources = quartzJobRepository.save(resources);
        quartzManage.addJob(resources);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(QuartzJob resources) {
        taskRegistry.validate(resources);
        if (!CronExpression.isValidExpression(resources.getCronExpression())){
            throw new BadRequestException("cron表达式格式错误");
        }
        if(StringUtils.isNotBlank(resources.getSubTask())){
            List<String> tasks = Arrays.asList(resources.getSubTask().split("[,，]"));
            if (tasks.contains(resources.getId().toString())) {
                throw new BadRequestException("子任务中不能添加当前任务ID");
            }
        }
        resources = quartzJobRepository.save(resources);
        quartzManage.updateJobCron(resources);
    }

    @Override
    public void updateIsPause(QuartzJob quartzJob) {
        // 置换暂停状态
        if (quartzJob.getIsPause()) {
            quartzManage.resumeJob(quartzJob);
            quartzJob.setIsPause(false);
        } else {
            quartzManage.pauseJob(quartzJob);
            quartzJob.setIsPause(true);
        }
        quartzJobRepository.save(quartzJob);
    }

    @Override
    public void execution(QuartzJob quartzJob) {
        quartzManage.runJobNow(quartzJob);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Set<Long> ids) {
        for (Long id : ids) {
            QuartzJob quartzJob = findById(id);
            quartzManage.deleteJob(quartzJob);
            quartzJobRepository.delete(quartzJob);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void executionSubJob(String[] tasks) throws InterruptedException {
        for (String id : tasks) {
            if (StrUtil.isBlank(id)) {
                // 如果是手动清除子任务id，会出现id为空字符串的问题
                continue;
            }
            QuartzJob quartzJob = findById(Long.parseLong(id));
            // 执行任务
            String uuid = IdUtil.simpleUUID();
            quartzJob.setUuid(uuid);
            // 执行任务
            execution(quartzJob);
            // 获取执行状态，如果执行失败则停止后面的子任务执行
            Boolean result = redisUtils.get(uuid, Boolean.class);
            while (result == null) {
                // 休眠5秒，再次获取子任务执行情况
                Thread.sleep(5000);
                result = redisUtils.get(uuid, Boolean.class);
            }
            if(!result){
                redisUtils.del(uuid);
                break;
            }
        }
    }

    @Override
    public void download(List<QuartzJob> quartzJobs, HttpServletResponse response) throws IOException {
        List<QuartzJobExportVo> list = new ArrayList<>();
        for (QuartzJob quartzJob : quartzJobs) {
            QuartzJobExportVo vo = new QuartzJobExportVo();
            vo.setJobName(quartzJob.getJobName());
            vo.setBeanName(quartzJob.getBeanName());
            vo.setMethodName(quartzJob.getMethodName());
            vo.setParams(quartzJob.getParams());
            vo.setCronExpression(quartzJob.getCronExpression());
            vo.setStatus(Boolean.TRUE.equals(quartzJob.getIsPause()) ? "暂停中" : "运行中");
            vo.setDescription(quartzJob.getDescription());
            vo.setCreateTime(quartzJob.getCreateTime());
            list.add(vo);
        }
        ExcelUtil.exportExcel(list, QuartzJobExportVo.class, response);
    }

    @Override
    public void downloadLog(List<QuartzLog> queryAllLog, HttpServletResponse response) throws IOException {
        List<QuartzLogExportVo> list = new ArrayList<>();
        for (QuartzLog quartzLog : queryAllLog) {
            QuartzLogExportVo vo = new QuartzLogExportVo();
            vo.setJobName(quartzLog.getJobName());
            vo.setBeanName(quartzLog.getBeanName());
            vo.setMethodName(quartzLog.getMethodName());
            vo.setParams(quartzLog.getParams());
            vo.setCronExpression(quartzLog.getCronExpression());
            vo.setExceptionDetail(quartzLog.getExceptionDetail());
            vo.setTime(quartzLog.getTime());
            vo.setStatus(Boolean.TRUE.equals(quartzLog.getIsSuccess()) ? "成功" : "失败");
            vo.setCreateTime(quartzLog.getCreateTime());
            list.add(vo);
        }
        ExcelUtil.exportExcel(list, QuartzLogExportVo.class, response);
    }
}
