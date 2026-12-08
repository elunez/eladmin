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
package vip.eladmin.quartz.service.impl;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import lombok.RequiredArgsConstructor;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.quartz.model.entity.QuartzJob;
import vip.eladmin.quartz.model.entity.QuartzLog;
import vip.eladmin.quartz.model.resp.QuartzJobExportVo;
import vip.eladmin.quartz.model.resp.QuartzLogExportVo;
import vip.eladmin.quartz.repository.QuartzJobRepository;
import vip.eladmin.quartz.repository.QuartzLogRepository;
import vip.eladmin.quartz.service.QuartzJobService;
import vip.eladmin.quartz.model.query.JobQueryCriteria;
import vip.eladmin.quartz.task.QuartzTaskRegistry;
import vip.eladmin.quartz.utils.QuartzManage;
import vip.eladmin.common.utils.ExcelUtil;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.common.utils.PageUtil;
import vip.eladmin.common.utils.QueryHelp;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.common.utils.StringUtils;
import vip.eladmin.common.utils.ValidationUtil;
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
    public void executionSubJob(String[] tasks) throws InterruptedException {
        // 最多轮询 12 次（约 60 秒），避免子任务异常未回写时无限死等
        final int maxWaitRounds = 12;
        for (String id : tasks) {
            if (StrUtil.isBlank(id)) {
                // 手动清除子任务 id 时可能出现空字符串
                continue;
            }
            QuartzJob quartzJob = findById(Long.parseLong(id.trim()));
            String uuid = IdUtil.simpleUUID();
            quartzJob.setUuid(uuid);
            try {
                execution(quartzJob);
                Boolean result = redisUtils.get(uuid, Boolean.class);
                int rounds = 0;
                while (result == null && rounds < maxWaitRounds) {
                    Thread.sleep(5000);
                    rounds++;
                    result = redisUtils.get(uuid, Boolean.class);
                }
                if (!Boolean.TRUE.equals(result)) {
                    break;
                }
            } finally {
                redisUtils.del(uuid);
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
