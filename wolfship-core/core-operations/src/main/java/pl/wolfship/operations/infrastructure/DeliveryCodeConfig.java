package pl.wolfship.operations.infrastructure;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DeliveryCodeConfig {

    @Bean
    PasswordEncoder deliveryCodeEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
