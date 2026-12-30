(function(){
 if(document.querySelector('#challenge-running,#challenge-stage,#challenge-form,script[src*="/cdn-cgi/challenge-platform/"][src*="orchestrate"]') ||
    /Just a moment|Chwileczkę|Cierpliwości|Przeprowadzanie weryfikacji zabezpieczeń/i.test(document.title))return true;
 var seen={},items=[];
 if(/^\/(film|serial-online)\//.test(location.pathname)){
   var episodes=[],sources=[],series="";
   document.querySelectorAll('a[href]').forEach(function(a){
     if(!series&&a.origin===location.origin&&/^\/serial-online\/\d+\//.test(a.pathname))series=a.pathname;
     var m=a.textContent.match(/s(\d+)e(\d+)/i);
     if(m&&a.origin===location.origin&&a.pathname.startsWith('/serial-online/')&&!seen[a.pathname]){
       seen[a.pathname]=true;
       episodes.push([+m[1],a.textContent.trim(),a.pathname]);
     }
   });
   document.querySelectorAll('table tr').forEach(function(tr){
     var a=Array.from(tr.querySelectorAll('a[href]')).find(function(a){return a.protocol==='https:'&&a.origin!==location.origin});
     if(!a||seen[a.href])return;
     seen[a.href]=true;
     // Vidmoly and Savefiles do not play under the address given by the site; their player address works.
     var moly=a.hostname==='vidmoly.net'&&a.pathname.match(/^\/w\/(\w+)$/);
     sources.push([a.hostname,Array.from(tr.cells).slice(2,5).map(function(c){return c.textContent.trim()}).join('  ·  '),moly?'https://vidmoly.net/embed-'+moly[1]+'.html':a.hostname==='savefiles.com'?a.href.replace('/v/','/e/'):a.href]);
   });
   // The surest hosts first; ones not listed here still get their chance at the end.
   var hosts=['voe.sx','vidmoly.net','vidara.to','peeplayer.com','doodstream.com','bysezoxexe.com','lulustream.com','streamtape.com','vidoza.net','veev.to','savefiles.com','content.st'];
   function rank(s){var i=hosts.indexOf(s[0]);return i<0?hosts.length:i}
   sources.sort(function(a,b){return rank(a)-rank(b)});
   function text(sel){var el=document.querySelector(sel);return el?el.textContent.trim():''}
     var name=document.title.match(/^(.*?)\s*\((\d{4})\)\s+-\s/)||[];
   var art=document.querySelector('img[src*="/static/poster/"]');
   return {page:[name[1]||'',location.pathname,name[2]||''],poster:art?art.src:'',genre:text('[itemprop="genre"]'),series:series,episodes:episodes,sources:sources,description:text('p.description'),info:[text('[itemprop="genre"]'),text('[itemprop="ratingValue"]')].filter(function(x){return x&&x!=='0.00'}).join('  ·  ')};
 }
 document.querySelectorAll('a[href]').forEach(function(a){
   var ep=a.pathname.match(/^\/serial-online\/[^/]+\/\d+\/odcinek-([^/]+)/);
   if(a.origin!==location.origin || !ep&&!/^\/(?:film|serial-online\/\d+)\/[^/]+\/?$/.test(a.pathname)||seen[a.pathname])return;
   var img=a.querySelector('img'),title=a.title||(img&&img.alt)||a.innerText.trim().split('\n')[0];
   if(!title)return;
   seen[a.pathname]=true;
   var year=a.pathname.match(/-(\d{4})\/?$/)||a.textContent.trim().match(/\b((?:19|20)\d\d)$/);
   var meta=a.pathname.startsWith('/serial-online/')?'Serial':year?year[1]:'Film';
   if(ep)meta='Odc. '+ep[1];
   var views=a.textContent.match(/[\d ]+odsłon/),rating=a.textContent.match(/\b[1-5]\.\d\d\b/);
   var src=img&&(img.getAttribute('data-src')||img.currentSrc||img.src);
   items.push([title.replace(/&amp;/g,'&').slice(0,160),a.pathname,meta,src?new URL(src,location.href).href:'',views?views[0].trim():'',rating?rating[0]:'']);
 });
 var next=Array.from(document.links).find(function(a){return a.origin===location.origin&&a.pathname.startsWith('/seriale-online/')&&(/następna/i.test(a.textContent)||a.rel==="next")});
 if(next&&items.length)items[0][6]=next.pathname+next.search;
 if(!items.length&&!document.querySelector("h1,h2,h3"))return null;
 return items.slice(0,48);
})()
