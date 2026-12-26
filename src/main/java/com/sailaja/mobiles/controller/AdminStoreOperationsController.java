package com.sailaja.mobiles.controller;

import com.sailaja.mobiles.service.StoreOperationsService;
import com.sailaja.mobiles.service.StoreOperationsService.StatusUpdate;
import com.sailaja.mobiles.repository.StoreOperationsRepository.*;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/store-services")
@ConditionalOnProperty(name="app.local-crud.enabled",havingValue="true")
public class AdminStoreOperationsController {
    private final StoreOperationsService service;
    public AdminStoreOperationsController(StoreOperationsService service){this.service=service;}
    @GetMapping("/requests")
    public ResponseEntity<RequestPage> requests(
            @RequestParam(name="type",defaultValue="all") String type,
            @RequestParam(name="status",defaultValue="all") String status,
            @RequestParam(name="page",defaultValue="0") int page,
            @RequestParam(name="size",defaultValue="25") int size){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(service.requests(type,status,page,size));
    }
    @PostMapping(value="/requests/{id}/status",consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RequestRow> change(@PathVariable("id") long id,@RequestBody StatusUpdate update){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.update(id,update));
    }
    @GetMapping("/low-stock")
    public ResponseEntity<StockPage> lowStock(
            @RequestParam(name="threshold",defaultValue="3") int threshold,
            @RequestParam(name="page",defaultValue="0") int page,
            @RequestParam(name="size",defaultValue="25") int size){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.lowStock(threshold,page,size));
    }
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String,String>> handle(ResponseStatusException ex){
        return ResponseEntity.status(ex.getStatusCode()).cacheControl(CacheControl.noStore())
            .body(Map.of("message",ex.getReason()==null?"Request failed.":ex.getReason()));
    }
}
