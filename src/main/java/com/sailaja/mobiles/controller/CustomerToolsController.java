package com.sailaja.mobiles.controller;

import com.sailaja.mobiles.service.CustomerToolsService;
import com.sailaja.mobiles.service.CustomerToolsService.ReferenceRequest;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/customer-tools")
public class CustomerToolsController {
    private final CustomerToolsService service;
    private final String origin;
    public CustomerToolsController(CustomerToolsService service,
        @Value("${STORE_PUBLIC_ORIGIN:${GIVEAWAY_PUBLIC_ORIGIN:http://localhost:8080}}") String origin){this.service=service;this.origin=origin;}
    @GetMapping("/catalogue")
    public ResponseEntity<?> catalogue(@RequestParam(name="kind",defaultValue="all")String kind,@RequestParam(name="q",defaultValue="")String q){return ok(service.catalogue(kind,q));}
    @GetMapping("/wishlist")
    public ResponseEntity<?> wishlist(@RequestParam(name="ids",defaultValue="")String ids){return ok(service.wishlist(ids));}
    @GetMapping("/accessories")
    public ResponseEntity<?> accessories(@RequestParam(name="phoneId")int phoneId){return ok(service.accessories(phoneId,false));}
    @GetMapping("/exchange-values")
    public ResponseEntity<?> exchange(@RequestParam(name="q")String q,@RequestParam(name="condition")String condition){return ok(service.exchange(q,condition,false));}
    @PostMapping(value="/track",consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> track(@RequestHeader(value="Origin",required=false)String source,@RequestBody ReferenceRequest data){
        if(!origin.equals(source))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Invalid origin.");
        return ok(service.track(data));
    }
    private ResponseEntity<?> ok(Object data){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(data);}
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<?> failure(ResponseStatusException ex){return ResponseEntity.status(ex.getStatusCode()).cacheControl(CacheControl.noStore()).body(Map.of("message",ex.getReason()==null?"Request failed.":ex.getReason()));}
}
