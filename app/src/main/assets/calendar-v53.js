(function(g){
 const keys=['sabah','sabah_sonu','ogle','ikindi','aksam','yatsi','yatsi_sonu'];
 const fmt=new Intl.DateTimeFormat('en-CA',{timeZone:'Europe/Istanbul',year:'numeric',month:'2-digit',day:'2-digit'});
 function date(d=new Date()){const p=Object.fromEntries(fmt.formatToParts(d).map(x=>[x.type,x.value]));return p.year+'-'+p.month+'-'+p.day;}
 function validDate(s){return /^\d{4}-\d{2}-\d{2}$/.test(s)&&!Number.isNaN(Date.parse(s+'T00:00:00Z'))&&new Date(s+'T00:00:00Z').toISOString().slice(0,10)===s;}
 function add(s,n){if(!validDate(s))throw Error('Geçersiz tarih');const d=new Date(s+'T12:00:00Z');d.setUTCDate(d.getUTCDate()+n);return d.toISOString().slice(0,10);}
 function at(s,t){if(!validDate(s)||!/^([01]\d|2[0-3]):[0-5]\d$/.test(t))return NaN;return Date.parse(s+'T'+t+':00+03:00');}
 function normalize(rows){
  if(!Array.isArray(rows)||!rows.length||rows.length>10000)throw Error('Takvim boş veya çok büyük.');
  const seen=new Set();
  return rows.map((r,i)=>{
   const s=String(r?.date||'').trim();
   if(!validDate(s)||Number(s.slice(0,4))<2017||seen.has(s))throw Error('Geçersiz veya yinelenen tarih: '+(s||i+1));
   seen.add(s);let last=-Infinity;const o={date:s,day:new Date(s+'T12:00:00Z').toLocaleDateString('tr-TR',{weekday:'long',timeZone:'Europe/Istanbul'})};
   for(const k of keys){let t=String(r[k]||'').trim();if(/^\d:\d{2}$/.test(t))t='0'+t;const a=at(s,t);if(!Number.isFinite(a)||a<=last)throw Error(s+' '+k+': geçersiz saat veya sıra');last=a;o[k]=t;}
   return o;
  }).sort((a,b)=>a.date.localeCompare(b.date));
 }
 function merge(oldRows,newRows){const m=new Map(normalize(oldRows).map(x=>[x.date,x]));for(const r of normalize(newRows))m.set(r.date,r);return normalize([...m.values()]);}
 const api={keys,date,validDate,add,at,normalize,merge};
 if(typeof module!=='undefined')module.exports=api;else g.CalendarV53=api;
})(typeof globalThis!=='undefined'?globalThis:this);
