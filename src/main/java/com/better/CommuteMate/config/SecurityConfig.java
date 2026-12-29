package com.better.CommuteMate.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

import com.better.CommuteMate.global.security.LoginMember;
import com.better.CommuteMate.global.security.SecurityErrorResponder;
import com.better.CommuteMate.global.security.TokenProvider;

@Configuration
public class SecurityConfig {

    /** 로그인하지 않아도 쓸 수 있는 회원가입·로그인·비밀번호 재설정 API */
    private static final RequestMatcher PUBLIC_AUTH_API = new OrRequestMatcher(
            PathPatternRequestMatcher.withDefaults().matcher("/api/v1/auth/organizations"),
            PathPatternRequestMatcher.withDefaults().matcher("/api/v1/auth/send-verification-code"),
            PathPatternRequestMatcher.withDefaults().matcher("/api/v1/auth/verify-code"),
            PathPatternRequestMatcher.withDefaults().matcher("/api/v1/auth/register"),
            PathPatternRequestMatcher.withDefaults().matcher("/api/v1/auth/login"),
            PathPatternRequestMatcher.withDefaults().matcher("/api/v1/auth/password-reset"),
            // accessToken이 만료된 뒤에 부르므로 공개한다. refreshToken은 AuthService에서 검증한다.
            PathPatternRequestMatcher.withDefaults().matcher("/api/v1/auth/refresh")
    );

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            SecurityErrorResponder securityErrorResponder) throws Exception {

        http
                // 쿠키·세션 대신 Authorization 헤더의 토큰으로 인증하므로 CSRF 토큰이 필요 없다.
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Swagger 접근 허용
                        .requestMatchers(
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/v3/api-docs",
                                "/v3/api-docs/**",
                                "/v3/api-docs.yaml",
                                "/actuator/health"
                        ).permitAll()
                        .requestMatchers(PUBLIC_AUTH_API).permitAll()

                        // 나머지 API는 인증 필요
                        .anyRequest().authenticated()
                )
                .oauth2ResourceServer(server -> server
                        .bearerTokenResolver(createTokenResolver())
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(createAuthenticationConverter()))
                        .authenticationEntryPoint(securityErrorResponder)
                        .accessDeniedHandler(securityErrorResponder)
                )
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(securityErrorResponder)
                        .accessDeniedHandler(securityErrorResponder)
                );

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** 만료된 토큰이 헤더에 남아 있어도 다시 로그인할 수 있게, 공개 API에서는 토큰을 읽지 않는다. */
    private BearerTokenResolver createTokenResolver() {
        DefaultBearerTokenResolver resolver = new DefaultBearerTokenResolver();
        return request -> PUBLIC_AUTH_API.matches(request) ? null : resolver.resolve(request);
    }

    private Converter<Jwt, AbstractAuthenticationToken> createAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authoritiesConverter = new JwtGrantedAuthoritiesConverter();
        authoritiesConverter.setAuthoritiesClaimName(TokenProvider.ROLE_CLAIM);
        authoritiesConverter.setAuthorityPrefix("ROLE_");
        return jwt -> UsernamePasswordAuthenticationToken.authenticated(
                LoginMember.from(jwt), jwt, authoritiesConverter.convert(jwt));
    }
}
