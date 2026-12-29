package com.better.CommuteMate.global.security;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** 만료 시간은 단위 없이 적으면 밀리초로 읽는다. */
@ConfigurationProperties("jwt")
public record JwtProperties(String secret, Duration accessExpiration, Duration refreshExpiration) {
}
