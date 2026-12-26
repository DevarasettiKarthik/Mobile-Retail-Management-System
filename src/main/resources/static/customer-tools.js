"use strict";
(()=>{
 const $=id=>document.getElementById(id);
 const key="sailaja-wishlist-v1";
 const transferKey="sailaja-tracking-handoff-v1";
 const toolsPage="/customer-tools.html";
 function getIds(){try{const data=JSON.parse(localStorage.getItem(key)||"[]");return Array.isArray(data)?[...new Set(data.filter(n=>Number.isInteger(n)&&n>0))].slice(0,30):[];}catch(_){return [];}}
 function persistIds(ids){try{localStorage.setItem(key,JSON.stringify(ids));}catch(_){throw Error("Saved items storage is unavailable in this browser.");}}
 function saveProduct(id){if(!Number.isInteger(id)||id<1)throw Error("Invalid product.");const ids=getIds();if(!ids.includes(id)){if(ids.length>=30)throw Error("Saved items limit reached. Remove a saved product first.");persistIds([...ids,id]);}}
 function handoffReference(reference){
   // One-time, same-tab handoff. Never add the private reference to URLs.
   try{sessionStorage.setItem(transferKey,JSON.stringify({reference,created:Date.now()}));}
   catch(_){throw Error("Copy your private reference, then open Customer Tools to track your request.");}
   location.assign(toolsPage+"#tool-track");
 }
 const money=new Intl.NumberFormat("en-IN",{style:"currency",currency:"INR",maximumFractionDigits:2,minimumFractionDigits:2});
 const fmt=n=>money.format(Number(n));
 const conditionNames={WORKING:"Working normally",DAMAGED:"Damaged but working",NOT_WORKING:"Not working"};
 function elem(tag,txt="",cls=""){const n=document.createElement(tag);n.textContent=txt;if(cls)n.className=cls;return n;}
 function msg(id,txt,cls=""){const p=$(id);p.textContent=txt;p.className="notice"+(cls?" "+cls:"");p.hidden=!txt;}
 async function api(path,options={}){
   if(path.startsWith("/catalogue?")&&!path.includes("kind=phone"))return window.SailajaCatalogue.query(path.split("?")[1]);
   if(path.startsWith("/wishlist?"))return window.SailajaCatalogue.query({ids:new URLSearchParams(path.split("?")[1]).get("ids")});
   const res=await fetch("/api/customer-tools"+path,{cache:"no-store",credentials:"omit",...options});
   const data=await res.json().catch(()=>null);
   if(!res.ok||data===null)throw Error(data?.message||"Unable to load the store data ("+res.status+").");
   return data;
 }
 function submit(id,work,errorId){
   const form=$(id);if(!form)return;const b=form.querySelector('button[type="submit"]');
   form.addEventListener("submit",async e=>{e.preventDefault();if(!form.reportValidity()||b.disabled)return;
      b.disabled=true;try{await work();}catch(error){msg(errorId,error.message,"error");}finally{b.disabled=false;}
   });
 }
 // Accessory search belongs to Store Services, independent of the finance page.
 if($("compat-search")&&$("compat-form")){
 async function searchPhones(){
    $("compat-results").replaceChildren();msg("compat-msg","Searching phones…");
    const rows=await api("/catalogue?"+new URLSearchParams({kind:"phone",q:$("compat-query").value.trim()}));
    const select=$("compat-phone");select.replaceChildren();const opt=elem("option","Choose phone");opt.value="";select.append(opt);
    rows.forEach(p=>{const o=elem("option",p.productName+" · "+p.code);o.value=String(p.productId);select.append(o);});
    if(rows.length===1)select.value=String(rows[0].productId);
    msg("compat-msg",rows.length?rows.length+" matching phone(s). Select your model.":"No real catalogue phones found.");
 }
 submit("compat-search",searchPhones,"compat-msg");
 $("compat-phone").addEventListener("change",()=>{$("compat-results").replaceChildren();msg("compat-msg","");});
 submit("compat-form",async()=>{
   $("compat-results").replaceChildren();msg("compat-msg","Checking compatibility…");
   const rows=await api("/accessories?"+new URLSearchParams({phoneId:$("compat-phone").value}));
   $("compat-results").replaceChildren(...rows.map(item=>productCard(item.product,item.note,false,"compat-msg")));
   msg("compat-msg",rows.length?rows.length+" currently available compatible accessory(s).":"No staff-confirmed in-stock accessories yet. Please ask the store.");
 },"compat-msg");
 }
 if(!$("tool-emi")&&!$("tool-wishlist")){
   window.SailajaCustomerTools={hasWishlist(id){return getIds().includes(Number(id));},saveWishlist(id){addWish(Number(id));},trackReference:handoffReference,openWishlist(){location.assign("/saved-items.html");}};
   window.addEventListener("storage",event=>{if(event.key===key)updateCount();});
   window.addEventListener("pageshow",updateCount);
   updateCount();
   return;
 }
 const validTabs=new Set([...document.querySelectorAll(".tool-pane")].map(p=>p.dataset.pane));
 function setTab(name,changeHash=true){
   if(!validTabs.has(name))name=validTabs.values().next().value;
   document.querySelectorAll(".tool-tab").forEach(b=>{const on=b.dataset.tool===name;b.classList.toggle("active",on);b.setAttribute("aria-pressed",String(on));});
   document.querySelectorAll(".tool-pane").forEach(p=>{p.hidden=p.dataset.pane!==name;});
   if(name==="wishlist")void refreshWishlist();
   if(changeHash&&location.hash!=="#tool-"+name)history.replaceState(null,"","#tool-"+name);
 }
 document.querySelectorAll(".tool-tab").forEach(b=>b.addEventListener("click",()=>setTab(b.dataset.tool)));
 // Use a numerically stable formula for a reducing-balance monthly payment.
 function calculate(price,down,annual,months){
   if(![price,down,annual,months].every(Number.isFinite)||price<1||price>10000000||down<0||down>price||annual<0||annual>60||!Number.isInteger(months)||months<1||months>120)throw Error("Check price, down payment, annual rate and duration.");
   const principal=price-down,r=annual/1200;
   const monthly=r===0?principal/months:principal*r/(-Math.expm1(-months*Math.log1p(r)));
   const total=monthly*months+down;
   return {monthly,principal,interest:Math.max(0,total-price),total};
 }
 $("emi-form")?.addEventListener("submit",e=>{
   e.preventDefault();$("emi-results").hidden=true;$("emi-empty").hidden=false;
   if(!$("emi-form").reportValidity())return;
   try{
    const v=calculate(...["emi-price","emi-down","emi-rate","emi-months"].map(id=>$(id).valueAsNumber));
    ["monthly","principal","interest","total"].forEach(k=>$("emi-"+k).textContent=fmt(v[k]));
    const totalLoan=v.principal+v.interest;
    $("emi-bar-principal").style.width=(totalLoan>0?(100*v.principal/totalLoan):100)+"%";
    $("emi-empty").hidden=true;$("emi-results").hidden=false;msg("emi-msg","");
   }catch(error){msg("emi-msg",error.message,"error");}
 });
 $("emi-form")?.addEventListener("input",()=>{$("emi-results").hidden=true;$("emi-empty").hidden=false;msg("emi-msg","");});
 const requestNames={PICKUP:"Pickup reservation",EXCHANGE:"Exchange enquiry",REPAIR:"Repair visit"};
 const explanations={NEW:"Your request has been received. The store has not confirmed it yet.",CONTACTED:"The store marked your request as contacted.",CONFIRMED:"The store has confirmed the request. Contact the shop if you need to change your visit.",COMPLETED:"The store marked this request as completed.",CANCELLED:"This request was cancelled."};
 $("track-reference")?.addEventListener("input",()=>{$("track-result").hidden=true;msg("track-msg","");});
 submit("track-form",async()=>{
   $("track-result").hidden=true;msg("track-msg","Checking status…");
   const reference=$("track-reference").value.trim();
   const result=await api("/track",{method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify({reference})});
   if($("track-reference").value.trim()!==reference){msg("track-msg","");return;}
   $("track-type").textContent=requestNames[result.requestType]||"Service request";
   $("track-status").textContent=result.status;$("track-status").dataset.status=result.status;
   $("track-explain").textContent=explanations[result.status]||"Contact the store for details.";
   $("track-result").hidden=false;msg("track-msg","");
 },"track-msg");
 function safeImage(path){return typeof path==="string"&&!path.includes("..")&&/^(?:\.\/|\/)?IMAGES\/[A-Za-z0-9._-]+\.(?:jpg|jpeg|png|webp)$/i.test(path)?"/"+path.replace(/^(\.\/|\/)/,""):null;}
 function productCard(p,note="",remove=false,errorId="wish-search-message"){
   const card=elem("article","","product-card");
   const src=safeImage(p.imageUrl);
   if(src){const img=elem("img");img.src=src;img.alt=p.productName;img.loading="lazy";img.onerror=()=>img.hidden=true;card.append(img);}
   card.append(elem("h3",p.productName),elem("p",p.specifications||""),elem("span",fmt(p.price),"price"),elem("p",p.demo?"Sample listing — confirm price and stock":Number(p.stockQuantity)>0?"Available: "+p.stockQuantity+" unit(s)":"Currently out of stock"));
   if(note)card.append(elem("p",note));
   const actions=elem("div","","wish-card-actions");
   const b=elem("button",remove?"Remove":"Save item","action secondary");b.type="button";if(!remove)b.dataset.wishId=String(p.productId);
   b.addEventListener("click",()=>{try{if(remove){saveIds(getIds().filter(id=>id!==p.productId));void refreshWishlist();}else{addWish(p.productId);b.textContent="Saved";b.disabled=true;}}catch(ex){msg(remove?"wish-message":errorId,ex.message,"error");}});
   if(!remove&&getIds().includes(p.productId)){b.textContent="Saved";b.disabled=true;}
   actions.append(b);
   if(!remove){const emi=elem("button","Estimate EMI","action secondary");emi.type="button";emi.addEventListener("click",()=>{if(!$("tool-emi")){location.assign(toolsPage+"?price="+encodeURIComponent(String(p.price))+"#tool-emi");return;}setTab("emi");$("emi-price").value=String(p.price);$("emi-results").hidden=true;$("emi-empty").hidden=false;$("tool-emi").scrollIntoView({behavior:"smooth",block:"start"});});actions.append(emi);}
   card.append(actions);return card;
 }
 submit("estimate-form",async()=>{
   $("estimate-results").replaceChildren();msg("estimate-msg","Checking store values…");
   const rows=await api("/exchange-values?"+new URLSearchParams({q:$("estimate-model").value.trim(),condition:$("estimate-condition").value}));
   $("estimate-results").replaceChildren(...rows.map(r=>{const card=elem("article","","estimate-card");card.append(elem("h4",r.model),elem("p",conditionNames[r.condition]||r.condition),elem("strong",fmt(r.lowValue)+" – "+fmt(r.highValue)),elem("p","Indicative range only. Inspection required."));return card;}));
   msg("estimate-msg",rows.length?"Choose the exact model/variant. Final inspection determines the actual quote.":"No store valuation configured for this model and condition. Request a quote.");
 },"estimate-msg");
 function saveIds(ids){persistIds(ids);updateCount();}
 function updateCount(){const ids=getIds();if($("wish-count"))$("wish-count").textContent=String(ids.length);document.querySelectorAll("[data-saved-count]").forEach(e=>e.textContent=String(ids.length));document.querySelectorAll("[data-wish-id]").forEach(b=>{const saved=ids.includes(Number(b.dataset.wishId));b.disabled=saved;b.textContent=saved?"Saved":"Save item";});}
 function addWish(id){saveProduct(id);updateCount();if($("tool-wishlist")&&!$("tool-wishlist").hidden)void refreshWishlist();}
 let wishVersion=0;
 async function refreshWishlist(){
   const version=++wishVersion;const ids=getIds();updateCount();const root=$("wish-results");root.replaceChildren();
   if(!ids.length){msg("wish-message","Your saved items list is empty. Search for products below.");return;}
   msg("wish-message","Checking current prices and availability…");
   try{
     const rows=await api("/wishlist?"+new URLSearchParams({ids:ids.join(",")}));
     if(version!==wishVersion)return;
     const byId=new Map(rows.map(p=>[p.productId,p]));
     for(const id of ids){const p=byId.get(id);if(p)root.append(productCard(p,"",true));else{const card=elem("article","","product-card");card.append(elem("h3","Unavailable product"),elem("p","This product is no longer visible in the store catalogue."));const b=elem("button","Remove","action secondary");b.type="button";b.onclick=()=>{try{saveIds(getIds().filter(n=>n!==id));void refreshWishlist();}catch(ex){msg("wish-message",ex.message,"error");}};card.append(b);root.append(card);}}
     msg("wish-message",ids.length+" saved product(s). Sample prices and stock require store confirmation.");
   }catch(e){if(version===wishVersion)msg("wish-message",e.message,"error");}
 }
 submit("wish-search-form",async()=>{
   $("wish-search-results").replaceChildren();msg("wish-search-message","Searching products…");
   const rows=await api("/catalogue?"+new URLSearchParams({kind:"all",q:$("wish-query").value.trim()}));
   $("wish-search-results").replaceChildren(...rows.map(p=>productCard(p)));
   msg("wish-search-message",rows.length?rows.length+" result(s). Refine your search for more specific products.":"No catalogue products match.");
 },"wish-search-message");
 function setReference(reference){setTab("track");$("track-reference").value=reference;$("track-result").hidden=true;msg("track-msg","");}
 window.SailajaCustomerTools={hasWishlist(id){return getIds().includes(Number(id));},trackReference:setReference,saveWishlist(id){addWish(Number(id));},openWishlist(){location.assign("/saved-items.html");}};
 updateCount();
 const initial=location.hash.replace(/^#tool-/,"") || ( $("tool-wishlist") ? "wishlist" : "emi");
 if(initial==="wishlist"&&!$("tool-wishlist")){location.replace("/saved-items.html");return;}
 if(validTabs.has(initial))setTab(initial,false);
 if(initial==="emi"){
   const quoted=new URLSearchParams(location.search||"").get("price");
   const price=Number(quoted);
   if(quoted!==null&&Number.isFinite(price)&&price>=1&&price<=10000000)$("emi-price").value=String(price);
   if(quoted!==null)history.replaceState(null,"",toolsPage+"#tool-emi");
 }
 if(initial==="accessories"){location.assign("/services.html#accessories");return;}

 if(initial==="track"){
    try{
       const data=JSON.parse(sessionStorage.getItem(transferKey)||"null");
       sessionStorage.removeItem(transferKey);
       if(data&&typeof data.reference==="string"&&data.reference.length===36&&Date.now()-data.created<300000)setReference(data.reference);
    }catch(_){/* Customer can paste the reference manually. */}
 }
 window.addEventListener("hashchange",()=>{const name=location.hash.replace(/^#tool-/,"");if(validTabs.has(name))setTab(name,false);});
 window.addEventListener("storage",event=>{if(event.key===key){updateCount();if($("tool-wishlist")&&!$("tool-wishlist").hidden)void refreshWishlist();}});
 $("tools-load-error").hidden=true;
})();
