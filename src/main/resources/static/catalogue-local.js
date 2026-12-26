"use strict";
window.SailajaCatalogue = (() => {
 let cache;
 const load = async () => {
  const config = await window.SailajaStorefront.config();
  if(config.catalogueSource === 'database') {
   const response = await fetch('/api/products', {cache:'no-store'});
   if(!response.ok) throw Error('Live catalogue unavailable');
   const rows = await response.json();
   if(!Array.isArray(rows)) throw Error('Invalid catalogue');
   return rows.filter(x => x.active === true);
  }
  if(config.catalogueSource !== 'json') throw Error('Invalid catalogue source');
  return cache || (cache = fetch('/data/products.json', {cache:'no-cache'}).then(r=>{if(!r.ok)throw Error('Catalogue file unavailable');return r.json();}).catch(e=>{cache=null;throw e;}));
 };
 const groups={charging:['CHARGER','CABLE'],earphones:['EARPHONE','EARBUDS','NECKBAND'],protection:['SCREEN_PROTECTOR','POUCH'],other:['ACCESSORY','POWER_BANK','MEMORY_CARD','SMARTWATCH'],sound:['SPEAKER','SOUNDBAR'],mobile:['MOBILE'],tv:['TELEVISION'],keypad:['KEYPAD'],audio:['SPEAKER','SOUNDBAR'],accessories:['ACCESSORY','CHARGER','CABLE','EARPHONE','EARBUDS','NECKBAND','SCREEN_PROTECTOR','POUCH','POWER_BANK','MEMORY_CARD','SMARTWATCH']};
 const norm=x=>String(x??'').toLowerCase();
 async function query(params={}) {
  const p=new URLSearchParams(params);let a=(await load()).filter(x=>x.active);
  for(const key of ['group','category']){const v=p.get(key);if(v&&v!=='all')a=a.filter(x=>(groups[v]||[v]).includes(x.category));}
  if(p.get('view')==='brands')return [...new Set(a.map(x=>x.brand))].sort((a,b)=>a.localeCompare(b));
  const brand=p.get('brand');if(brand&&brand!=='all')a=a.filter(x=>norm(x.brand)===norm(brand));
  const q=norm(p.get('q')).trim();if(q)a=a.filter(x=>q.split(/\s+/).every(t=>norm([x.productName,x.brand,x.specifications,x.productCode].join(' ')).includes(t)));
  if(p.get('maxPrice'))a=a.filter(x=>x.price<=Number(p.get('maxPrice')));
  if(p.get('kind')==='phone')a=a.filter(x=>x.category==='MOBILE');
  if(p.get('ids')){const ids=p.get('ids').split(',').map(Number);return a.filter(x=>ids.includes(x.productId));}
  if(p.get('sort')==='asc'||p.get('view')==='finder')a.sort((a,b)=>a.price-b.price);
  if(p.get('sort')==='desc')a.sort((a,b)=>b.price-a.price);
  if(p.get('sort')==='name')a.sort((a,b)=>a.productName.localeCompare(b.productName));
  if(p.get('kind'))return a.slice(0,50);
  const size=Math.max(1,Number(p.get('size'))||12),totalElements=a.length,totalPages=Math.ceil(totalElements/size),page=Math.max(0,Math.min(Number(p.get('page'))||0,Math.max(0,totalPages-1)));
  return {items:a.slice(page*size,(page+1)*size),page,size,totalElements,totalPages};
 }
 return {query};
})();
