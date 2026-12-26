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
package vip.eladmin.system.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import vip.eladmin.common.annotation.Limit;
import vip.eladmin.common.api.MailApi;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.model.MailMessage;
import vip.eladmin.system.service.VerifyService;
import vip.eladmin.common.utils.ValidationUtil;
import vip.eladmin.system.enums.CodeBiEnum;
import vip.eladmin.system.enums.CodeEnum;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * 邮箱验证码发送与校验接口
 *
 * @author Zheng Jie
 * @date 2018-12-26
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/code")
@Tag(name = "系统：验证码管理")
public class VerifyController {

    private final VerifyService verificationCodeService;
    private final ObjectProvider<MailApi> mailApiProvider;

    @PostMapping(value = "/resetEmail")
    @Operation(summary = "重置邮箱，发送验证码")
    @Limit(key = "email_reset_code", period = 60, count = 3, name = "发送重置邮箱验证码", prefix = "limit")
    public ResponseEntity<Object> resetEmail(@RequestParam String email){
        if (!ValidationUtil.isEmail(email)) {
            throw new BadRequestException("邮箱格式不正确");
        }
        MailMessage message = verificationCodeService.sendEmail(email, CodeEnum.EMAIL_RESET_EMAIL_CODE.getKey());
        sendMail(message);
        return new ResponseEntity<>(HttpStatus.OK);
    }

    @PostMapping(value = "/email/resetPass")
    @Operation(summary = "重置密码，发送验证码")
    @Limit(key = "email_pwd_code", period = 60, count = 3, name = "发送重置密码验证码", prefix = "limit")
    public ResponseEntity<Object> resetPass(@RequestParam String email){
        if (!ValidationUtil.isEmail(email)) {
            throw new BadRequestException("邮箱格式不正确");
        }
        MailMessage message = verificationCodeService.sendEmail(email, CodeEnum.EMAIL_RESET_PWD_CODE.getKey());
        sendMail(message);
        return new ResponseEntity<>(HttpStatus.OK);
    }

    private void sendMail(MailMessage message) {
        MailApi mailApi = mailApiProvider.getIfAvailable();
        if (mailApi == null) {
            throw new BadRequestException("邮件服务未启用");
        }
        mailApi.send(message);
    }

    @GetMapping(value = "/validated")
    @Operation(summary = "验证码验证")
    public ResponseEntity<Object> validated(@RequestParam String email, @RequestParam String code, @RequestParam Integer codeBi){
        CodeBiEnum biEnum = CodeBiEnum.find(codeBi);
        if (biEnum == null) {
            throw new BadRequestException("无效的验证码业务类型");
        }
        switch (biEnum){
            case ONE:
                verificationCodeService.validated(CodeEnum.EMAIL_RESET_EMAIL_CODE.getKey() + email, code);
                break;
            case TWO:
                verificationCodeService.validated(CodeEnum.EMAIL_RESET_PWD_CODE.getKey() + email, code);
                break;
            default:
                throw new BadRequestException("无效的验证码业务类型");
        }
        return new ResponseEntity<>(HttpStatus.OK);
    }
}
