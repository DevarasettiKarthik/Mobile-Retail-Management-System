"use strict";
window.SailajaStorefront = (() => {
 let pending;
 function config(){return pending || (pending=fetch('/api/storefront-config',{cache:'no-store'}).then(r=>{if(!r.ok)throw Error('Store configuration unavailable');return r.json();}).catch(e=>{pending=null;throw e;}));}
 return {config};
})();
