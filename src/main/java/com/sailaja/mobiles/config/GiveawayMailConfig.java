package com.sailaja.mobiles.config;

import com.sailaja.mobiles.repository.GiveawayEntryRepository;
import com.sailaja.mobiles.repository.GiveawayVerificationRepository;
import com.sailaja.mobiles.service.GiveawayVerificationTokens;
import com.sailaja.mobiles.service.GiveawayMailWorker;
import com.sailaja.mobiles.service.InstagramGiveawayService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@ConditionalOnProperty(name="app.giveaway.email.enabled",havingValue="true")
public class GiveawayMailConfig {
    @Bean
    GiveawayMailWorker giveawayMailWorker(
          GiveawayVerificationRepository queue, GiveawayEntryRepository entries,
          InstagramGiveawayService instagram, JavaMailSender sender,
          @Value("${GIVEAWAY_TOKEN_SECRET}") String secret,
          @Value("${GIVEAWAY_PUBLIC_ORIGIN:http://localhost:8080}") String origin,
          @Value("${GIVEAWAY_EMAIL_FROM}") String from,
          @Value("${app.giveaway.email.batch-size:10}") int batchSize) {
        return new GiveawayMailWorker(queue,entries,instagram,sender,
                new GiveawayVerificationTokens(secret),origin,from,batchSize);
    }
}
