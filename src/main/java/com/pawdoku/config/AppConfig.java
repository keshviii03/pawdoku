package com.pawdoku.config;

import com.pawdoku.engine.BoardGenerator;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AppConfig {
    @Bean
    Clock clock() { return Clock.systemUTC(); }

    @Bean
    BoardGenerator boardGenerator() { return new BoardGenerator(); }
}
