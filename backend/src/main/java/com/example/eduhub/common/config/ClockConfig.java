package com.example.eduhub.common.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 시간 기준 빈.
 *
 * <p>D-13: 날짜 판단은 서울 시간대 기준이며, 테스트에서 고정 Clock으로 바꿀 수 있도록 Clock을 주입해 쓴다.
 */
@Configuration
public class ClockConfig {

  @Bean
  public Clock clock() {
    return Clock.system(ZoneId.of("Asia/Seoul"));
  }
}
