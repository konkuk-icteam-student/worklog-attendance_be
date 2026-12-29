package com.better.CommuteMate.member.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.better.CommuteMate.global.error.DomainException;
import com.better.CommuteMate.member.entity.EmailVerificationCode;
import com.better.CommuteMate.member.exception.MemberErrorCode;

@Component
public class VerificationMailSender {

    private static final Logger log = LoggerFactory.getLogger(VerificationMailSender.class);

    private final JavaMailSender mailSender;
    private final String senderAddress;

    public VerificationMailSender(JavaMailSender mailSender, @Value("${spring.mail.username}") String senderAddress) {
        this.mailSender = mailSender;
        this.senderAddress = senderAddress;
    }

    public void sendCode(String email, String code) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(senderAddress);
        message.setTo(email);
        message.setSubject("[건국대학교 출근부] 회원가입 인증번호");
        message.setText("인증번호는 %s입니다.%n%d분 안에 입력해 주세요."
                .formatted(code, EmailVerificationCode.VALIDITY.toMinutes()));
        try {
            mailSender.send(message);
        } catch (MailException exception) {
            log.error("Failed to send verification mail", exception);
            throw new DomainException(MemberErrorCode.VERIFICATION_EMAIL_NOT_SENT);
        }
    }
}
