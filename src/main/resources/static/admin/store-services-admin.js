"use strict";
(()=>{
 const $=id=>document.getElementById(id), base="/api/admin/store-services";
 const states={NEW:["NEW","CONTACTED","CONFIRMED","CANCELLED"],CONTACTED:["CONTACTED","CONFIRMED","CANCELLED"],CONFIRMED:["CONFIRMED","COMPLETED","CANCELLED"],COMPLETED:["COMPLETED"],CANCELLED:["CANCELLED"]};
 const pages={stock:0,request:0}, busy={stock:false,request:false};
 let saving=false;
 function node(tag,value="",cls=""){const el=document.createElement(tag);el.textContent=value;if(cls)el.className=cls;return el;}
 function message(kind,value,cls=""){const el=$(kind+"-message");el.textContent=value;el.className="notice"+(cls?" "+cls:"");el.hidden=!value;}
 async function json(url,options={}){
   const response=await fetch(url,{credentials:"same-origin",cache:"no-store",...options});
   const data=await response.json().catch(()=>null);
   if(response.redirected||response.status===401||response.status===403)throw Error("Admin session expired or access denied. Reload and sign in again.");
   if(!response.ok||data===null){const e=Error(data?.message||"Request failed ("+response.status+").");e.status=response.status;throw e;}
   return data;
 }
 function pager(kind,data){
   pages[kind]=data.page;
   $(kind+"-page").textContent=data.totalElements+" result(s) · Page "+(data.totalPages?data.page+1:0)+" of "+data.totalPages;
   $(kind+"-prev").disabled=data.page<=0;
   $(kind+"-next").disabled=data.page+1>=data.totalPages;
 }
 function emptyRow(body,columns,text){const td=node("td",text);td.colSpan=columns;const tr=node("tr");tr.append(td);body.append(tr);}
 function stockRow(item){
   const tr=node("tr");[item.productCode,item.productName,item.category,item.stockQuantity].forEach(v=>tr.append(node("td",String(v))));
   tr.append(node("td",item.stockQuantity===0?"Out of stock":"Low stock",item.stockQuantity===0?"out":"warn"));return tr;
 }
 function requestRow(item){
   const tr=node("tr"), ref=node("td"), customer=node("td"), device=node("td"), visit=node("td",item.visitDate||"Not specified"), controls=node("td");
   ref.append(node("strong",item.requestType),node("p",item.reference,"private"));
   customer.append(node("strong",item.customerName),node("p",item.phone));
   device.append(node("strong",item.productName||item.deviceModel||"—"));
   if(item.deviceCondition)device.append(node("p",item.deviceCondition));
   if(item.details)device.append(node("p",item.details));
   const select=node("select");select.className="status-select";select.setAttribute("aria-label","Status for "+item.reference);
   (states[item.status]||[item.status]).forEach(s=>{const o=node("option",s);o.value=s;select.append(o);});select.value=item.status;
   const note=node("textarea");note.className="admin-note";note.rows=2;note.maxLength=300;note.placeholder="Private note";note.value=item.adminNote||"";note.setAttribute("aria-label","Private note for "+item.reference);
   const save=node("button","Save","action");save.type="button";
   save.addEventListener("click",async()=>{
     if(saving||busy.request)return;
     const next=select.value;
     if(item.requestType==="PICKUP"&&item.status!==next&&(next==="CONFIRMED"||(item.status==="CONFIRMED"&&next==="CANCELLED"))){
       if(!confirm(next==="CONFIRMED"?"Confirm pickup and hold one available unit?":"Cancel pickup and return the held unit to stock?"))return;
     }
     saving=true;save.disabled=true;select.disabled=true;note.disabled=true;
     message("request","Saving…");
     try{
       const csrf=await json("/api/admin/csrf");
       if(!csrf.headerName||!csrf.token)throw Error("CSRF token unavailable. Refresh and sign in again.");
       await json(base+"/requests/"+item.requestId+"/status",{method:"POST",headers:{"Content-Type":"application/json",[csrf.headerName]:csrf.token},body:JSON.stringify({expectedStatus:item.status,status:next,adminNote:note.value})});
       saving=false;
       await Promise.all([load("request",pages.request),load("stock",pages.stock)]);
       message("request","Request updated successfully.","success");
     }catch(e){
       saving=false;
       if(e.status===409)await load("request",pages.request);
       message("request",e.message,"error");
     }finally{saving=false;save.disabled=false;select.disabled=false;note.disabled=false;}
   });
   controls.append(node("p","Current: "+item.status),select,note,save);
   tr.append(ref,customer,device,visit,controls);return tr;
 }
 async function load(kind,page=0){
   if(busy[kind]||(kind==="request"&&saving))return;
   busy[kind]=true;
   const form=$(kind+"-filter"), button=form.querySelector("button");button.disabled=true;
   $(kind+"-prev").disabled=true;$(kind+"-next").disabled=true;
   message(kind,"Loading…");
   try{
     const params=new URLSearchParams({page,size:25,...(kind==="stock"?{threshold:$("threshold").value}:{type:$("type").value,status:$("status").value})});
     const data=await json(base+(kind==="stock"?"/low-stock?":"/requests?")+params);
     if(!Array.isArray(data.items))throw Error("Unexpected server response.");
     const body=$(kind+"-rows");body.replaceChildren(...data.items.map(kind==="stock"?stockRow:requestRow));
     if(!data.items.length)emptyRow(body,5,kind==="stock"?"No products need a stock alert.":"No matching requests.");
     pager(kind,data);message(kind,"");
   }catch(e){$(kind+"-rows").replaceChildren();$(kind+"-page").textContent="";message(kind,e.message,"error");}
   finally{busy[kind]=false;button.disabled=false;}
 }
 ["stock","request"].forEach(kind=>{
   $(kind+"-filter").addEventListener("submit",e=>{e.preventDefault();if(e.currentTarget.reportValidity())void load(kind,0);});
   $(kind+"-prev").addEventListener("click",()=>void load(kind,pages[kind]-1));
   $(kind+"-next").addEventListener("click",()=>void load(kind,pages[kind]+1));
   void load(kind,0);
 });
})();
