package com.sailaja.mobiles.service;

import com.sailaja.mobiles.repository.StoreOperationsRepository;
import com.sailaja.mobiles.repository.StoreOperationsRepository.*;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class StoreOperationsService {
    private static final ZoneId ZONE=ZoneId.of("Asia/Kolkata");
    private static final Set<String> TYPES=Set.of("PICKUP","EXCHANGE","REPAIR");
    private static final Set<String> STATUSES=Set.of("NEW","CONTACTED","CONFIRMED","COMPLETED","CANCELLED");
    private static final Set<String> CONDITIONS=Set.of("WORKING","DAMAGED","NOT_WORKING");
    private final StoreOperationsRepository repo;
    public StoreOperationsService(StoreOperationsRepository repo){this.repo=repo;}

    public record FinderResult(String priority,List<PhoneMatch> items) {}
    public record Submission(String reference,String requestType,String customerName,String phone,
        Integer productId,String deviceModel,String deviceCondition,String details,
        LocalDate visitDate,boolean acceptedRules) {}
    public record Receipt(String reference) {}
    public record StatusUpdate(String expectedStatus,String status,String adminNote) {}

    private ResponseStatusException bad(String text){return new ResponseStatusException(HttpStatus.BAD_REQUEST,text);}
    private ResponseStatusException conflict(String text){return new ResponseStatusException(HttpStatus.CONFLICT,text);}
    private LocalDate today(){return LocalDate.now(ZONE);}

    @Transactional(readOnly=true)
    public FinderResult finder(BigDecimal maxPrice,String brand,String priority,String q) {
        if(maxPrice==null||maxPrice.signum()<=0||maxPrice.compareTo(new BigDecimal("99999999.99"))>0
                ||maxPrice.stripTrailingZeros().scale()>2||brand==null||brand.length()>50||q==null||q.length()>100)
            throw bad("Choose a valid budget and brand.");
        String keyword=switch(priority){
            case "daily" -> "";
            case "gaming" -> "gaming";
            case "camera" -> "camera";
            case "battery" -> "battery";
            default -> throw bad("Choose a valid priority.");
        };
        return new FinderResult(priority,repo.findPhones(maxPrice,brand.strip(),keyword,q.strip()));
    }

    @Transactional(readOnly=true)
    public List<String> brands(){return repo.brands();}

    private String text(String input,int max,boolean required,String field){
        String value=input==null?null:input.strip();
        if(value==null||value.isEmpty()){
            if(required)throw bad(field+" is required.");
            return null;
        }
        if(value.length()>max||value.codePoints().anyMatch(c->Character.isISOControl(c)&&c!='\n'&&c!='\t'))
            throw bad(field+" is too long or invalid.");
        return value;
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Receipt submit(Submission r){
        if(r==null||!r.acceptedRules()||r.requestType()==null||!TYPES.contains(r.requestType()))
            throw bad("Select a service and accept the consent.");
        String reference;
        try{
            reference=UUID.fromString(r.reference()).toString();
            if(!reference.equals(r.reference()))throw new IllegalArgumentException();
        }catch(Exception ex){throw bad("Invalid request reference. Reload the form.");}
        String name=text(r.customerName(),100,true,"Name");
        String phone=r.phone()==null?"":r.phone().strip().replace(" ","").replace("-","");
        if(phone.startsWith("+91"))phone=phone.substring(3);
        if(!phone.matches("[6-9][0-9]{9}"))throw bad("Enter a valid 10-digit Indian mobile number.");
        String type=r.requestType();
        String model=text(r.deviceModel(),120,!"PICKUP".equals(type),"Device model");
        String condition=r.deviceCondition();
        String details=text(r.details(),500,"REPAIR".equals(type),"Details");
        Integer productId=r.productId();
        LocalDate visit=r.visitDate();
        if("PICKUP".equals(type)){
            if(productId==null||productId<=0)throw bad("Select an available mobile.");
            model=null;condition=null;
        }else{
            if(productId!=null)throw bad("Unexpected catalogue product.");
            if("EXCHANGE".equals(type)){
                if(condition==null||!CONDITIONS.contains(condition))throw bad("Select the device condition.");
            }else condition=null;
        }
        if(!"EXCHANGE".equals(type)&&visit==null)throw bad("Choose a visiting date.");
        var existing=repo.byReference(reference);
        if(existing.isPresent()){
            if(same(existing.get(),type,name,phone,productId,model,condition,details,visit))return new Receipt(reference);
            throw conflict("Request reference already used. Reload to submit a new request.");
        }
        if(visit!=null&&(visit.isBefore(today())||visit.isAfter(today().plusDays(30))))
            throw bad("Choose a visiting date within the next 30 days (India time).");
        String productName=null;
        if("PICKUP".equals(type))productName=repo.availablePhone(productId)
                .orElseThrow(()->conflict("This mobile is not currently available for pickup.")).productName();
        // A small local anti-repeat check; proxy rate limits/bot protection still
        // required before exposing public forms to real traffic.
        if(repo.recentCount(phone,Instant.now().minus(Duration.ofHours(1)))>=5)
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Too many recent requests. Please contact the store.");
        try{repo.insert(reference,type,name,phone,productId,productName,model,condition,details,visit);}
        catch(DuplicateKeyException ex){
            var sameRequest=repo.byReference(reference).orElseThrow(()->conflict("Request already used."));
            if(!same(sameRequest,type,name,phone,productId,model,condition,details,visit))
                throw conflict("Request reference already used. Reload to submit a new request.");
        }
        return new Receipt(reference);
    }

    private boolean same(RequestRow r,String type,String name,String phone,Integer id,String model,
                         String condition,String details,LocalDate visit){
        return type.equals(r.requestType())&&name.equals(r.customerName())&&phone.equals(r.phone())
                &&Objects.equals(id,r.productId())&&Objects.equals(model,r.deviceModel())
                &&Objects.equals(condition,r.deviceCondition())&&Objects.equals(details,r.details())
                &&Objects.equals(visit,r.visitDate());
    }

    private void checkPage(int page,int size){
        if(page<0||page>1000000||size<1||size>100)throw bad("Invalid page.");
    }

    @Transactional(readOnly=true)
    public RequestPage requests(String type,String status,int page,int size){
        if(type==null||status==null||(!"all".equals(type)&&!TYPES.contains(type))||(!"all".equals(status)&&!STATUSES.contains(status)))
            throw bad("Invalid request filter.");
        checkPage(page,size);
        return repo.listRequests(type,status,page,size);
    }

    @Transactional(readOnly=true)
    public StockPage lowStock(int threshold,int page,int size){
        if(threshold<0||threshold>100)throw bad("Low-stock threshold must be 0 to 100.");
        checkPage(page,size);
        return repo.lowStock(threshold,page,size);
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public RequestRow update(long id,StatusUpdate r){
        if(r==null||r.status()==null||r.expectedStatus()==null||!STATUSES.contains(r.status())
                ||!STATUSES.contains(r.expectedStatus()))throw bad("Select a valid status.");
        String note=text(r.adminNote(),300,false,"Admin note");
        RequestRow current=repo.lock(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Request not found."));
        if(!current.status().equals(r.expectedStatus()))throw conflict("Request changed. Refresh before editing.");
        String next=r.status();
        boolean pickup="PICKUP".equals(current.requestType());
        if(next.equals(current.status())){
            repo.updateStatus(id,next,note);
            return repo.byId(id).orElseThrow();
        }
        boolean allowed=switch(current.status()){
            case "NEW" -> Set.of("CONTACTED","CONFIRMED","CANCELLED").contains(next);
            case "CONTACTED" -> Set.of("CONFIRMED","CANCELLED").contains(next);
            case "CONFIRMED" -> Set.of("COMPLETED","CANCELLED").contains(next);
            default -> false;
        };
        if(!allowed)throw conflict("This status change is not allowed.");
        if("CONFIRMED".equals(next)){
            if(current.visitDate()!=null&&current.visitDate().isBefore(today()))
                throw conflict("Requested visit date has passed. Contact customer and create a fresh request.");
            if(pickup&&!repo.holdPhone(current.productId()))throw conflict("No available stock. Do not confirm.");
        }
        if(pickup&&"CONFIRMED".equals(current.status())&&"CANCELLED".equals(next)){
            if(!repo.releasePhone(current.productId()))throw conflict("Could not return the reserved stock.");
        }
        // Completion of a confirmed pickup consumes the already reserved unit.
        // No second decrement. Status and stock changes commit together.
        repo.updateStatus(id,next,note);
        return repo.byId(id).orElseThrow();
    }
}
