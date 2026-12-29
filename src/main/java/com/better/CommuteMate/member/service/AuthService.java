package com.better.CommuteMate.member.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import com.better.CommuteMate.global.error.DomainException;
import com.better.CommuteMate.global.security.IssuedToken;
import com.better.CommuteMate.global.security.RefreshTokenReader;
import com.better.CommuteMate.global.security.TokenProvider;
import com.better.CommuteMate.member.controller.dto.request.LoginRequest;
import com.better.CommuteMate.member.controller.dto.request.RegisterRequest;
import com.better.CommuteMate.member.controller.dto.response.LoginResponse;
import com.better.CommuteMate.member.controller.dto.response.RegisterResponse;
import com.better.CommuteMate.member.controller.dto.response.TokenResponse;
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
    private final RefreshTokenReader refreshTokenReader;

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

        return LoginResponse.of(member, createAccessToken(member), renewRefreshToken(member));
    }

    /** refreshToken은 한 번만 쓸 수 있다. 재발급하면 새 토큰으로 바뀌어 이전 토큰은 거절된다. */
    public TokenResponse refresh(String refreshToken) {
        Member member = refreshTokenReader.findMemberId(refreshToken)
                .flatMap(memberRepository::findWithLockByMemberId)
                .filter(found -> found.hasRefreshToken(refreshToken))
                .orElseThrow(() -> new DomainException(MemberErrorCode.REFRESH_TOKEN_INVALID));
        return TokenResponse.of(createAccessToken(member), renewRefreshToken(member));
    }

    /** 이미 로그아웃했거나 지워진 회원이어도 성공으로 본다. */
    public void logout(Long memberId) {
        memberRepository.findWithLockByMemberId(memberId).ifPresent(Member::removeRefreshToken);
    }

    private IssuedToken createAccessToken(Member member) {
        return tokenProvider.createAccessToken(member.getMemberId(), member.getRole().name());
    }

    private IssuedToken renewRefreshToken(Member member) {
        IssuedToken refreshToken = tokenProvider.createRefreshToken(member.getMemberId(), member.getRole().name());
        member.changeRefreshToken(refreshToken.value());
        return refreshToken;
    }
}
