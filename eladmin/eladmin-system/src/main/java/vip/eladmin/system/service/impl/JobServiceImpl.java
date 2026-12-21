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
package vip.eladmin.system.service.impl;

import lombok.RequiredArgsConstructor;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.exception.EntityExistException;
import vip.eladmin.system.model.entity.Job;
import vip.eladmin.system.model.resp.JobExportVo;
import vip.eladmin.system.repository.UserRepository;
import vip.eladmin.system.model.query.JobQueryCriteria;
import vip.eladmin.common.constant.CacheKey;
import vip.eladmin.common.utils.ExcelUtil;
import vip.eladmin.common.utils.PageUtil;
import vip.eladmin.common.utils.QueryHelp;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.common.utils.ValidationUtil;
import vip.eladmin.system.repository.JobRepository;
import vip.eladmin.system.service.JobService;
import vip.eladmin.system.model.resp.JobDto;
import vip.eladmin.system.convert.JobMapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
* @author Zheng Jie
* @date 2019-03-29
*/
@Service
@RequiredArgsConstructor
public class JobServiceImpl implements JobService {

    private final JobRepository jobRepository;
    private final JobMapper jobMapper;
    private final RedisUtils redisUtils;
    private final UserRepository userRepository;

    @Override
    public PageResult<JobDto> queryAll(JobQueryCriteria criteria, Pageable pageable) {
        Page<Job> page = jobRepository.findAll((root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root,criteria,criteriaBuilder),pageable);
        return PageUtil.toPage(page.map(jobMapper::toDto).getContent(),page.getTotalElements());
    }

    @Override
    public List<JobDto> queryAll(JobQueryCriteria criteria) {
        List<Job> list = jobRepository.findAll((root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root,criteria,criteriaBuilder));
        return jobMapper.toDto(list);
    }

    @Override
    public JobDto findById(Long id) {
        String key = CacheKey.JOB_ID + id;
        Job job = redisUtils.get(key, Job.class);
        if(job == null){
            job = jobRepository.findById(id).orElseGet(Job::new);
            ValidationUtil.isNull(job.getId(),"岗位","id",id);
            redisUtils.set(key, job, 1, TimeUnit.DAYS);
        }
        return jobMapper.toDto(job);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(Job resources) {
        Job job = jobRepository.findByName(resources.getName());
        if(job != null){
            throw new EntityExistException("岗位名称 [" + resources.getName() + "] 已存在");
        }
        if ("".equals(resources.getJobCode())) {
            resources.setJobCode(null);
        }
        checkJobCode(resources);
        saveJob(resources);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Job resources) {
        Job job = jobRepository.findById(resources.getId()).orElseGet(Job::new);
        Job old = jobRepository.findByName(resources.getName());
        if(old != null && !old.getId().equals(resources.getId())){
            throw new EntityExistException("岗位名称 [" + resources.getName() + "] 已存在");
        }
        ValidationUtil.isNull( job.getId(),"岗位","id",resources.getId());
        resources.setId(job.getId());
        if (resources.getJobCode() == null) {
            // 兼容省略岗位编码的旧客户端。
            resources.setJobCode(job.getJobCode());
        } else if (resources.getJobCode().isEmpty()) {
            resources.setJobCode(null);
        }
        checkJobCode(resources);
        saveJob(resources);
        // 删除缓存
        delCaches(resources.getId());
    }

    private void checkJobCode(Job resources) {
        if (resources.getJobCode() == null) {
            return;
        }
        Job existing = jobRepository.findByJobCode(resources.getJobCode());
        if (existing != null && !existing.getId().equals(resources.getId())) {
            throw new BadRequestException("岗位编码已存在");
        }
    }

    private void saveJob(Job resources) {
        try {
            jobRepository.saveAndFlush(resources);
        } catch (DataIntegrityViolationException e) {
            Throwable cause = e.getMostSpecificCause();
            // MySQL 重复键错误，覆盖并发提交导致的索引冲突。
            if (cause instanceof SQLException && ((SQLException) cause).getErrorCode() == 1062) {
                throw new BadRequestException("岗位名称或编码已存在");
            }
            throw e;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Set<Long> ids) {
        jobRepository.deleteAllByIdIn(ids);
        // 删除缓存
        redisUtils.delByKeys(CacheKey.JOB_ID, ids);
    }

    @Override
    public void download(List<JobDto> jobDtos, HttpServletResponse response) throws IOException {
        List<JobExportVo> list = new ArrayList<>();
        for (JobDto jobDTO : jobDtos) {
            JobExportVo vo = new JobExportVo();
            vo.setName(jobDTO.getName());
            vo.setJobCode(jobDTO.getJobCode());
            vo.setEnabled(Boolean.TRUE.equals(jobDTO.getEnabled()) ? "启用" : "停用");
            vo.setCreateTime(jobDTO.getCreateTime());
            list.add(vo);
        }
        ExcelUtil.exportExcel(list, JobExportVo.class, response);
    }

    @Override
    public void verification(Set<Long> ids) {
        if(userRepository.countByJobs(ids) > 0){
            throw new BadRequestException("所选的岗位中存在用户关联，请解除关联再试！");
        }
    }

    /**
     * 删除缓存
     * @param id /
     */
    public void delCaches(Long id){
        redisUtils.del(CacheKey.JOB_ID + id);
    }
}
