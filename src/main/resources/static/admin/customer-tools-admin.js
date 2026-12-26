"use strict";
(()=>{
 const $=id=>document.getElementById(id);
 if(!$("at-phone"))return;
 const prefix="/api/admin/customer-tools";
 const money=new Intl.NumberFormat("en-IN",{style:"currency",currency:"INR"});
 const conditions={WORKING:"Working normally",DAMAGED:"Damaged but working",NOT_WORKING:"Not working"};
 function el(tag,text=""){const n=document.createElement(tag);n.textContent=text;return n;}
 function msg(id,text,style=""){const p=$(id);p.textContent=text;p.className="notice"+(style?" "+style:"");p.hidden=!text;}
 async function json(path,options={}){
   const r=await fetch(path,{cache:"no-store",credentials:"same-origin",...options});
   const data=await r.json().catch(()=>null);
   if(r.redirected||r.status===401||r.status===403)throw Error("Admin session or permission required. Sign in again.");
   if(!r.ok||data===null)throw Error(data?.message||"Unable to load store data ("+r.status+").");
   return data;
 }
 async function post(path,data){
   const csrf=await json("/api/admin/csrf");
   if(!csrf.headerName||!csrf.token)throw Error("Could not obtain admin security token.");
   await json(prefix+path,{method:"POST",headers:{"Content-Type":"application/json",[csrf.headerName]:csrf.token},body:JSON.stringify(data)});
 }
 function handle(id,work,messageId){
   const form=$(id),button=form.querySelector('button[type="submit"]');
   form.addEventListener("submit",async e=>{e.preventDefault();if(button.disabled||!form.reportValidity())return;button.disabled=true;try{await work();}catch(ex){msg(messageId,ex.message,"error");}finally{button.disabled=false;}});
 }
 function action(text,fn,messageId){const b=el("button",text);b.type="button";b.className="action secondary";b.onclick=async()=>{b.disabled=true;try{await fn();}catch(ex){msg(messageId,ex.message,"error");}finally{b.disabled=false;}};return b;}
 function cell(row,content){const td=el("td");if(typeof content==="string")td.textContent=content;else td.append(content);row.append(td);}
 function empty(root,n,text){const row=el("tr"),td=el("td",text);td.colSpan=n;row.append(td);root.replaceChildren(row);}
 let mappingVersion=0,valueVersion=0;
 async function mappings(){
   const root=$("at-mapping-rows"),phoneId=Number($("at-phone").value),version=++mappingVersion;
   if(!phoneId){empty(root,4,"Select a phone.");return;}
   empty(root,4,"Loading…");
   try{
     const rows=await json(prefix+"/accessories?"+new URLSearchParams({phoneId:String(phoneId)}));
     if(version!==mappingVersion)return;
     root.replaceChildren();
     if(!rows.length){empty(root,4,"No compatibility mappings for this phone.");return;}
     for(const item of rows){
       const row=el("tr");const p=item.product;
       cell(row,p.productName+" · "+p.code);cell(row,item.note||"—");
       cell(row,(item.enabled?"Enabled":"Disabled")+" · Stock: "+p.stockQuantity);
       if(item.enabled)cell(row,action("Disable",async()=>{await post("/accessories",{phoneId,accessoryId:p.productId,note:item.note||"",enabled:false});await mappings();msg("at-mapping-message","Mapping disabled.","success");},"at-mapping-message"));
       else cell(row,"Select both products and save to enable.");
       root.append(row);
     }
   }catch(e){if(version===mappingVersion){empty(root,4,"Unable to load mappings.");throw e;}}
 }
 async function catalogue(kind){
   const isPhone=kind==="phone",id=isPhone?"at-phone":"at-accessory",select=$(id);
   const rows=await json("/api/customer-tools/catalogue?"+new URLSearchParams({kind,q:$(id+"-q").value.trim()}));
   const current=select.value;const option=el("option","Choose "+kind);option.value="";select.replaceChildren(option);
   for(const p of rows){const o=el("option",p.productName+" · "+p.code+" · stock "+p.stockQuantity);o.value=String(p.productId);select.append(o);}
   if(rows.some(p=>String(p.productId)===current))select.value=current;
   else if(rows.length===1)select.value=String(rows[0].productId);
   msg("at-mapping-message",rows.length?rows.length+" "+kind+" result(s).":"No visible non-sample "+kind+" found. Add actual products in Products first.");
   if(isPhone)await mappings();
 }
 handle("at-phone-search",()=>catalogue("phone"),"at-mapping-message");
 handle("at-accessory-search",()=>catalogue("accessory"),"at-mapping-message");
 $("at-phone").addEventListener("change",()=>mappings().catch(e=>msg("at-mapping-message",e.message,"error")));
 $("at-refresh-mappings").onclick=()=>mappings().catch(e=>msg("at-mapping-message",e.message,"error"));
 handle("at-mapping-form",async()=>{
    await post("/accessories",{phoneId:Number($("at-phone").value),accessoryId:Number($("at-accessory").value),note:$("at-note").value.trim(),enabled:true});
    await mappings();msg("at-mapping-message","Verified mapping saved.","success");$("at-note").value="";
 },"at-mapping-message");
 async function values(){
   const root=$("at-value-rows"),version=++valueVersion;
   empty(root,5,"Loading…");
   try {
    const rows=await json(prefix+"/exchange-values?"+new URLSearchParams({q:$("at-value-q").value.trim()}));
    if(version!==valueVersion)return;
    root.replaceChildren();
    if(!rows.length){empty(root,5,"No exchange ranges configured.");return;}
    for(const r of rows){const row=el("tr");cell(row,r.model);cell(row,conditions[r.condition]||r.condition);cell(row,money.format(r.lowValue)+" – "+money.format(r.highValue));cell(row,r.enabled?"Published":"Hidden");
      cell(row,action("Edit",async()=>{$("at-model").value=r.model;$("at-condition").value=r.condition;$("at-low").value=r.lowValue;$("at-high").value=r.highValue;$("at-enabled").checked=r.enabled;$("at-model").focus();},"at-value-message"));root.append(row);}
   }catch(e){if(version===valueVersion){empty(root,5,"Unable to load ranges.");throw e;}}
 }
 handle("at-value-search",values,"at-value-message");
 handle("at-value-form",async()=>{
   const low=$("at-low").valueAsNumber,high=$("at-high").valueAsNumber;
   if(!Number.isFinite(low)||!Number.isFinite(high)||low>high)throw Error("Minimum cannot exceed maximum.");
   await post("/exchange-values",{model:$("at-model").value.trim(),condition:$("at-condition").value,lowValue:low,highValue:high,enabled:$("at-enabled").checked});
   $("at-value-q").value="";await values();msg("at-value-message","Exchange range saved.","success");
 },"at-value-message");
 empty($("at-mapping-rows"),4,"Select a phone.");
 values().catch(e=>msg("at-value-message",e.message,"error"));
})();
