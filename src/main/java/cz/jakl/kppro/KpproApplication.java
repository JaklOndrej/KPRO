package cz.jakl.kppro;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.time.Clock;
import java.util.TimeZone;

@SpringBootApplication
public class KpproApplication {

    /** Aplikace pracuje v českém čase bez ohledu na nastavení serveru / kontejneru. */
    public static final String ZONE = "Europe/Prague";

    static {
        TimeZone.setDefault(TimeZone.getTimeZone(ZONE));
    }

    public static void main(String[] args) {
        SpringApplication.run(KpproApplication.class, args);
    }

    /** Hodiny jako bean — služby je dostávají injekcí, testy si je podvrhnou. */
    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}
