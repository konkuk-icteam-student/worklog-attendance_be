package com.better.CommuteMate.member.repository;

import java.time.Instant;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.better.CommuteMate.member.entity.EmailVerificationCode;

public interface EmailVerificationCodeRepository extends JpaRepository<EmailVerificationCode, Long> {

    Optional<EmailVerificationCode> findByEmail(String email);

    /** 동시에 여러 번 틀려도 실패 횟수가 빠짐없이 쌓이도록 행을 잠근다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<EmailVerificationCode> findWithLockByEmail(String email);

    /**
     * 메일마다 한 행만 두고 새 번호로 덮어쓴다. 마지막 발송이 resendableBefore보다 뒤면 바꾸지 않고 0을 반환한다.
     * 발송 간격 검사와 저장을 한 문장으로 해서, 동시에 요청해도 하나만 성공한다.
     */
    @Modifying(clearAutomatically = true)
    @Query(nativeQuery = true, value = """
            INSERT INTO email_verification_code (email, code, attempt_count, is_verified, expires_at, created_at)
            VALUES (:email, :code, 0, false, :expiresAt, :createdAt)
            ON CONFLICT (email) DO UPDATE
            SET code = EXCLUDED.code, attempt_count = 0, is_verified = false,
                expires_at = EXCLUDED.expires_at, created_at = EXCLUDED.created_at
            WHERE email_verification_code.created_at <= :resendableBefore
            """)
    int saveNewCode(
            @Param("email") String email,
            @Param("code") String code,
            @Param("expiresAt") Instant expiresAt,
            @Param("createdAt") Instant createdAt,
            @Param("resendableBefore") Instant resendableBefore
    );

    void deleteByEmailAndCode(String email, String code);
}
