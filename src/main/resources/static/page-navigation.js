"use strict";
(()=>{const $=id=>document.getElementById(id);function count(){let n=0;try{const a=JSON.parse(localStorage.getItem('sailaja-wishlist-v1')||'[]');if(Array.isArray(a))n=a.length;}catch(e){}document.querySelectorAll('[data-saved-count]').forEach(x=>x.textContent=n);}count();window.addEventListener('storage',count);window.addEventListener('pageshow',count);
const menu=$('menu-toggle'),nav=$('main-nav');if(menu&&nav&&!$('product-list')){menu.onclick=()=>{const open=nav.classList.toggle('open');menu.setAttribute('aria-expanded',String(open));};}
if(!$('product-list'))document.querySelectorAll('[data-enquiry]').forEach(a=>{a.href='https://wa.me/919393089898?text='+encodeURIComponent('Hello Sailaja Mobiles! I would like to enquire about '+a.dataset.enquiry+'. Please confirm price and availability.');a.target='_blank';a.rel='noopener noreferrer';});
window.SailajaStorefront?.config().then(c=>{document.querySelectorAll('a[href="/giveaways.html"]').forEach(a=>a.hidden=!c.giveawaysEnabled);if($('giveaway-disabled'))$('giveaway-disabled').hidden=!!c.giveawaysEnabled;}).catch(()=>{if($('giveaway-disabled')){$('giveaway-disabled').hidden=false;$('giveaway-disabled').textContent='Giveaway availability could not be checked.';}});
})();
// Warm public navigation documents on user intent. Normal navigation remains the fallback.
(()=> {
 const warmed=new Set();
 function warm(event){
  const a=event.target.closest?.('a[href]');
  if(!a || a.target || a.hasAttribute('download') || a.hasAttribute('data-enquiry')) return;
  const u=new URL(a.href,location.href);
  if(u.origin!==location.origin || !/^\/(?:index|products|contact|finance|offers|reviews|policies|services|saved-items|customer-tools|giveaways)\.html$/.test(u.pathname) || warmed.has(u.href)) return;
  warmed.add(u.href);
  const link=document.createElement('link');link.rel='prefetch';link.href=u.href;document.head.append(link);
 }
 document.addEventListener('pointerover',warm,{passive:true});
 document.addEventListener('focusin',warm);
})();
