package com.sailaja.mobiles.config;
import tools.jackson.databind.ObjectMapper;
import com.sailaja.mobiles.repository.*;
import com.sailaja.mobiles.service.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@ConditionalOnProperty(name="app.giveaway.instagram.live-enabled",havingValue="true")
public class InstagramPrivateReplyConfig {
    @Bean InstagramPrivateReplyWorker instagramPrivateReplyWorker(InstagramGiveawayRepository queue,
        GiveawayEntryRepository entries, InstagramGiveawayService invites,ObjectMapper json,
        @Value("${META_IG_ACCOUNT_ID}") String owner,@Value("${META_GRAPH_VERSION}") String graphVersion,
        @Value("${META_ACCESS_TOKEN}") String accessToken){
        return new InstagramPrivateReplyWorker(queue,entries,invites,json,owner,graphVersion,accessToken);
    }
}
