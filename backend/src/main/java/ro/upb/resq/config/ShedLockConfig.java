package ro.upb.resq.config;

import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Configurare ShedLock (blocare distribuită pentru joburile @Scheduled pe mai multe instanțe)
 * și executor pe virtual threads (Java 21) pentru apelurile paralele CompletableFuture și SSE
 * (IMPLEMENTARE.md — Etapa 3).
 */
@Configuration
@EnableSchedulerLock(defaultLockAtMostFor = "10m")
public class ShedLockConfig {

    @Bean
    public LockProvider lockProvider(DataSource dataSource) {
        return new JdbcTemplateLockProvider(
                JdbcTemplateLockProvider.Configuration.builder()
                        .withJdbcTemplate(new JdbcTemplate(dataSource))
                        .usingDbTime()
                        .build()
        );
    }

    /** Executor pe virtual threads Java 21 (fără limită rigidă de fire OS pentru I/O HTTP/SSE). */
    @Bean(destroyMethod = "close")
    public ExecutorService executorVirtual() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}
