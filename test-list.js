const assert = require('node:assert')
const rows = require('./assets/seed.json')
assert.equal(new Set(rows.map(r=>r[1])).size,48)
const location = {pathname:'/filmy-online/',origin:'https://zaluknij.cc'}
const links = rows.map(([title,pathname])=>({...location,textContent:title,title,pathname,querySelector:()=>null}))
const document = {links:[],querySelector:()=>null,querySelectorAll:()=>[links[0],{...links[0],pathname:'/'}, {...links[1],origin:'https://example.org'},...links]}
assert.deepStrictEqual(eval(require('node:fs').readFileSync('assets/list.js','utf8')).map(r=>r.slice(0,3)), rows)
document.title='Just a moment...'
assert.strictEqual(eval(require('node:fs').readFileSync('assets/list.js','utf8')), true)
document.title=''
document.querySelectorAll=()=>[links[0],{...links[0],title:'Kuchenne rewolucje',pathname:'/serial-online/779/kuchenne-rewolucje'}]
assert.deepStrictEqual(eval(require('node:fs').readFileSync('assets/list.js','utf8'))[1].slice(0,3),['Kuchenne rewolucje','/serial-online/779/kuchenne-rewolucje','Serial'])
document.querySelectorAll=()=>[{...links[0],pathname:'/serial-online/lekarz-z-prowincji/109674/odcinek-36',title:'Lekarz z prowincji'}]
const parse=()=>eval(require('node:fs').readFileSync('assets/list.js','utf8'))
assert.equal(parse()[0][2],'Odc. 36')
location.pathname='/serial-online/779/kuchenne-rewolucje'
document.querySelectorAll=s=>s==='a[href]'?[{...links[0],textContent:'[s33e14] Odcinek 14',pathname:'/serial-online/kuchenne-rewolucje/106010/odcinek-14'}]:[]
assert.equal(parse().episodes[0][0],33)
location.pathname='/film/test'
document.querySelectorAll=s=>s==='table tr'?['vidoza.net','vidmoly.net','bysezoxexe.com','vidara.to','voe.sx','streamtape.com','streamtape.com','lulustream.com','doodstream.com'].map((hostname,i)=>({cells:[],querySelectorAll:()=>[{hostname,href:'https://'+hostname+'/'+i,protocol:'https:'}]})):[]
assert.deepStrictEqual(parse().sources.map(s=>s[0]),['streamtape.com','lulustream.com','voe.sx','doodstream.com','vidara.to','bysezoxexe.com'])
