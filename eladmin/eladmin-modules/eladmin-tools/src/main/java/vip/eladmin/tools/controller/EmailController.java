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
package vip.eladmin.tools.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import vip.eladmin.common.annotation.Log;
import vip.eladmin.tools.model.req.EmailVo;
import vip.eladmin.tools.model.entity.EmailConfig;
import vip.eladmin.tools.model.req.EmailConfigForm;
import vip.eladmin.tools.service.EmailService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 发送邮件
 * @author 郑杰
 * @date 2018/09/28 6:55:53
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("api/email")
@Tag(name = "工具：邮件管理")
@PreAuthorize("@el.check('email:manage')")
public class EmailController {

    private final EmailService emailService;

    @GetMapping
    @Operation(summary = "查询邮件配置")
    public ResponseEntity<EmailConfigForm> queryEmailConfig() {
        return ResponseEntity.ok(EmailConfigForm.from(emailService.find()));
    }

    @Log("配置邮件")
    @PutMapping
    @Operation(summary = "配置邮件")
    public ResponseEntity<Object> updateEmailConfig(@Validated @RequestBody EmailConfigForm form) {
        EmailConfig config = new EmailConfig();
        config.setHost(form.getHost());
        config.setPort(form.getPort());
        config.setUser(form.getUser());
        config.setFromUser(form.getFromUser());
        config.setAuthUser(form.getAuthUser());
        config.setSecurityType(form.getSecurityType());
        config.setPass(form.getPass());
        emailService.config(config);
        return new ResponseEntity<>(HttpStatus.OK);
    }

    @Log(value = "发送邮件", excludeParams = {"content"})
    @PostMapping
    @Operation(summary = "发送邮件")
    public ResponseEntity<Object> sendEmail(@Validated @RequestBody EmailVo emailVo){
        emailService.send(emailVo,emailService.find());
        return new ResponseEntity<>(HttpStatus.OK);
    }
}
