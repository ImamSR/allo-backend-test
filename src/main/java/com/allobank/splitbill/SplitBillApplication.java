/** Purpose: Spring Boot entrypoint | Caller: JVM/Dockerfile | Deps: Spring Boot | Public API: main() | Side Effects: Starts server on :4110 and async/schedulers. */
package com.allobank.splitbill;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableAsync
@EnableScheduling
public class SplitBillApplication {

    public static void main(String[] args) {
        SpringApplication.run(SplitBillApplication.class, args);
    }
}
