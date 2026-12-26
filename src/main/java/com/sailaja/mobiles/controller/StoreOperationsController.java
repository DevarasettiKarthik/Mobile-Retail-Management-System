package com.sailaja.mobiles.controller;

import com.sailaja.mobiles.service.StoreOperationsService;
import com.sailaja.mobiles.service.StoreOperationsService.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/store-services")
public class StoreOperationsController {
    private final StoreOperationsService service;
    private final String origin;
    public StoreOperationsController(StoreOperationsService service,
        @Value("${STORE_PUBLIC_ORIGIN:${GIVEAWAY_PUBLIC_ORIGIN:http://localhost:8080}}") String origin){
        this.service=service;this.origin=origin;
    }
    @GetMapping("/finder")
    public ResponseEntity<FinderResult> finder(
            @RequestParam(name="maxPrice") BigDecimal maxPrice,
            @RequestParam(name="brand",defaultValue="all") String brand,
            @RequestParam(name="priority",defaultValue="daily") String priority,
            @RequestParam(name="q",defaultValue="") String q){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(service.finder(maxPrice,brand,priority,q));
    }
    @GetMapping("/brands")
    public ResponseEntity<List<String>> brands(){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.brands());
    }
    @PostMapping(value="/requests",consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Receipt> submit(@RequestHeader(value="Origin",required=false) String source,
                                          @RequestBody Submission request){
        if(!origin.equals(source))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Invalid origin.");
        return ResponseEntity.accepted().cacheControl(CacheControl.noStore()).body(service.submit(request));
    }
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String,String>> handle(ResponseStatusException ex){
        return ResponseEntity.status(ex.getStatusCode()).cacheControl(CacheControl.noStore())
            .body(Map.of("message",ex.getReason()==null?"Request failed.":ex.getReason()));
    }
}
