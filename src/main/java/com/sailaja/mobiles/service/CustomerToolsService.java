package com.sailaja.mobiles.service;

import com.sailaja.mobiles.repository.CustomerToolsRepository;
import com.sailaja.mobiles.repository.CustomerToolsRepository.*;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CustomerToolsService {
    private final CustomerToolsRepository repo;
    private static final Set<String> CONDITIONS=Set.of("WORKING","DAMAGED","NOT_WORKING");
    public CustomerToolsService(CustomerToolsRepository repo){this.repo=repo;}
    public record ReferenceRequest(String reference){}
    public record MappingUpdate(Integer phoneId,Integer accessoryId,String note,Boolean enabled){}
    public record ExchangeUpdate(String model,String condition,BigDecimal lowValue,BigDecimal highValue,Boolean enabled){}
    private ResponseStatusException bad(String message){return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}
    private String clean(String value,int limit,boolean required){
        String s=value==null?"":value.strip();
        if(s.length()>limit||(required&&s.isEmpty())||s.codePoints().anyMatch(Character::isISOControl))throw bad("Invalid text or missing required value.");
        return s;
    }
    private void id(Integer id){if(id==null||id<1)throw bad("Choose a valid product.");}
    @Transactional(readOnly=true)
    public List<CatalogueItem> catalogue(String kind,String q){
        if(kind==null||!Set.of("all","phone","accessory").contains(kind))throw bad("Invalid catalogue filter.");
        return repo.catalogue(kind,clean(q,100,false));
    }
    @Transactional(readOnly=true)
    public List<CatalogueItem> wishlist(String raw){
        if(raw==null||raw.isBlank())return List.of();
        if(raw.length()>400)throw bad("Too many saved products.");
        String[] parts=raw.split(",",-1);
        if(parts.length>30)throw bad("At most 30 saved products.");
        Set<Integer> ids=new LinkedHashSet<>();
        for(String part:parts){try{int n=Integer.parseInt(part);id(n);ids.add(n);}catch(NumberFormatException ex){throw bad("Invalid saved product.");}}
        return repo.wishlist(new ArrayList<>(ids));
    }
    @Transactional(readOnly=true)
    public List<Accessory> accessories(int phoneId,boolean admin){id(phoneId);return repo.accessories(phoneId,admin);}
    @Transactional
    public void setMapping(MappingUpdate data){
        if(data==null||data.enabled()==null)throw bad("Select a compatibility state.");
        id(data.phoneId());id(data.accessoryId());
        if(data.phoneId().equals(data.accessoryId()))throw bad("Choose a different accessory.");
        String note=clean(data.note(),200,false);
        boolean exists=repo.mappingExists(data.phoneId(),data.accessoryId());
        // Existing hidden products can still have an old mapping disabled.
        if(data.enabled()&&(!repo.validProduct(data.phoneId(),true)||!repo.validProduct(data.accessoryId(),false)))
            throw bad("Only active non-sample phones and accessories can be linked.");
        if(!data.enabled()&&!exists)throw bad("No compatibility record to disable.");
        if(!exists&&repo.mappingCount(data.phoneId())>=100)throw bad("At most 100 accessory mappings per phone.");
        repo.setMapping(data.phoneId(),data.accessoryId(),note,data.enabled());
    }
    @Transactional(readOnly=true)
    public List<ExchangeValue> exchange(String q,String condition,boolean admin){
        if(condition==null||(!CONDITIONS.contains(condition)&&!(admin&&"all".equals(condition))))throw bad("Choose the device condition.");
        return repo.exchange(clean(q,120,!admin),condition,admin);
    }
    private boolean validMoney(BigDecimal value){return value!=null&&value.signum()>=0&&value.compareTo(new BigDecimal("99999999.99"))<=0&&value.stripTrailingZeros().scale()<=2;}
    @Transactional
    public void setExchange(ExchangeUpdate data){
        if(data==null||data.enabled()==null||data.condition()==null||!CONDITIONS.contains(data.condition())||
            !validMoney(data.lowValue())||!validMoney(data.highValue())||data.lowValue().compareTo(data.highValue())>0)
            throw bad("Choose a condition and valid minimum and maximum (rupees).");
        String model=clean(data.model(),120,true).replaceAll("\\s+"," ");
        repo.setExchange(model.toLowerCase(Locale.ROOT),model,data.condition(),data.lowValue(),data.highValue(),data.enabled());
    }
    // Local abuse guard; on deployment also apply server/proxy rate limits.
    private long windowStart=0; private int attempts=0;
    private synchronized void limitTracking(){
        long now=System.nanoTime();
        if(windowStart==0||now-windowStart>=60_000_000_000L){windowStart=now;attempts=0;}
        if(attempts>=120)throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Please wait a minute before trying again.");
        attempts++;
    }
    @Transactional(readOnly=true)
    public Tracking track(ReferenceRequest data){
        limitTracking();
        String raw=data==null||data.reference()==null?"":data.reference().strip();
        if(raw.length()==36){
            try{
                UUID ref=UUID.fromString(raw);
                if(ref.version()==4&&ref.variant()==2&&ref.toString().equals(raw.toLowerCase(Locale.ROOT))){
                    var result=repo.tracking(ref.toString());if(result.isPresent())return result.get();
                }
            }catch(IllegalArgumentException ignored){}
        }
        throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Request not found. Check your private reference.");
    }
}
