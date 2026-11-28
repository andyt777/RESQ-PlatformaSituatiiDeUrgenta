package ro.upb.resq.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;

/**
 * Ceasul aplicației ca bean: în teste se înlocuiește cu un ceas fix, ca expirarea
 * captcha-ului și fereastra limitei de rată să poată fi verificate fără așteptare.
 */
@Configuration
@EnableScheduling
public class TimpConfig {

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
