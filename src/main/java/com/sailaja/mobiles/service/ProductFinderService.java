package com.sailaja.mobiles.service;

import com.sailaja.mobiles.repository.ProductFinderRepository;
import com.sailaja.mobiles.repository.ProductFinderRepository.Page;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProductFinderService {
    private final ProductFinderRepository repository;
    private static final Map<String,List<String>> GROUPS=Map.of(
        "mobile",List.of("MOBILE"),
        "keypad",List.of("KEYPAD"),
        "tv",List.of("TELEVISION"),
        "audio",List.of("SOUNDBAR","SPEAKER"),
        "accessories",List.of("ACCESSORY","CHARGER","CABLE","EARPHONE","EARBUDS","NECKBAND",
            "SCREEN_PROTECTOR","POUCH","POWER_BANK","MEMORY_CARD","SMARTWATCH")
    );
    // A priority is only a keyword mentioned in the recorded specifications.
    private static final Map<String,String> PRIORITIES=Map.of("daily","","gaming","gaming","camera","camera","battery","battery");
    public ProductFinderService(ProductFinderRepository repository){this.repository=repository;}
    private ResponseStatusException bad(String message){return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}
    private String clean(String input,int max){
        String value=input==null?"":input.strip();
        if(value.length()>max||value.codePoints().anyMatch(Character::isISOControl))throw bad("Invalid search text.");
        return value;
    }
    private List<String> categories(String group,String category){
        List<String> allowed=group==null?null:GROUPS.get(group);
        if(allowed==null)throw bad("Invalid product group.");
        if("all".equals(category))return allowed;
        if(category==null||!allowed.contains(category))throw bad("Invalid category for this product group.");
        return List.of(category);
    }
    @Transactional(readOnly=true)
    public List<String> brands(String group,String category){return repository.brands(categories(group,category));}
    @Transactional(readOnly=true)
    public Page find(String group,String category,BigDecimal budget,String brand,String q,String priority,int page,int size){
        if(budget==null||budget.compareTo(BigDecimal.ONE)<0||budget.compareTo(new BigDecimal("99999999.99"))>0||budget.stripTrailingZeros().scale()>2)
            throw bad("Enter a valid maximum budget.");
        if(page<0||page>100000||size<1||size>24)throw bad("Invalid search page.");
        String key=priority==null?null:PRIORITIES.get(priority);
        if(key==null||(!"mobile".equals(group)&&!"daily".equals(priority)))throw bad("Invalid priority.");
        return repository.find(categories(group,category),budget,clean(brand,50),clean(q,120),key,page,size);
    }
}
