package com.sailaja.mobiles.controller;

import com.sailaja.mobiles.service.CustomerToolsService;
import com.sailaja.mobiles.service.CustomerToolsService.*;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/customer-tools")
@ConditionalOnProperty(name="app.local-crud.enabled",havingValue="true")
public class AdminCustomerToolsController {
    private final CustomerToolsService service;
    public AdminCustomerToolsController(CustomerToolsService service){this.service=service;}
    @GetMapping("/accessories")
    public ResponseEntity<?> accessories(@RequestParam(name="phoneId")int phoneId){return ok(service.accessories(phoneId,true));}
    @PostMapping(value="/accessories",consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> setMapping(@RequestBody MappingUpdate update){service.setMapping(update);return ok(Map.of("saved",true));}
    @GetMapping("/exchange-values")
    public ResponseEntity<?> exchange(@RequestParam(name="q",defaultValue="")String q,@RequestParam(name="condition",defaultValue="all")String condition){return ok(service.exchange(q,condition,true));}
    @PostMapping(value="/exchange-values",consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> setExchange(@RequestBody ExchangeUpdate update){service.setExchange(update);return ok(Map.of("saved",true));}
    private ResponseEntity<?> ok(Object data){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(data);}
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<?> failure(ResponseStatusException ex){return ResponseEntity.status(ex.getStatusCode()).cacheControl(CacheControl.noStore()).body(Map.of("message",ex.getReason()==null?"Request failed.":ex.getReason()));}
}
