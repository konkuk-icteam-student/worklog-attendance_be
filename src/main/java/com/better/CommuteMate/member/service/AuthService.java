package com.better.CommuteMate.member.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import com.better.CommuteMate.global.error.DomainException;
import com.better.CommuteMate.global.security.IssuedToken;
import com.better.CommuteMate.global.security.TokenProvider;
import com.better.CommuteMate.member.controller.dto.request.LoginRequest;
import com.better.CommuteMate.member.controller.dto.request.RegisterRequest;
import com.better.CommuteMate.member.controller.dto.response.LoginResponse;
import com.better.CommuteMate.member.controller.dto.response.RegisterResponse;
import com.better.CommuteMate.member.entity.Member;
import com.better.CommuteMate.member.entity.MemberProfile;
import com.better.CommuteMate.member.entity.Organization;
import com.better.CommuteMate.member.entity.SchoolEmail;
import com.better.CommuteMate.member.exception.MemberErrorCode;
import com.better.CommuteMate.member.repository.MemberProfileRepository;
import com.better.CommuteMate.member.repository.MemberRepository;

@Service
@RequiredArgsConstructor
@Transactional
public class AuthService {

    private final MemberRepository memberRepository;
    private final MemberProfileRepository memberProfileRepository;
    private final OrganizationService organizationService;
    private final EmailVerificationCodeService emailVerificationCodeService;
    private final PasswordEncoder passwordEncoder;
    private final TokenProvider tokenProvider;

    public RegisterResponse register(RegisterRequest request) {
        String email = SchoolEmail.normalize(request.email());
        if (memberRepository.existsByEmail(email)) {
            throw new DomainException(MemberErrorCode.EMAIL_ALREADY_REGISTERED);
        }
        emailVerificationCodeService.removeVerifiedCode(email);
        Organization organization = organizationService.loadOrganization(request.organizationId());

        Member member = Member.createPendingStudent(
                organization, email, passwordEncoder.encode(request.password()), request.name());
        try {
            memberRepository.saveAndFlush(member);
        } catch (DataIntegrityViolationException exception) {
            // 같은 메일의 가입 요청이 동시에 들어와 UNIQUE 제약에 걸린 경우
            throw new DomainException(MemberErrorCode.EMAIL_ALREADY_REGISTERED);
        }
        memberProfileRepository.save(MemberProfile.createByStudent(
                member, request.studentId(), request.department(), request.grade(), request.phoneNumber()));
        return RegisterResponse.from(member);
    }

    public LoginResponse login(LoginRequest request) {
        Member member = memberRepository.findByEmail(SchoolEmail.normalize(request.email()))
                .filter(found -> passwordEncoder.matches(request.password(), found.getPassword()))
                .orElseThrow(() -> new DomainException(MemberErrorCode.LOGIN_FAILED));
        if (!member.isApproved()) {
            throw new DomainException(MemberErrorCode.APPROVAL_PENDING);
        }

        String role = member.getRole().name();
        IssuedToken accessToken = tokenProvider.createAccessToken(member.getMemberId(), role);
        IssuedToken refreshToken = tokenProvider.createRefreshToken(member.getMemberId(), role);
        member.changeRefreshToken(refreshToken.value());
        return LoginResponse.of(member, accessToken, refreshToken);
    }
}
