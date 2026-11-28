package ro.upb.resq;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ResqApplication {

    public static void main(String[] args) {
        SpringApplication.run(ResqApplication.class, args);
    }
}
