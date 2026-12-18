"""A standalone HTML viewer of the Starved's published animations (geo, texture and clips embedded; three.js from a CDN).

    python scripts/starved/build_preview.py OUT.html

The ground scrolls under walking clips at the speed each stride was authored for, so a planted hand or foot that
slides shows at once. For review only: write it outside the mod folder.
"""
import base64
import json
import sys

import starved_motion as M
import starved_rig as rig

M.build()
geo = json.loads(rig.GEO.read_text())
anim = json.loads(M.OUT.read_text())
tex = base64.b64encode(rig.TEXTURE.read_bytes()).decode()
speeds = {f'animation.starved.{k}': v for k, v in M.SPEED.items()}
notes = {f'animation.starved.{k}': v for k, v in M.NOTES.items()}
impacts = {'animation.starved.attack': .30, 'animation.starved.attack_left': .30, 'animation.starved.bite': .30,
           'animation.starved.attack_biped': .34, 'animation.starved.charge_hit': .06}

HTML = r"""<!DOCTYPE html>
<html lang="pt-BR"><head><meta charset="utf-8"><title>Starved — animações</title>
<style>
html,body{margin:0;height:100%;background:#16181c;color:#dde;font:13px system-ui,sans-serif;overflow:hidden}
#ui{position:absolute;left:0;top:0;bottom:0;width:250px;background:#1e2126;border-right:1px solid #2c3036;display:flex;flex-direction:column}
#ui h1{font-size:15px;margin:12px 14px 4px}#ui .sub{margin:0 14px 10px;color:#8a909a;font-size:12px}
#list{flex:1;overflow:auto;padding:0 6px}
.grp{color:#7d8590;font-size:11px;text-transform:uppercase;letter-spacing:.06em;margin:10px 8px 4px}
.clip{padding:5px 8px;border-radius:5px;cursor:pointer;display:flex;justify-content:space-between}
.clip:hover{background:#2a2e35}.clip.on{background:#3b2326;color:#ffd7d7}
.clip small{color:#7d8590}
#bar{z-index:5;position:absolute;left:250px;right:0;bottom:0;padding:10px 16px;background:#1e2126cc;display:flex;gap:14px;align-items:center;flex-wrap:wrap}
button{background:#2b3038;color:#dde;border:1px solid #3a404a;border-radius:5px;padding:5px 10px;cursor:pointer}
button.on{background:#5a2a2e;border-color:#8a3a40}
#time{flex:1;min-width:200px}#note{z-index:5;position:absolute;left:266px;top:12px;right:16px;color:#c9ced6;font-size:14px;pointer-events:none}
#note b{color:#fff}#meta{color:#8a909a;font-size:12px;margin-top:4px}
label{color:#aab}
</style></head><body>
<div id="ui"><h1>Starved</h1><div class="sub">Revisão das animações — clique num clipe</div><div id="list"></div></div>
<div id="note"></div>
<div id="bar">
 <button id="play">⏸ Pausar</button>
 <input id="time" type="range" min="0" max="1000" value="0">
 <span id="clock">0.00 s</span>
 <label>Velocidade <select id="rate"><option>0.25</option><option>0.5</option><option selected>1</option><option>1.5</option><option>2</option></select></label>
 <button id="ground" class="on">Chão em movimento</button>
 <button id="strain" class="on">Boca tentando fechar</button>
 <span>Câmera:</span><button data-v="side">Perfil</button><button data-v="q">3/4</button><button data-v="front">Frente</button><button data-v="back">Trás</button><button data-v="top">Cima</button>
</div>
<script type="importmap">{"imports":{"three":"https://unpkg.com/three@0.160.0/build/three.module.js","three/addons/":"https://unpkg.com/three@0.160.0/examples/jsm/"}}</script>
<script type="module">
import * as THREE from 'three';
import {OrbitControls} from 'three/addons/controls/OrbitControls.js';
const GEO=__GEO__, ANIM=__ANIM__, SPEED=__SPEED__, NOTES=__NOTES__, IMPACT=__IMPACT__;
const TEX='data:image/png;base64,__TEX__';
const G=GEO['minecraft:geometry'][0], TW=G.description.texture_width, TH=G.description.texture_height;
const S=1/16;
const renderer=new THREE.WebGLRenderer({antialias:true});renderer.setPixelRatio(devicePixelRatio);
document.body.appendChild(renderer.domElement);renderer.domElement.style.cssText='position:absolute;left:250px;top:0';
const scene=new THREE.Scene();scene.background=new THREE.Color(0x5f6872);
scene.add(new THREE.HemisphereLight(0xffffff,0x444455,1.6));const sun=new THREE.DirectionalLight(0xffffff,1.6);sun.position.set(3,6,-4);scene.add(sun);
const cam=new THREE.PerspectiveCamera(35,1,.05,200);const ctl=new OrbitControls(cam,renderer.domElement);ctl.target.set(0,1,.4);
function view(v){const d=7.5,t=ctl.target;const p={side:[d,1.2,.4],q:[d*.7,1.8,-d*.7],front:[0,1.2,-d],back:[0,1.6,d],top:[.01,d*1.2,.4]}[v];cam.position.set(p[0],p[1],p[2]);ctl.update();}
view('q');
// Ground: a scrolling grid of tiles.
const grid=new THREE.Group();scene.add(grid);
const tileMat=[new THREE.MeshLambertMaterial({color:0x4b535c}),new THREE.MeshLambertMaterial({color:0x545d67})];
for(let i=-12;i<12;i++)for(let j=-12;j<12;j++){const m=new THREE.Mesh(new THREE.PlaneGeometry(.5,.5),tileMat[(i+j+1000)&1]);m.rotation.x=-Math.PI/2;m.position.set(i*.5+.25,0,j*.5+.25);grid.add(m);}
const tex=new THREE.TextureLoader().load(TEX);tex.magFilter=tex.minFilter=THREE.NearestFilter;tex.colorSpace=THREE.SRGBColorSpace;
const mat=new THREE.MeshLambertMaterial({map:tex,alphaTest:.1,side:THREE.DoubleSide,transparent:false});
const D=Math.PI/180;
function euler(r){return new THREE.Euler(-r[0]*D,-r[1]*D,r[2]*D,'ZYX');}
// corner index = x + 2y + 4z; faces as (tl,tr,br,bl), named in Blockbench space, uv read from the geo's mirrored name.
const FACE={north:[3,2,0,1],south:[6,7,5,4],east:[2,6,4,0],west:[7,3,1,5],up:[7,6,2,3],down:[1,0,4,5]};
const FROM={north:'north',south:'south',east:'west',west:'east',up:'up',down:'down'};
const bones={},rest={};
for(const b of G.bones){
  const g=new THREE.Group();g.name=b.name;const pv=new THREE.Vector3(-b.pivot[0],b.pivot[1],b.pivot[2]);
  g.userData={pivot:pv,rest:b.rotation||[0,0,0],parent:b.parent};bones[b.name]=g;
  for(const c of b.cubes||[]){
    const o=c.origin,s=c.size,inf=c.inflate||0;
    const lo=[-(o[0]+s[0])-inf,o[1]-inf,o[2]-inf],hi=[-o[0]+inf,o[1]+s[1]+inf,o[2]+s[2]+inf];
    const cs=[];for(let k=0;k<8;k++)cs.push(new THREE.Vector3(k&1?hi[0]:lo[0],k&2?hi[1]:lo[1],k&4?hi[2]:lo[2]));
    if(c.rotation){const cp=new THREE.Vector3(-(c.pivot||[0,0,0])[0],(c.pivot||[0,0,0])[1],(c.pivot||[0,0,0])[2]);const q=new THREE.Quaternion().setFromEuler(euler(c.rotation));for(const v of cs)v.sub(cp).applyQuaternion(q).add(cp);}
    const pos=[],uv=[];
    for(const [f,ids] of Object.entries(FACE)){const u=c.uv&&c.uv[FROM[f]];if(!u)continue;
      const [u0,v0]=u.uv,[us,vs]=u.uv_size;const t=[[u0,v0],[u0+us,v0],[u0+us,v0+vs],[u0,v0+vs]];
      for(const k of [0,1,2,0,2,3]){const v=cs[ids[k]];pos.push(v.x-pv.x,v.y-pv.y,v.z-pv.z);uv.push(t[k][0]/TW,1-t[k][1]/TH);}}
    const geo=new THREE.BufferGeometry();geo.setAttribute('position',new THREE.Float32BufferAttribute(pos,3));geo.setAttribute('uv',new THREE.Float32BufferAttribute(uv,2));geo.computeVertexNormals();
    g.add(new THREE.Mesh(geo,mat));
  }
}
const root=new THREE.Group();root.scale.setScalar(S);scene.add(root);
for(const b of G.bones){const g=bones[b.name],p=g.userData.parent;const pp=p?bones[p].userData.pivot:new THREE.Vector3();g.position.copy(g.userData.pivot).sub(pp);(p?bones[p]:root).add(g);}
// Sampling, as GeckoLib does it: linear between keys.
function track(v){if(Array.isArray(v))return [[0,v]];return Object.entries(v).map(([t,x])=>[+t,Array.isArray(x)?x:(x.post||x.pre)]).sort((a,b)=>a[0]-b[0]);}
const CL={};for(const [n,a] of Object.entries(ANIM.animations)){const bs={};for(const [b,ch] of Object.entries(a.bones)){bs[b]={};for(const [c,v] of Object.entries(ch))bs[b][c]=track(v);}CL[n]={len:a.animation_length,loop:a.loop===true,bones:bs};}
function at(k,t){if(k.length==1||t<=k[0][0])return k[0][1];for(let i=1;i<k.length;i++)if(t<=k[i][0]){const [t0,a]=k[i-1],[t1,b]=k[i],u=(t-t0)/(t1-t0);return a.map((x,j)=>x+(b[j]-x)*u);}return k[k.length-1][1];}
function pose(clip,t){for(const [n,g] of Object.entries(bones)){const tr=clip.bones[n],r=g.userData.rest;let rot=[0,0,0],p=[0,0,0];if(tr){if(tr.rotation)rot=at(tr.rotation,t);if(tr.position)p=at(tr.position,t);}
  const e=euler([r[0]+rot[0],r[1]+rot[1],r[2]+rot[2]]);g.rotation.copy(e);const pp=g.userData.parent?bones[g.userData.parent].userData.pivot:new THREE.Vector3();g.position.set(g.userData.pivot.x-pp.x-p[0],g.userData.pivot.y-pp.y+p[1],g.userData.pivot.z-pp.z+p[2]);}}
// UI.
const GROUPS=[['Parado',['idle','idle_twitch','idle_sniff','idle_hungry']],['Em pé (bípede)',['idle_biped','idle_biped_watch','walk_biped']],['Locomoção',['walk','run','charge_windup','charge']],['Transições',['rise','drop','rise_walk','drop_walk']],['Ataques',['attack','attack_left','bite','attack_biped','charge_hit']],['Morte',['death']]];
const list=document.getElementById('list');let cur=null,time=0,playing=true,moving=true,scroll=0;
for(const [g,names] of GROUPS){const h=document.createElement('div');h.className='grp';h.textContent=g;list.appendChild(h);
  for(const n of names){const k='animation.starved.'+n;if(!CL[k])continue;const d=document.createElement('div');d.className='clip';d.innerHTML=n+' <small>'+CL[k].len.toFixed(2)+' s</small>';d.onclick=()=>select(k,d);list.appendChild(d);if(!cur)select(k,d);}}
function select(k,el){cur=k;time=0;document.querySelectorAll('.clip').forEach(e=>e.classList.remove('on'));el.classList.add('on');
  const c=CL[k];let meta=(c.loop?'loop':'uma vez')+' · '+c.len.toFixed(2)+' s';if(SPEED[k])meta+=' · passada autorada a '+(SPEED[k]/16).toFixed(2)+' blocos/s';if(IMPACT[k]!=null)meta+=' · impacto (dano) em '+IMPACT[k].toFixed(2)+' s';
  document.getElementById('note').innerHTML='<b>'+k.replace('animation.starved.','')+'</b> — '+(NOTES[k]||'')+'<div id="meta">'+meta+'</div>';}
const btn=document.getElementById('play');btn.onclick=()=>{playing=!playing;btn.textContent=playing?'⏸ Pausar':'▶ Tocar';};
let strainOn=true,strainT=-1.5,strainLen=1.1,strainDepth=9;const sb=document.getElementById('strain');sb.onclick=()=>{strainOn=!strainOn;sb.classList.toggle('on',strainOn);};
// Same as StarvedMotion.jawStrain: a slow effort, a trembling hold short of shut, then it falls open again.
function sm(u){u=Math.min(1,Math.max(0,u));return u*u*(3-2*u);}
function strain(){if(!strainOn||strainT<0)return 0;const u=Math.min(1,strainT/strainLen);const e=u<.45?sm(u/.45):u<.8?1:1-sm((u-.8)/.2)*1.2;const sh=(u>.3&&u<.82)?Math.sin(strainT*20*2.6)*.18:0;return -strainDepth*(e+sh);}
const gb=document.getElementById('ground');gb.onclick=()=>{moving=!moving;gb.classList.toggle('on',moving);};
document.querySelectorAll('[data-v]').forEach(b=>b.onclick=()=>view(b.dataset.v));
const slider=document.getElementById('time'),clock=document.getElementById('clock'),rateSel=document.getElementById('rate');
slider.oninput=()=>{playing=false;btn.textContent='▶ Tocar';time=slider.value/1000*CL[cur].len;};
window.addEventListener('keydown',e=>{if(e.code==='Space'){btn.onclick();e.preventDefault();}});
function resize(){const w=innerWidth-250,h=innerHeight;renderer.setSize(w,h);cam.aspect=w/h;cam.updateProjectionMatrix();}addEventListener('resize',resize);resize();
let last=performance.now(),hold=0;
function frame(now){const dt=Math.min(.05,(now-last)/1000)*(+rateSel.value);last=now;const c=CL[cur];
  if(playing){if(c.loop)time=(time+dt)%c.len;else{if(time>=c.len){hold+=dt;if(hold>.8){time=0;hold=0;}}else time=Math.min(c.len,time+dt);}
    if(moving&&SPEED[cur])scroll=(scroll+dt*SPEED[cur]/16)%1;}
  if(!(moving&&SPEED[cur]))scroll=0;
  grid.position.z=scroll;
  if(playing){strainT+=dt;if(strainT>strainLen){strainT=-(2.5+Math.random()*5.5);strainLen=.8+Math.random()*.7;strainDepth=7+Math.random()*4;}}
  const calm=!/attack|bite|charge|death/.test(cur);
  pose(c,time);
  if(calm){const j=bones['jaw'];const tr=c.bones['jaw'];const r=tr&&tr.rotation?at(tr.rotation,time):[0,0,0];const x=Math.max(-44,r[0]+strain());j.rotation.copy(euler([j.userData.rest[0]+x,j.userData.rest[1]+r[1],j.userData.rest[2]+r[2]]));}slider.value=Math.round(time/c.len*1000);clock.textContent=time.toFixed(2)+' s';
  ctl.update();renderer.render(scene,cam);requestAnimationFrame(frame);}
requestAnimationFrame(frame);
</script></body></html>"""

out = HTML.replace('__GEO__', json.dumps(geo)).replace('__ANIM__', json.dumps(anim)).replace('__SPEED__', json.dumps(speeds)) \
    .replace('__NOTES__', json.dumps(notes, ensure_ascii=False)).replace('__IMPACT__', json.dumps(impacts)).replace('__TEX__', tex)
open(sys.argv[1], 'w', encoding='utf-8').write(out)
print('wrote', sys.argv[1], len(out))
