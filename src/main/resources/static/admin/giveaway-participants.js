"use strict";
(() => {
  const $=id=>document.getElementById(id), id=Number(new URLSearchParams(location.search).get("id"));
  const api="/api/admin/giveaway-entries/"+id, igApi="/api/admin/giveaway-instagram/"+id;
  let page=0,pages=0,busy=false,drawAllowed=false;
  const date=new Intl.DateTimeFormat("en-IN",{dateStyle:"medium",timeStyle:"short",timeZone:"Asia/Kolkata"});
  function message(text){$("message").textContent=text;}
  function setBusy(value){
    busy=value;$("refresh").disabled=value;$("previous").disabled=value||page===0;
    $("next").disabled=value||page+1>=pages;$("draw").disabled=value||!drawAllowed;
  }
  async function request(url,options={}){
    const r=await fetch(url,{...options,credentials:"same-origin",cache:"no-store",headers:{Accept:"application/json",...options.headers}});
    if(r.status===401||(r.redirected&&new URL(r.url).pathname==="/login")){location.assign("/admin/giveaway-participants.html?id="+id);throw Error("Please sign in.");}
    if(r.status===409)throw Error("Request not allowed. Check campaign status, existing links or eligible participants.");
    if(!r.ok)throw Error("Request failed ("+r.status+"). Check connection or admin access.");
    return r.json();
  }
  function showWinner(w){
    $("winner").hidden=!w;
    if(!w)return;
    $("winner-name").textContent="Name: "+w.fullName;
    $("winner-email").textContent="Email: "+w.email;
    $("winner-code").textContent="Entry reference: "+w.entryCode;
    $("winner-instagram").textContent=w.instagramUserId?"Instagram: "+(w.instagramUsername?"@"+w.instagramUsername+" · ":"")+w.instagramUserId+" · Comment ID: "+(w.commentId||"test"):"Legacy winner (no linked Instagram account)";
    $("winner-count").textContent="Drawn from "+w.eligibleCount+" eligible entries · "+date.format(new Date(w.drawnAt));
    const subject="Congratulations! You won the Sailaja Mobiles giveaway";
    const body="Hello "+w.fullName+",\n\nCongratulations! You have been selected as the winner of our giveaway.\n\nPlease reply with your delivery address so we can arrange delivery. We will never ask for a payment.\n\nYour winning entry reference: "+w.entryCode+"\n\nSailaja Mobiles, Kodad";
    $("email-winner").href="mailto:"+encodeURIComponent(w.email)+"?subject="+encodeURIComponent(subject)+"&body="+encodeURIComponent(body);
  }
  function showCampaign(info){
    $("title").textContent=info.campaign.title;
    $("dates").textContent=info.campaign.startDate+" – "+info.campaign.endDate+" (India time)";
    $("total").textContent=String(info.totalEntries);
    $("verification-counts").textContent="Verified: "+info.verifiedEntries+" · Pending: "+info.pendingEntries+" · Instagram linked: "+info.linkedEntries+" · Eligible: "+info.eligibleEntries;
    drawAllowed=info.drawAllowed===true;
    $("draw-state").textContent=info.winner?"The winner has already been selected. Repeat draws are disabled.":
      drawAllowed?"Entries are closed. You can now select one random winner from verified and Instagram-linked entrants.":
      "Draw is available only after the last participation date, with at least one eligible entrant.";
    showWinner(info.winner);
  }
  function showInstagram(info){
    $("ig-status").textContent=info.binding?"Linked · "+info.binding.mode+" · Reel "+info.binding.mediaId:
      info.localTest?"Local test mode. Link a fresh test campaign.":info.liveEnabled?"Link the numeric media ID of the exact official Reel.":"Instagram integration is disabled.";
    $("ig-bind").hidden=!!info.binding||(!info.localTest&&!info.liveEnabled);
    $("reel-id").required=!info.localTest;
    const label=$("ig-bind").querySelector("label");
    label.hidden=info.localTest;$("reel-id").hidden=info.localTest;
    $("ig-test").hidden=!(info.localTest&&info.binding?.mode==="TEST");
    $("ig-queue").textContent=info.delivery.map(x=>x.status+": "+x.count).join(" · ");
  }
  async function adminPost(url,body){
    const csrf=await request("/api/admin/csrf");
    if(!csrf||csrf.headerName!=="X-CSRF-TOKEN"||!csrf.token)throw Error("Security token unavailable.");
    return request(url,{method:"POST",headers:{[csrf.headerName]:csrf.token,"Content-Type":"application/json"},body:JSON.stringify(body)});
  }
  for(const formId of ["ig-bind","ig-test"]){
    $(formId).addEventListener("submit",async event=>{
      event.preventDefault();if(busy)return;
      setBusy(true);
      try{
        if(formId==="ig-bind"){
          showInstagram(await adminPost(igApi+"/bind",{mediaId:$("reel-id").value.trim()}));
          message("Campaign linked.");
        }else{
          const data=await adminPost(igApi+"/test-invite",{accountId:$("test-account").value.trim()});
          const url=new URL(data.url);
          if(url.origin!==location.origin||url.pathname!=="/giveaway.html")throw Error("Invalid local invitation");
          $("test-link").href=url.href;$("test-link-wrap").hidden=false;
          message("Personal test link ready. Reuse the same account ID to test duplicate prevention.");
          showInstagram(await request(igApi));
        }
      }catch(e){message(e.message);}
      finally{setBusy(false);}
    });
  }
  async function load(requested=page){
    if(busy)return;
    if(!Number.isSafeInteger(id)||id<1||id>2147483647){message("Invalid giveaway.");return;}
    setBusy(true);
    try{
      const [info,data,ig]=await Promise.all([request(api),request(api+"/participants?page="+requested+"&size=25"),request(igApi)]);
      showInstagram(ig);showCampaign(info);page=data.page;pages=data.totalPages;
      $("entries").replaceChildren(...data.items.map(entry=>{
        const row=document.createElement("tr");
        for(const value of [entry.fullName,entry.email,entry.entryCode,date.format(new Date(entry.registeredAt)),entry.verified?"Verified":"Pending",entry.instagramUserId?(entry.instagramUsername?"@"+entry.instagramUsername+" · ":"")+entry.instagramUserId:"Not linked (legacy)",entry.verified&&entry.instagramUserId?"Yes":"No"]){
          const td=document.createElement("td");td.textContent=value;row.append(td);
        }
        return row;
      }));
      $("page-info").textContent=data.totalElements?"Page "+(page+1)+" of "+pages+" · "+data.totalElements+" entries":"No participants yet.";
      const url=new URL("/giveaway.html",location.origin);url.searchParams.set("id",String(id));
      $("public-link").href=url.href;$("public-link").textContent=url.href;$("copy").disabled=false;
      message("");
    }catch(e){drawAllowed=false;$("entries").replaceChildren();message(e.message);}
    finally{setBusy(false);}
  }
  $("draw").addEventListener("click",async()=>{
    if(busy||!drawAllowed||!confirm("Select ONE random winner? The choice is permanent."))return;
    setBusy(true);
    try{
      const csrf=await request("/api/admin/csrf");
      if(!csrf||csrf.headerName!=="X-CSRF-TOKEN"||!csrf.token)throw Error("Security token unavailable.");
      const w=await request(api+"/draw",{method:"POST",headers:{[csrf.headerName]:csrf.token}});
      drawAllowed=false;showWinner(w);$("draw-state").textContent="Winner selected. Send the email manually.";
      message("Winner saved. The draw cannot be repeated.");
    }catch(e){message(e.message);}
    finally{setBusy(false);}
  });
  $("previous").onclick=()=>void load(page-1);
  $("next").onclick=()=>void load(page+1);
  $("refresh").onclick=()=>void load(page);
  $("copy").onclick=async()=>{try{await navigator.clipboard.writeText($("public-link").href);message("Link copied.");}catch(_){message("Select the link and copy it manually.");}};
  void load(0);
})();
