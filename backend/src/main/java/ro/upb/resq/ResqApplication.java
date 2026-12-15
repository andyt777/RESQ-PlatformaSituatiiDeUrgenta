package ro.upb.resq;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.transaction.annotation.EnableTransactionManagement;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableTransactionManagement(order = 100)
public class ResqApplication {

    public static void main(String[] args) {
        SpringApplication.run(ResqApplication.class, args);
    }
}
