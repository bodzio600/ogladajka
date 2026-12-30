(function(){
 if(window.ogladajka)return;
 function last(path){return path.replace(/\/$/,'').split('/').pop()}
 // Many hosts wrap the player in a frame, often on a changing domain; only the video id stays the same.
 function unwrap(){
   if(location.hostname==='bysezoxexe.com')return false; // its player stays empty outside the frame
   var frame=Array.from(document.querySelectorAll('iframe[src]')).find(function(f){
     var u=new URL(f.src,location.href);
     return u.protocol==='https:'&&last(location.pathname).length>5&&last(u.pathname)===last(location.pathname)&&u.href!==location.href;
   });
   if(frame)location.replace(frame.src);
   return !!frame;
 }
 if(unwrap())return;
 var resumeIndex=0;
 function target(){
   return Array.from(document.querySelectorAll('video,iframe')).filter(function(el){
     var r=el.getBoundingClientRect();
     return r.width>=180&&r.height>=100&&(el.tagName==='VIDEO'||r.width>innerWidth*.55&&r.height>innerHeight*.35||/play|embed|video|stream/i.test(el.title+' '+el.src));
   }).sort(function(a,b){return b.clientWidth*b.clientHeight-a.clientWidth*a.clientHeight})[0];
 }
 function expand(v){
   if(!document.fullscreenElement&&v.requestFullscreen)v.requestFullscreen().catch(function(){});
 }
 // Some hosts answer 200 for deleted files and only say so in the text.
 function deleted(d){
   return d.readyState==='complete'&&!!d.body&&/no such file|file (not found|was deleted|is no longer available|has been (deleted|removed))|video (not found|is no longer available|has been (deleted|removed))/i.test(d.body.innerText);
 }
 window.ogladajka=function(action,arg){
   var v=target();
   if(!v){
     if(deleted(document))return 'gone';
     if(document.body&&/ad ?blocker was detected/i.test(document.body.innerText))return 'adblock';
     // Savefiles shows only a start button first; the player comes after it is pressed.
     var begin=document.querySelector('#vid_play');
     if(begin&&!begin.dataset.pressed){begin.dataset.pressed=1;begin.click()}
     return 'missing';
   }
   if(v.tagName==='VIDEO'&&v.readyState===0&&deleted(document))return 'gone';
   if(v.tagName==='IFRAME'&&v.contentDocument&&!v.contentDocument.querySelector('video')&&deleted(v.contentDocument))return 'gone';
   var resumePrompt=!!document.body&&document.body.innerText.includes('Resume playing?');
   var auto=action==='start';
   if(auto){
     var inner=v.tagName==='IFRAME'&&v.contentDocument&&v.contentDocument.querySelector('video');
     if(!resumePrompt&&(inner||v).paused===false)return 'playing';
     action='toggle';
   }
   if(action==='seekTo'){
     if(v.tagName==='IFRAME')v=v.contentDocument&&v.contentDocument.querySelector('video');
     if(v&&v.duration>arg)v.currentTime=arg;
     return 'seek';
   }
   if(v.tagName==='IFRAME'&&v.contentDocument&&(action==='info'||action==='seekLeft'||action==='seekRight')){
     var nested=v.contentDocument.querySelector('video');
     if(nested&&nested.duration>0)v=nested;
   }
   if(v.tagName==='IFRAME'&&unwrap())return 'missing';
   if(action==='info'){
    // Vidara covers the film with a feedback window the remote cannot reach.
    if(/Noticed some buffering/.test(document.body&&document.body.innerText)){
      var no=Array.from(document.querySelectorAll('button')).find(function(b){return b.innerText.trim()==='Not now'});
      if(no)no.click();
    }
    return [v.tagName,v.readyState,v.paused,Math.floor(v.currentTime),!!document.fullscreenElement,v.error?v.error.code:(v.contentDocument||document).querySelector('.jw-state-error,.vjs-error')?-1:null,Math.floor(v.duration),resumePrompt];
   }
   if(resumePrompt){
     var resume=Array.from(document.querySelectorAll('button,a,div,span')).filter(function(el){
       return el.offsetWidth&&/^(Yes, please|No, thanks)$/i.test(el.innerText.trim());
     });
     if(resume.length){
       if(action==='seekLeft'||action==='seekRight'){
         resume.forEach(function(el){el.style.outline='none'});
         resumeIndex=action==='seekLeft'?0:resume.length-1;
         resume[resumeIndex].style.outline='3px solid #ffa45c';
         return 'choice';
       }
       if(action==='toggle'){
         if(auto)resumeIndex=arg?0:resume.length-1;
         resume[resumeIndex].click();
         return resumeIndex?'restart':'button';
       }
     }
   }
   if(action==='full'){expand(v);return 'full'}
   if(action==='seekLeft'||action==='seekRight'){
     if(v.tagName==='IFRAME'){v.focus();return 'frameKey'}
     if(!Number.isFinite(v.duration)||v.duration<=0)return 'wait';
     v.currentTime=Math.max(0,Math.min(v.duration,v.currentTime+(action==='seekLeft'?-1:1)*(arg>1?arg:10)));
     return 'seek';
   }
   var overlay=document.querySelector('.play-overlay');
   if(v.tagName==='IFRAME'){
     var parent=v.parentElement;
     while(parent&&parent!==document.documentElement){
       parent.style.setProperty('transform','none','important');
       parent.style.setProperty('overflow','visible','important');
       parent.style.setProperty('contain','none','important');
       parent.style.setProperty('filter','none','important');
       parent=parent.parentElement;
     }
     v.style.cssText='position:fixed!important;inset:0!important;width:100vw!important;height:100vh!important;max-width:none!important;max-height:none!important;z-index:2147483647!important;border:0;background:black';
     v.focus();
   }
   if(v.tagName==='IFRAME'||((overlay&&overlay.offsetWidth||document.querySelector('.plyr__control--overlaid,.vjs-big-play-button,.jw-icon-display,button[aria-label="Play"]'))&&v.paused&&!(v.played&&v.played.length)&&!document.fullscreenElement)){
     v.scrollIntoView({block:'center',behavior:'instant'});
     var r=v.getBoundingClientRect(),x=r.left+r.width/2,y=r.top+r.height/2;
     var hit=document.elementFromPoint(x,y);
     if(hit&&hit.tagName==='A'){
       var start=document.querySelector('button.vjs-big-play-button');
       if(start&&start.offsetWidth&&hit.getBoundingClientRect().width>=r.width*.8){
         return [x/innerWidth,y/innerHeight];
       }
     }
     var voe=hit&&hit.matches('img.icon')&&hit.closest('a')===null;
     if(!hit||!(voe||hit===v||overlay&&overlay.contains(hit)||hit.closest('.plyr__control--overlaid,.vjs-big-play-button,.jw-icon-display,.jw-display-icon-container,button[aria-label="Play"]')))return 'blocked';
     return [x/innerWidth,y/innerHeight];
   }
   if(!v.paused){v.pause();return 'pause'}
   if(!v.currentSrc&&!v.src){
      var button=document.querySelector('.vjs-big-play-button,.jw-icon-display,.plyr__control--overlaid,button[aria-label="Play"],.fp-play');
      if(button){button.click();return 'button'}
      return 'missing';
   }
   expand(v);
   v.play().catch(function(){});
   return 'play';
 };
 document.addEventListener('playing',function(e){if(e.target===target())expand(e.target)},true);
})()
