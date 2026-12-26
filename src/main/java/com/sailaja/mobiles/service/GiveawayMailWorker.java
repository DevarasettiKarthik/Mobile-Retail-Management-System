package com.sailaja.mobiles.service;

import java.net.URI;
import java.time.LocalDate;
import java.time.ZoneId;
import com.sailaja.mobiles.model.Giveaway;
import com.sailaja.mobiles.repository.GiveawayEntryRepository;
import com.sailaja.mobiles.repository.GiveawayVerificationRepository;
import com.sailaja.mobiles.repository.GiveawayVerificationRepository.MailJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;

public class GiveawayMailWorker {
    private static final Logger LOG=LoggerFactory.getLogger(GiveawayMailWorker.class);
    private final GiveawayVerificationRepository queue;
    private final GiveawayEntryRepository entries;
    private final InstagramGiveawayService instagram;
    private final JavaMailSender sender;
    private final GiveawayVerificationTokens tokens;
    private final String origin, from;
    private final int batchSize;
    public GiveawayMailWorker(GiveawayVerificationRepository queue, GiveawayEntryRepository entries,
            InstagramGiveawayService instagram, JavaMailSender sender, GiveawayVerificationTokens tokens,String origin,String from,int batchSize) {
        this.queue=queue;this.entries=entries;this.instagram=instagram;this.sender=sender;this.tokens=tokens;
        URI uri=URI.create(origin);
        boolean local="http".equals(uri.getScheme()) && "localhost".equals(uri.getHost());
        if(uri.getHost()==null || uri.getUserInfo()!=null || uri.getQuery()!=null ||
            uri.getFragment()!=null || !uri.getPath().isEmpty() ||
            (!"https".equals(uri.getScheme())&&!local)) {
            throw new IllegalArgumentException("Set GIVEAWAY_PUBLIC_ORIGIN to HTTPS origin or local http://localhost:8080, no trailing slash");
        }
        if(from.isBlank() || from.contains("\r") || from.contains("\n")) throw new IllegalArgumentException("Invalid mail sender");
        if(batchSize<1||batchSize>100) throw new IllegalArgumentException("Mail batch-size must be 1 to 100");
        this.origin=origin;this.from=from;this.batchSize=batchSize;
    }

    @Scheduled(fixedDelayString="${app.giveaway.email.delay-ms:5000}")
    public void deliver() {
        for(int i=0;i<batchSize;i++) {
            var selected=queue.claim(job->GiveawayVerificationTokens.hash(tokens.token(job)));
            if(selected.isEmpty()) return;
            MailJob job=selected.get();
            try {
                Giveaway g=entries.campaign(job.giveawayId()).orElse(null);
                LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
                if(g==null || !instagram.campaignAllowed(job.giveawayId()) || !"PUBLISHED".equals(g.status()) || today.isBefore(g.startDate()) || today.isAfter(g.endDate())) {
                    queue.finished(job);
                    continue;
                }
                // Fragment stays out of ordinary HTTP request URLs and referrer headers.
                String link=origin+"/giveaway-verify.html#token="+tokens.token(job);
                SimpleMailMessage email=new SimpleMailMessage();
                email.setFrom(from);
                email.setTo(job.email());
                email.setSubject("Verify your Sailaja Mobiles giveaway entry");
                email.setText("Thank you for entering the Sailaja Mobiles giveaway.\n\n"
                    +"Open this link and click Verify email:\n"+link+"\n\n"
                    +"The link expires after 24 hours or when the giveaway closes (whichever is earlier). "
                    +"If you did not request this entry, ignore this message. No payment is required.");
                sender.send(email);
                queue.finished(job);
            } catch(Exception ex) {
                // No email address, token, message contents or SMTP response in logs.
                LOG.warn("Giveaway email delivery attempt failed for queue entry {}; will retry if eligible.",job.entryId());
                queue.retry(job);
            }
        }
    }
}
