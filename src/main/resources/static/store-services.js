"use strict";
(()=>{
 const $=id=>document.getElementById(id);
 const fmt=new Intl.NumberFormat("en-IN",{style:"currency",currency:"INR",maximumFractionDigits:2});
 let selected=null;
 const referenceCache=new WeakMap();
 function node(tag,text="",cls=""){const el=document.createElement(tag);el.textContent=text;if(cls)el.className=cls;return el;}
 function notice(el,text,type=""){el.textContent=text;el.className="notice"+(type?" "+type:"");el.hidden=!text;}
 function indiaDate(days=0){
   const parts=new Intl.DateTimeFormat("en-CA",{timeZone:"Asia/Kolkata",year:"numeric",month:"2-digit",day:"2-digit"}).formatToParts(new Date());
   const get=t=>Number(parts.find(p=>p.type===t).value);
   return new Date(Date.UTC(get("year"),get("month")-1,get("day")+days)).toISOString().slice(0,10);
 }
 document.querySelectorAll(".visit-date").forEach(el=>{el.min=indiaDate();el.max=indiaDate(30);});
 async function json(url,options={}){
   if(url.startsWith("/api/customer-tools/catalogue?")&&!url.includes("liveOnly=true"))return window.SailajaCatalogue.query(url.split("?")[1]);
   const response=await fetch(url,{cache:"no-store",credentials:"omit",...options});
   const data=await response.json().catch(()=>null);
   if(!response.ok)throw Error(data?.message||"Request unavailable ("+response.status+"). Please try again.");
   if(data===null)throw Error("Unexpected response from the store.");
   return data;
 }
 // Shared state for the eight service cards. Only the selected panel is rendered.
 const cards=[...document.querySelectorAll("[data-service]")];
 const panels=[...document.querySelectorAll("[data-service-panel]")];
 const panelIds=new Set(panels.map(p=>p.dataset.servicePanel));
 const finders=new Map();
 let accessoryMode="budget";
 function setPanel(id,changeHash=true,scroll=false){
   if(!panelIds.has(id))id="finder";
   panels.forEach(p=>{p.hidden=p.dataset.servicePanel!==id;});
   cards.forEach(c=>{const on=c.dataset.service===id;c.classList.toggle("active",on);if(on)c.setAttribute("aria-current","true");else c.removeAttribute("aria-current");});
   if(changeHash&&location.hash!=="#"+id)history.replaceState(null,"","#"+id);
   const state=finders.get(id==="accessories"?"accessory":id);
   if(state&&!(id==="accessories"&&accessoryMode==="compatible"))void ensureBrands(state);
   if(scroll)$(id).scrollIntoView({behavior:"smooth",block:"start"});
 }
 for(const c of cards)c.addEventListener("click",e=>{e.preventDefault();setPanel(c.dataset.service);});
 for(const a of document.querySelectorAll("[data-open-service]"))a.addEventListener("click",e=>{e.preventDefault();setPanel(a.dataset.openService,true,true);});
 window.addEventListener("hashchange",()=>{const id=location.hash.slice(1);if(panelIds.has(id))setPanel(id,false,true);});
 function showAccessoryMode(mode){
   accessoryMode=mode==="compatible"?"compatible":"budget";
   $("accessory-budget-view").hidden=accessoryMode!=="budget";
   $("accessory-compatible-view").hidden=accessoryMode!=="compatible";
   document.querySelectorAll("[data-accessory-mode]").forEach(b=>b.setAttribute("aria-pressed",String(b.dataset.accessoryMode===accessoryMode)));
   if(accessoryMode==="budget"&&finders.has("accessory"))void ensureBrands(finders.get("accessory"));
 }
 document.querySelectorAll("[data-accessory-mode]").forEach(b=>b.addEventListener("click",()=>showAccessoryMode(b.dataset.accessoryMode)));

 function selectPhone(item){
   if(item.category!=="MOBILE"||Number(item.stockQuantity)<1)return;
   if($("pickup-form").querySelector('button[type="submit"]').disabled)return;
   selected=item.productId;
   $("selected-phone").textContent=item.productName+" · "+fmt.format(item.price)+" — price and availability rechecked by staff.";
   $("pickup-form").hidden=false;
   notice($("pickup-message"),"");
   setPanel("pickup",true,true);
   $("pickup-form").elements.customerName.focus({preventScroll:true});
 }
 const CATEGORY_NAMES={MOBILE:"Smartphone",KEYPAD:"Keypad phone",TELEVISION:"Television",SOUNDBAR:"Soundbar",SPEAKER:"Speaker",ACCESSORY:"Accessory",CHARGER:"Charger",CABLE:"Charging cable",EARPHONE:"Earphone",EARBUDS:"Earbuds",NECKBAND:"Neckband",SCREEN_PROTECTOR:"Screen protector",POUCH:"Case / pouch",POWER_BANK:"Power bank",MEMORY_CARD:"Memory card",SMARTWATCH:"Smartwatch"};
 function card(item,state,priority){
   const c=node("article","","product-card");
   if(typeof item.imageUrl==="string"&&!item.imageUrl.includes("..")&&/^(?:\.\/|\/)?IMAGES\/[A-Za-z0-9._-]+\.(?:jpg|jpeg|png|webp)$/i.test(item.imageUrl)){
      const img=node("img");img.src="/"+item.imageUrl.replace(/^(\.\/|\/)/,"");img.alt=item.productName;img.loading="lazy";img.onerror=()=>{img.hidden=true;};c.append(img);
   }
   c.append(node("span",CATEGORY_NAMES[item.category]||"Product","tag"));
   if(state.group==="mobile"&&priority!=="daily"&&item.priorityMatch)c.append(node("span","Priority mentioned in recorded specifications","tag"));
   c.append(node("h3",item.productName),node("p",[item.brand,item.code].filter(Boolean).join(" · "),"product-brand"),
      node("p",item.specifications||"Specifications not recorded. Ask the store.","product-specs"),
      node("span",fmt.format(item.price),"price"),node("p","Sample listing — confirm price and stock with store"));
   if(state.group==="mobile"&&priority!=="daily"&&!item.priorityMatch)c.append(node("p","Budget match only; confirm your priority with the shop.","help"));
   const actions=node("div","","product-card-actions");
   if(item.category==="MOBILE"&&!item.demo&&item.stockQuantity>0){
      const b=node("button","Reserve for pickup","action");b.type="button";b.addEventListener("click",()=>selectPhone(item));actions.append(b);
   }else{
      // Existing reservation workflow supports smartphones only. Do not imply
      // a reservation for a TV, keypad phone, audio product or accessory.
      const link=node("a","Enquire at store","action secondary");link.href="/#contact";actions.append(link);
   }
   const wish=node("button","Save item","tool-wish-button");wish.type="button";wish.dataset.wishId=String(item.productId);
   if(window.SailajaCustomerTools?.hasWishlist(item.productId)){wish.textContent="Saved";wish.disabled=true;}
   wish.addEventListener("click",()=>{
      try{if(!window.SailajaCustomerTools)throw Error("Customer tools unavailable. Refresh the page.");
       window.SailajaCustomerTools.saveWishlist(item.productId);wish.textContent="Saved";wish.disabled=true;
      }catch(e){notice(state.message,e.message,"error");}
   });
   actions.append(wish);c.append(actions);return c;
 }
 function value(form,name,fallback=""){return form.elements.namedItem(name)?.value??fallback;}
 function paramsOf(state){const f=state.form;return {view:"finder",group:state.group,category:value(f,"category","all"),maxPrice:value(f,"budget"),brand:value(f,"brand"),q:value(f,"q").trim(),priority:value(f,"priority","daily"),size:"12",liveOnly:String(!!f.elements.namedItem("liveOnly")?.checked)};}
 async function ensureBrands(state){
   const category=value(state.form,"category","all");
   if(state.brandLoading===category||(state.brandCategory===category&&state.brandLoading===null))return;
   const version=++state.brandVersion;
   state.brandLoading=category;
   state.brandCategory=null;
   const select=state.form.elements.namedItem("brand");
   const previous=select.value;
   select.disabled=true;
   try{
      const items=await json("/api/customer-tools/catalogue?"+new URLSearchParams({view:"brands",group:state.group,category}));
      if(version!==state.brandVersion)return;
      if(!Array.isArray(items))throw Error("Unexpected brand response.");
      const any=node("option","Any brand");any.value="";select.replaceChildren(any);
      items.forEach(brand=>{const o=node("option",brand);o.value=brand;select.append(o);});
      select.value=items.includes(previous)?previous:"";
      state.brandCategory=category;
   }catch(e){
      if(version===state.brandVersion){
       const any=node("option","Any brand");any.value="";select.replaceChildren(any);
       notice(state.message,"Brand choices could not load. You can still try a search. "+e.message,"error");
      }
   }finally{if(version===state.brandVersion){state.brandLoading=null;select.disabled=false;}}
 }
 function invalidate(state){
   state.searchVersion++;
   state.query=null;state.results.replaceChildren();state.pager.hidden=true;notice(state.message,"Choose your filters and search available products.");
 }
 async function search(state,page,params){
   if(!params)return;
   const v=++state.searchVersion;
   state.button.disabled=true;state.prev.disabled=true;state.next.disabled=true;state.results.replaceChildren();state.pager.hidden=true;
   notice(state.message,"Searching catalogue…");
   try{
     const data=await json("/api/customer-tools/catalogue?"+new URLSearchParams({...params,page:String(page)}));
     if(v!==state.searchVersion)return;
     if(!Array.isArray(data.items)||!Number.isFinite(data.totalPages)||!Number.isFinite(data.totalElements))throw Error("Unexpected inventory response.");
     state.query=params;state.page=data.page;state.totalPages=data.totalPages;
     state.results.replaceChildren(...data.items.map(item=>card(item,state,params.priority)));
     const first=data.items.length?data.page*data.size+1:0,last=data.items.length?first+data.items.length-1:0;
     notice(state.message,data.items.length?"Showing "+first+"–"+last+" of "+data.totalElements+" matching products.":"No catalogue products match. Try a different budget or brand, or ask the store.");
     state.pager.hidden=data.totalPages<=1;
     state.pageLabel.textContent="Page "+(data.page+1)+" of "+data.totalPages;
     state.prev.disabled=data.page<=0;
     state.next.disabled=data.page+1>=data.totalPages;
   }catch(e){if(v===state.searchVersion)notice(state.message,e.message,"error");}
   finally{if(v===state.searchVersion)state.button.disabled=false;}
 }
 for(const form of document.querySelectorAll("[data-finder]")){
   const prefix=form.dataset.prefix,group=form.dataset.finder;
   const state={form,group,prefix,message:$(prefix+"-message"),results:$(prefix+"-results"),pager:$(prefix+"-pager"),
      pageLabel:$(prefix+"-page"),prev:$(prefix+"-prev"),next:$(prefix+"-next"),button:form.querySelector('button[type="submit"]'),
      brandCategory:null,brandLoading:null,brandVersion:0,searchVersion:0,query:null,page:0,totalPages:0};
   finders.set(prefix,state);
   form.addEventListener("submit",e=>{e.preventDefault();if(form.reportValidity()&&!state.button.disabled)void search(state,0,paramsOf(state));});
   form.addEventListener("input",()=>{invalidate(state);state.button.disabled=false;});
   form.elements.namedItem("category").addEventListener("change",()=>{invalidate(state);state.button.disabled=false;void ensureBrands(state);});
   state.prev.addEventListener("click",()=>{if(state.page>0&&state.query)void search(state,state.page-1,state.query);});
   state.next.addEventListener("click",()=>{if(state.page+1<state.totalPages&&state.query)void search(state,state.page+1,state.query);});
 }
 for(const form of document.querySelectorAll(".request-form")){
   form.addEventListener("submit",async e=>{
     e.preventDefault();
     if(!form.reportValidity())return;
     const type=form.dataset.type;
     const msg=$(type.toLowerCase()+"-message");
     const button=form.querySelector('button[type="submit"]');
     if(button.disabled)return;
     if(type==="PICKUP"&&selected===null){notice(msg,"Choose an available phone first.","error");return;}
     const fields=new FormData(form);
     const payload={requestType:type,customerName:String(fields.get("customerName")).trim(),
       phone:String(fields.get("phone")).trim(),productId:type==="PICKUP"?selected:null,
       deviceModel:type==="PICKUP"?null:String(fields.get("deviceModel")||"").trim(),
       deviceCondition:type==="EXCHANGE"?String(fields.get("deviceCondition")):null,
       details:String(fields.get("details")||"").trim()||null,
       visitDate:String(fields.get("visitDate")||"")||null,acceptedRules:fields.has("acceptedRules")};
     const fingerprint=JSON.stringify(payload);
     const previous=referenceCache.get(form);
     if(previous?.fingerprint===fingerprint)payload.reference=previous.reference;
     else{
       if(!globalThis.crypto?.randomUUID){notice(msg,"Open this page on HTTPS or localhost to submit securely.","error");return;}
       payload.reference=crypto.randomUUID();referenceCache.set(form,{fingerprint,reference:payload.reference});
     }
     button.disabled=true;notice(msg,"Submitting request…");
     try{
       const data=await json("/api/store-services/requests",{method:"POST",headers:{"Content-Type":"application/json",Accept:"application/json"},body:JSON.stringify(payload)});
       if(typeof data.reference!=="string")throw Error("Request confirmation not received. Retry the same details.");
       referenceCache.delete(form);form.reset();
       notice(msg,"Request received! Reference: "+data.reference+". The store will contact you to confirm. Do not pay online.","success");
       if(window.SailajaCustomerTools){
         const track=node("button","Track this request","action secondary");track.type="button";track.style.marginTop="10px";
         track.addEventListener("click",()=>{try{window.SailajaCustomerTools.trackReference(data.reference);}catch(e){const tip=node("p",e.message,"help");msg.append(tip);}});msg.append(document.createElement("br"),track);
       }
       if(type==="PICKUP"){selected=null;form.hidden=true;$("selected-phone").textContent="Choose another smartphone using Smart Mobile Finder to make a new request.";}
     }catch(error){notice(msg,error.message,"error");}
     finally{button.disabled=false;}
   });
 }
 const requested=location.hash.slice(1);setPanel(panelIds.has(requested)?requested:"finder",false);
})();
