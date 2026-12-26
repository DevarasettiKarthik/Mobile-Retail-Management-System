package com.sailaja.mobiles.service;

import tools.jackson.databind.ObjectMapper;
import com.sailaja.mobiles.repository.InstagramGiveawayRepository;
import com.sailaja.mobiles.repository.GiveawayEntryRepository;
import com.sailaja.mobiles.model.Giveaway;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

public class InstagramPrivateReplyWorker {
    private static final Logger LOG=LoggerFactory.getLogger(InstagramPrivateReplyWorker.class);
    private final InstagramGiveawayRepository queue;
    private final GiveawayEntryRepository entries;
    private final InstagramGiveawayService invitations;
    private final ObjectMapper json;
    private final String owner,accessToken;
    private final URI endpoint;
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build();
    public InstagramPrivateReplyWorker(InstagramGiveawayRepository queue,GiveawayEntryRepository entries,
        InstagramGiveawayService invitations,ObjectMapper json,String owner,String version,String accessToken){
        if(!InstagramGiveawayService.validId(owner)||!version.matches("v[0-9]{1,3}\\.[0-9]{1,2}")||accessToken.isBlank()||
          accessToken.contains("\r")||accessToken.contains("\n"))throw new IllegalArgumentException("Configure Meta credentials and supported Graph API version");
        this.queue=queue;this.entries=entries;this.invitations=invitations;this.json=json;
        this.owner=owner;this.accessToken=accessToken;
        this.endpoint=URI.create("https://graph.instagram.com/"+version+"/"+owner+"/messages");
    }
    @Scheduled(fixedDelay=1000)
    public void deliver(){
        var job=queue.claim(owner).orElse(null);
        if(job==null)return;
        try{
            Giveaway g=entries.campaign(job.giveawayId()).orElse(null);
            LocalDate now=LocalDate.now(ZoneId.of("Asia/Kolkata"));
            if(g==null||!"PUBLISHED".equals(g.status())||now.isBefore(g.startDate())||now.isAfter(g.endDate())||
               job.createdAt().isBefore(Instant.now().minus(Duration.ofDays(6)))){
                queue.finish(job,"EXPIRED");return;
            }
            String text="Thank you for commenting! Use your personal Sailaja Mobiles giveaway link: "+invitations.link(job)+
                "\nEnter your name and email, then verify your email before the giveaway closes. Do not share this link.";
            String body=json.writeValueAsString(Map.of("recipient",Map.of("comment_id",job.commentId()),"message",Map.of("text",text)));
            HttpRequest request=HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(12))
                .header("Authorization","Bearer "+accessToken).header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> response=http.send(request,HttpResponse.BodyHandlers.ofString());
            if(response.statusCode()>=200&&response.statusCode()<300){
                var result=json.readTree(response.body());
                queue.finish(job,job.instagramUserId().equals(result.path("recipient_id").asText())&&
                    !result.path("message_id").asText().isBlank()?"SENT":"UNKNOWN");
            }else{
                // No automated retry: Meta allows one private reply per comment. Reconcile manually.
                queue.finish(job,response.statusCode()==429?"RATE_LIMITED":response.statusCode()>=500?"UNKNOWN":"FAILED");
                LOG.warn("Instagram private reply not confirmed: HTTP {}",response.statusCode());
            }
        }catch(InterruptedException e){
            Thread.currentThread().interrupt();queue.finish(job,"UNKNOWN");
        }catch(Exception e){
            queue.finish(job,"UNKNOWN");LOG.warn("Instagram delivery outcome uncertain; reconcile in the admin view.");
        }
    }
}
