"use strict";
(() => {
    const $=id=>document.getElementById(id);
    let token=new URLSearchParams(location.hash.slice(1)).get("token")||"";
    // Keep token only in this page's memory; do not send it until an explicit click.
    history.replaceState(null,"",location.pathname);
    const button=$("verify"), message=$("status");
    if(!/^[A-Za-z0-9_-]{43}$/.test(token)){
        message.textContent="This link is invalid. Open the most recent verification email.";
        return;
    }
    button.disabled=false;
    button.addEventListener("click",async()=>{
        button.disabled=true;button.textContent="Verifying…";
        try{
            const r=await fetch("/api/giveaway-entries/verify",{
                method:"POST",credentials:"omit",cache:"no-store",
                headers:{"Content-Type":"application/json",Accept:"application/json"},
                body:JSON.stringify({token})
            });
            if(r.status===400||r.status===404||r.status===409){
                message.textContent="This link is expired, already used, invalid, or the giveaway has closed. If needed, return to the giveaway and request a new link.";
                token="";button.hidden=true;return;
            }
            if(!r.ok)throw Error();
            const data=await r.json();
            if(typeof data.entryCode!=="string")throw Error();
            token="";button.hidden=true;message.textContent="";
            $("receipt").textContent=data.entryCode;$("success").hidden=false;
        }catch(_){
            message.textContent="Could not confirm verification. Try again. If the link was already used, your entry may have been verified.";
        }finally{button.textContent="Verify email";button.disabled=!token;}
    });
})();
