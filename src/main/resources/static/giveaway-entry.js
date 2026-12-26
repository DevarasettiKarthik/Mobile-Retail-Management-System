"use strict";
(() => {
 const $=id=>document.getElementById(id);
 const id=Number(new URLSearchParams(location.search).get("id"));
 const invitation=new URLSearchParams(location.hash.slice(1)).get("invite")||"";
 const hasInvite=/^[A-Za-z0-9_-]{43}$/.test(invitation);
 if(invitation)history.replaceState(null,"",location.pathname+location.search);
 const form=$("entry-form"), message=$("message"), submit=$("submit"), resend=$("resend"), feedback=$("entry-feedback");
 let active=false, sending=false;
 const date=v=>new Intl.DateTimeFormat("en-IN",{day:"numeric",month:"short",year:"numeric",timeZone:"UTC"}).format(new Date(v+"T00:00:00Z"));
 function status(text){message.textContent=text;}
 function showFeedback(text, type="error") {
   feedback.textContent=text;feedback.className="feedback-"+type;feedback.hidden=!text;
 }
 function busy(value){sending=value;submit.disabled=value||!active;resend.disabled=value||!active;}
 async function load(){
   if(!Number.isSafeInteger(id)||id<1||id>2147483647){status("This giveaway link is invalid.");return;}
   try{
     const r=await fetch("/api/giveaway-entries/campaign?id="+id,{cache:"no-store",headers:{Accept:"application/json"}});
     if(r.status===404){status("This giveaway is no longer available. Visit the store website for current giveaways.");return;}
     if(!r.ok)throw Error();
     const g=await r.json();
     $("campaign-title").textContent=g.title;
     $("prize").textContent="Prize: "+g.prize;
     $("dates").textContent=date(g.startDate)+" – "+date(g.endDate)+" (India time)";
     if(g.description){$("description").hidden=false;$("description").textContent=g.description;}
     if(g.rules){$("rules-section").hidden=false;$("rules").textContent=g.rules;}
     if(typeof g.imageUrl==="string"&&!g.imageUrl.includes("..")&&/^(?:\.\/|\/)?IMAGES\/[A-Za-z0-9][A-Za-z0-9._-]*\.(jpg|jpeg|png|webp)$/i.test(g.imageUrl)){
       const img=$("prize-image");img.src="/"+g.imageUrl.replace(/^(\.\/|\/)/,"");img.alt=g.title;img.hidden=false;img.onerror=()=>{img.hidden=true;};
     }
     if(g.open===true && hasInvite){
       // The private fragment is sent only in the same-origin HTTPS JSON body.
       // Never place a token or personal Instagram details in a public URL.
       status("Checking your personal Instagram invitation…");
       const accountResponse=await fetch("/api/giveaway-entries/invitation",{
         method:"POST",credentials:"omit",cache:"no-store",
         headers:{"Content-Type":"application/json",Accept:"application/json"},
         body:JSON.stringify({giveawayId:id,inviteToken:invitation})
       });
       if(accountResponse.status===403||accountResponse.status===404||accountResponse.status===400){
         status("This personal invitation is invalid or no longer available. Open the original link from your Instagram messages.");return;
       }
       if(accountResponse.status===409){status("Registration is closed.");return;}
       if(!accountResponse.ok)throw Error();
       const account=await accountResponse.json();
       if(typeof account.instagramUserId!=="string"||!/^\d{1,64}$/.test(account.instagramUserId))throw Error();
       $("instagram-account-id").value=account.instagramUserId;
       if(typeof account.instagramUsername==="string"&&/^[A-Za-z0-9._]{1,64}$/.test(account.instagramUsername)){
         $("instagram-username").value="@"+account.instagramUsername;
         $("instagram-username-row").hidden=false;
       }
       active=true;form.hidden=false;busy(false);status("");
     }else if(g.open===true){
       if(invitation){status("This personal invitation is invalid. Open the original link from Instagram messages.");}
       else{status("Registration is open. Follow the steps below to receive your personal link.");}
       $("instagram-instructions").hidden=false;
     }else if(g.state==="AWAITING_LINK"||g.state==="PAUSED"){
       status("Registration is temporarily unavailable. Please check the official Instagram announcement.");
     }else if(g.state==="COMPLETED"&&g.winningEntryCode){
       status("Giveaway completed. Winning entry reference: "+g.winningEntryCode);
     }else{
       status(g.state==="UPCOMING"?"Registration has not started yet.":"Registration is closed.");
     }
   }catch(_){status("Giveaway temporarily unavailable. Please try again later.");}
 }
 form.addEventListener("submit",async e=>{
   e.preventDefault();if(!active||sending||!form.reportValidity())return;
   busy(true);submit.textContent="Submitting…";showFeedback("");
   try{
     const r=await fetch("/api/giveaway-entries",{method:"POST",credentials:"omit",cache:"no-store",
       headers:{"Content-Type":"application/json",Accept:"application/json"},
       body:JSON.stringify({giveawayId:id,fullName:$("full-name").value,email:$("email").value,acceptedRules:$("accept-rules").checked,inviteToken:invitation})});
     if(r.status===409){
       const err=await r.json().catch(()=>({}));
       if(err.code==="GIVEAWAY_CLOSED"){active=false;showFeedback("Sorry, this giveaway is closed.");}
       else if(err.code==="ALREADY_REGISTERED"){resend.hidden=false;showFeedback("You are already registered! Only one entry per email and Instagram account is allowed. If your email is pending verification, use Resend verification email.");}
       else showFeedback("This email or Instagram account may already be registered, or entries may be closed.");
       return;
     }
     if(r.status===400){showFeedback("Check your name, email and acceptance of the rules.");return;}
     if(r.status===403){showFeedback("Invalid invitation. Reopen your personal Instagram link.");return;}
     if(!r.ok)throw Error();
     const result=await r.json();
     if(result.state!=="PENDING_VERIFICATION")throw Error();
     $("success").hidden=false;resend.hidden=false;showFeedback("Registration saved. Verify your email to become eligible.","success");
     $("success").scrollIntoView({behavior:"smooth",block:"nearest"});
   }catch(_){showFeedback("We could not confirm your submission. Check your connection and try again; duplicate entries are blocked.");}
   finally{busy(false);submit.textContent="Enter giveaway";}
 });
 resend.addEventListener("click",async()=>{
   if(!active||sending)return;
   const email=$("email");
   if(!email.reportValidity())return;
   busy(true);showFeedback("");resend.textContent="Requesting…";
   try {
     const r=await fetch("/api/giveaway-entries/resend",{method:"POST",credentials:"omit",cache:"no-store",
       headers:{"Content-Type":"application/json",Accept:"application/json"},
       body:JSON.stringify({giveawayId:id,email:email.value.trim(),inviteToken:invitation})});
     if(r.status===409){active=false;showFeedback("This giveaway is closed.");return;}
     if(r.status===400){showFeedback("Enter a valid email address.");return;}
     if(r.status===403){showFeedback("Invalid invitation. Reopen your personal Instagram link.");return;}
     if(!r.ok)throw Error();
     showFeedback("If this address has an unverified entry and the resend limit allows it, a new email will be queued. Wait five minutes between requests.","success");
   } catch(_){showFeedback("Could not request a new email. Please try again later.");}
   finally{busy(false);resend.textContent="Resend verification email";}
 });
 form.addEventListener("input",()=>{if(!sending&&active)showFeedback("");});
 void load();
})();
