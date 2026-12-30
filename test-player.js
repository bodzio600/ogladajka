const innerWidth=800,innerHeight=450
const location={hostname:'streamtape.com',pathname:'/e/abcdef123',href:'https://streamtape.com/e/abcdef123',replace(u){this.moved=u}}
const assert=require('node:assert/strict')
const window={}
let video={tagName:'VIDEO',paused:true,currentSrc:'test',duration:30,currentTime:5,
  getBoundingClientRect:()=>({width:600,height:360}),pause(){this.paused=true},
  play(){this.paused=false;return Promise.resolve()},
  requestFullscreen(){document.fullscreenElement=this;return Promise.resolve()}}
const document={querySelectorAll:s=>s!=='iframe[src]'&&video?[video]:[],querySelector:()=>null,addEventListener(){}}
eval(require('node:fs').readFileSync('assets/player.js','utf8'))
const key=window.ogladajka
assert.equal(key('toggle'),'play')
assert.equal(document.fullscreenElement,video)
assert.equal(key('toggle'),'pause')
key('seekLeft')
assert.equal(video.currentTime,0)
key('seekRight')
assert.equal(video.currentTime,10)
key('seekRight',15)
assert.equal(video.currentTime,25)
key('seekLeft',15)
assert.equal(video.currentTime,10)
// Paused mid-film with the big play button hidden: OK must resume, not tap the picture.
document.fullscreenElement=null
document.querySelector=s=>s.includes('.vjs-big-play-button')?{}:null
video.paused=true;video.played={length:1}
assert.equal(key('toggle'),'play')
assert.equal(video.paused,false)
document.querySelector=()=>null
video=null
document.readyState='complete'
document.body={innerText:'No such file=abc'}
assert.equal(key('info'),'gone')
document.body.innerText='Loading'
assert.equal(key('toggle'),'missing')
// Lulustream says it inside its own frame.
const page={readyState:'complete',body:{innerText:'File is no longer available as it expired or has been deleted.'},querySelector:()=>null}
video={tagName:'IFRAME',title:'',src:'',contentDocument:page,getBoundingClientRect:()=>({width:640,height:360})}
assert.equal(key('info'),'gone')
page.body.innerText='Loading'
assert.notEqual(key('info'),'gone')
video={tagName:'VIDEO',paused:true,currentTime:8.6,duration:3115.2,getBoundingClientRect:()=>({width:640,height:360})}
assert.equal(key('info')[3],8)
assert.equal(key('info')[6],3115)
assert.equal(key('info')[5],null)
document.querySelector=s=>s.includes('.jw-state-error')?{}:null
assert.equal(key('info')[5],-1)
document.querySelector=()=>null
location.hostname='my3cloud.com'
document.body={innerText:'Resume playing?'}
let picked
const options=['Yes, please','No, thanks'].map(innerText=>({innerText,offsetWidth:100,style:{},click(){picked=innerText}}))
document.querySelectorAll=s=>s==='video,iframe'?[video]:options
key('seekRight')
key('toggle')
assert.equal(picked,'No, thanks')
key('seekLeft')
key('toggle')
assert.equal(picked,'Yes, please')
video.paused=false // the host reports playing while its resume prompt waits
assert.equal(key('start',true),'button')
assert.equal(picked,'Yes, please')
assert.equal(key('start',false),'restart')
assert.equal(picked,'No, thanks')
document.body.innerText=''
video.paused=false
assert.equal(key('start',true),'playing')
assert.equal(video.paused,false)
key('seekTo',600)
assert.equal(video.currentTime,600)
video.duration=NaN
assert.equal(key('seekRight'),'wait')
video.tagName='IFRAME'
video.focus=()=>{video.focused=true}
assert.equal(key('seekRight'),'frameKey')
assert.ok(video.focused)
video.contentDocument={querySelector:s=>s.includes('.jw-state-error')?{}:null}
assert.equal(key('info')[5],-1)
const nested={tagName:'VIDEO',duration:90,currentTime:82}
video.contentDocument={querySelector:()=>nested}
key('seekRight')
assert.equal(key('info')[3],90)
key('seekLeft')
assert.equal(key('info')[3],80)
let declined=0
document.body.innerText='Noticed some buffering'
document.querySelectorAll=s=>s==='video,iframe'?[video]:[{innerText:'Send feedback',click(){assert.fail()}},{innerText:'Not now',click(){declined++}}]
key('info')
assert.equal(declined,1)
// A frame with the same video id is the real player, whatever its domain; other frames stay.
const run=()=>{delete window.ogladajka;delete location.moved;eval(require('node:fs').readFileSync('assets/player.js','utf8'))}
document.querySelectorAll=()=>[{src:'https://ads.example/e/zzzzzz'},{src:'https://nowa.example/e/abcdef123'}]
run();assert.equal(location.moved,'https://nowa.example/e/abcdef123')
location.hostname='bysezoxexe.com';run();assert.equal(location.moved,undefined)
