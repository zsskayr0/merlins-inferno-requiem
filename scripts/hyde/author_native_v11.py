"""Rebuild Hyde v11 with explicitly authored rotated cubes and alpha planes.

No mesh, conversion, rejected anatomy file or third-party part is read. Cube
decisions and pixel clusters are recorded below and exported as editable data.
Materials are preliminary UV study artwork, never final creature textures.
"""
from pathlib import Path
import copy, json, math, uuid, io, base64, hashlib
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from reference_renderer import matrix_rotation, transform

ROOT=Path(__file__).resolve().parents[2]
OUT=ROOT/'docs/hyde/model/03b/v3_native'
OUT.mkdir(parents=True,exist_ok=True)
B=[]
FACES={'north':(0,1,2,3),'south':(5,4,7,6),'west':(4,0,3,7),
       'east':(1,5,6,2),'up':(3,2,6,7),'down':(4,5,1,0)}
REGIONS={'fur':(0,0,64,64),'fur_top':(64,0,128,64),'fur_under':(128,0,192,64),
 'skin':(192,0,224,32),'eye':(224,0,232,8),'nose':(232,0,248,16),
 'forearm':(0,192,32,256),'membrane':(0,96,96,192),'ear':(96,96,128,160),
 'upper_teeth':(128,64,224,96),'lower_teeth':(128,96,224,128),
 'front_upper':(128,128,160,160),'front_lower':(160,128,192,160),
 'claw_side':(224,64,256,96),'claw_top':(224,96,256,128),'fringe':(192,128,256,192),
 'face_side':(96,192,160,256),'face_front':(160,192,224,256),
 'jaw_side':(96,160,160,192),'jaw_front':(32,192,96,224)}
uid=lambda s:str(uuid.uuid5(uuid.NAMESPACE_URL,'hyde-native-v11/'+s))

def bone(name,pivot,parent='root'):
    q={'name':name,'pivot':pivot,'cubes':[]}
    if parent:q['parent']=parent
    B.append(q);return q

def c(b,name,center,size,rotation=(0,0,0),material='fur',why='',plane=None):
    q={'name':name,'origin':(np.array(center)-np.array(size)/2).tolist(),'size':size,
       'pivot':list(center),'rotation':list(rotation),'material':material,'why':why}
    if plane:q['plane']=plane
    b['cubes'].append(q);return q

bone('root',[0,0,0],None)
body=bone('thorax',[0,17,-5])
c(body,'thoracic_core',[0,15.8,-4.5],[15,13.2,22],(4,0,0),why='Primary deep, broad anterior ribcage; one major mass instead of individual muscle blocks.')
c(body,'withers_slope',[0,21.7,-7.5],[13.2,6.2,14],(10,0,0),why='Higher shoulder/back arc overlaps the ribcage, defining v11 anterior power.')
c(body,'brisket',[0,12.1,-12.2],[10.9,8.4,8.6],(-12,0,0),why='Chest depth and pectoral transition into forelimb support.')
waist=bone('waist',[0,15.3,5.5],'thorax')
c(waist,'waist_section',[0,15.4,7.6],[10.4,9.4,13.7],(-4,0,0),why='Reduced abdominal section makes waist readable between larger chest and hip.')
hips=bone('pelvis',[0,16.2,14],'waist')
c(hips,'pelvic_section',[0,16.1,16],[12.2,10.7,10.8],(-9,0,0),why='Compact propulsive hip, rising slightly behind the tucked waist.')
neck=bone('neck',[0,21,-12.5],'thorax')
c(neck,'cervical_mass',[0,20.5,-16.3],[10.6,9.3,12.1],(-17,0,0),why='Inclined cervical volume bridges shoulders and skull without a detached mane collar.')

head=bone('head',[0,21.5,-21.4],'neck')
skull=c(head,'cranial_vault',[0,22.0,-24.0],[8.4,7.6,11.2],(8,0,0),why='Single main cranial block. Muzzle, nasal bridge and nose are painted on its UV, not separate protruding cubes.')
skull['face_materials']={'north':'face_front','east':'face_side','west':'face_side'}
c(head,'oral_cavity',[0,18.5,-25],[7.3,1.8,8.8],material='fur_under',why='Recessed mouth space behind upper/lower zero-thickness dental planes.')
for s,side in [(1,'L'),(-1,'R')]:
    c(head,'temporal_cheek_'+side,[s*3.1,20.45,-21.9],[2.6,4.4,5.6],(6,s*9,s*17),why='Rotated posterior temporal/mandibular plane, leaving the painted muzzle/eye faces unobstructed.')
    ear=bone('ear_'+side,[s*3.4,25.0,-19.2],'head')
    c(ear,'soft_ear_root_'+side,[s*3.35,25.0,-19.0],[2.4,2.1,3.2],(-20,s*7,s*-12),why='Soft pinna root within the cranium/fur, no bony protrusion.')
    c(ear,'swept_pinna_'+side,[s*4.45,27.3,-15.7],[4.4,8.3,.018],(47,s*30,s*-14),'ear',
      why='One tapered transparent plane gives the long backwards ear silhouette, rather than stacked solid horns.',plane='z')

jaw=bone('jaw',[0,18.4,-22],'head')
mandible=c(jaw,'mandibular_body',[0,17.5,-25.1],[8.2,2.0,9.4],(3,0,0),why='Strong separately articulated mandible. Teeth remain textured on distinct zero-thickness blocks.')
mandible['face_materials']={'north':'jaw_front','east':'jaw_side','west':'jaw_side'}
for s,side in [(1,'L'),(-1,'R')]:
    c(jaw,'mandibular_angle_'+side,[s*2.85,17.9,-23.2],[2.3,3.9,4.6],(9,s*6,s*-14),why='Ursine jaw hinge/ramus, preserving bite strength and articulation.')
    c(head,'upper_arcade_'+side,[s*4.24,19.07,-24.715],[0,2.4,9.8],(8,0,0),'upper_teeth',
      why='Separate zero-thickness upper dental block, offset 0.04 from the cranial face, with dedicated UV inspired by Scourge Beast.',plane='x')
    c(jaw,'lower_arcade_'+side,[s*4.14,18.75,-25.1],[0,1.85,9.2],(3,0,0),'lower_teeth',
      why='Separate zero-thickness lower dental block, offset 0.04 from the mandible, textured and articulated with the jaw.',plane='x')
c(head,'front_upper_teeth',[0,19.174,-30.113],[7.5,2.15,0],(8,0,0),'front_upper',why='Front section of the upper textured arcade, a separate zero-thickness block just outside the head surface.',plane='z')
c(jaw,'front_lower_teeth',[0,18.7,-29.844],[7.3,1.8,0],(3,0,0),'front_lower',why='Front lower textured dental block follows the mandible, slightly offset to prevent overlap.',plane='z')

for s,side in [(1,'L'),(-1,'R')]:
    up=bone('fore_upper_'+side,[s*6.3,20.5,-8.6],'thorax')
    c(up,'humeral_mass_'+side,[s*7.1,14.8,-9.2],[6.0,13.4,8.4],(-10,0,s*8),why='Powerful upper forelimb nested into chest, not a separate shoulder armor piece.')
    lower=bone('fore_lower_'+side,[s*7.8,10.4,-10.4],'fore_upper_'+side)
    c(lower,'counterangled_forearm_'+side,[s*7.9,7.2,-13.2],[4.9,9.4,6.0],(18,0,s*-4),'forearm',
      why='Counter-angle supports a forward wrist; fur-to-skin transition is painted on this same volume, avoiding glove geometry.')
    paw=bone('fore_paw_'+side,[s*7.9,2.6,-16.6],'fore_lower_'+side)
    c(paw,'fore_palm_'+side,[s*7.9,1.85,-17.2],[5.9,3.2,6.7],(4,0,0),'skin',why='Broad plantigrade palm receives the forearm and separates into individual load-bearing toes.')
    for n,a,z,angle in [('outer',-2.15,-19.2,-8),('mid1',-.72,-19.9,-3),('mid2',.72,-19.9,3),('inner',2.15,-19.2,8)]:
        x=s*(7.9+a)
        c(paw,'fore_digit_'+n+'_'+side,[x,1.0,z],[1.15,1.55,2.8],(0,s*angle,0),'skin',why='Distinct mammalian toe, not a fused/cloven hoof.')
        c(paw,'fore_claw_profile_'+n+'_'+side,[x,.93,z-2.4],[.018,1.65,3.8],(0,s*angle,0),'claw_side',why='Straight pointed claw silhouette from the side; one of two intersecting thin native planes.',plane='x')
        c(paw,'fore_claw_top_'+n+'_'+side,[x,.72,z-2.4],[1.08,.018,3.8],(0,s*angle,0),'claw_top',why='Same claw tip visible from above and front, preserving angular keratin shape.',plane='y')
    thigh=bone('hind_upper_'+side,[s*5.3,18.3,14.7],'pelvis')
    c(thigh,'thigh_'+side,[s*5.9,13.9,13.8],[5.9,11.9,9.7],(23,0,s*-7),why='Forward-folded thigh/haunch gives compact explosive propulsion.')
    shin=bone('hind_lower_'+side,[s*6.5,8.8,11.6],'hind_upper_'+side)
    c(shin,'shin_hock_'+side,[s*6.6,5.5,14.0],[3.8,7.2,4.9],(-27,0,s*3),'forearm',why='Rearward hock counter-angle with gradually exposed distal skin on the same part.')
    foot=bone('hind_paw_'+side,[s*6.6,2.0,15.5],'hind_lower_'+side)
    c(foot,'hind_palm_'+side,[s*6.6,1.55,15.5],[5.1,2.7,6.4],(3,0,0),'skin',why='Low broad hind contact underneath the folded propulsion chain.')
    for n,a,z,angle in [('outer',-1.8,13.8,-7),('mid1',-.6,13.3,-2),('mid2',.6,13.3,2),('inner',1.8,13.8,7)]:
        x=s*(6.6+a)
        c(foot,'hind_digit_'+n+'_'+side,[x,.9,z],[1.0,1.45,2.4],(0,s*angle,0),'skin',why='Separate hind digit with clear gaps and support.')
        c(foot,'hind_claw_profile_'+n+'_'+side,[x,.79,z-2.05],[.018,1.35,3.2],(0,s*angle,0),'claw_side',why='Sharpened hind claw, straight side contour.',plane='x')
        c(foot,'hind_claw_top_'+n+'_'+side,[x,.65,z-2.05],[.94,.018,3.2],(0,s*angle,0),'claw_top',why='Top/front contour of the same existing claw.',plane='y')
    membrane=bone('patagium_'+side,[s*6.4,15.2,-6],'thorax')
    c(membrane,'folded_membrane_'+side,[s*6.1,13.7,-4.1],[.018,5.3,13.1],(0,0,s*7),'membrane',why='Folded reserve within lateral ribcage/fur, never bound to the pelvis or hindlegs.',plane='x')
    c(neck,'neck_fringe_'+side,[s*4.8,20,-15.5],[.018,7.3,9.8],(-13,0,s*10),'fringe',why='One broad short fur contour blends the cervical mass, without an enlarged mane.',plane='x')
    c(up,'arm_fringe_'+side,[s*8.6,14,-5.5],[4.4,7.5,.018],(-9,s*8,s*5),'fringe',why='Short restrained rear upper-arm fur edge, not individual muscle or hair cubes.',plane='z')

parent='pelvis'
for name,center,size,pivot,r in [
 ('tail_base',[0,14.3,22.3],[4.8,4.9,9.5],[0,16,18.5],(21,0,0)),
 ('tail_middle',[0,10.6,29.9],[4.1,4.3,10],[0,12.7,26],(4,0,0)),
 ('tail_sweep',[.25,10.2,38.0],[3.1,3.5,9.2],[0,10.4,34],(-13,0,0)),
 ('tail_tip',[.6,12.8,44.8],[2.0,2.65,7.2],[.3,10.8,41],(-30,0,0))]:
    t=bone(name,pivot,parent);parent=name
    c(t,name,center,size,r,why='Successive tail section narrows and changes axis for the long mammalian sweep; functional future articulation.')

POSES={'rest':{},'glide':{'fore_upper_L':[0,0,82],'fore_upper_R':[0,0,-82],
 'fore_lower_L':[-7,0,4],'fore_lower_R':[-7,0,-4],
 'hind_upper_L':[-46,0,-5],'hind_upper_R':[-46,0,5],
 'hind_lower_L':[15,0,0],'hind_lower_R':[15,0,0],
 'neck':[-4,0,0],'head':[4,0,0]},'jaw_open':{'jaw':[-22,0,0]},
 'run':{'fore_upper_L':[-28,0,0],'fore_upper_R':[27,0,0],
 'fore_lower_L':[22,0,0],'fore_lower_R':[-18,0,0],
 'hind_upper_L':[26,0,0],'hind_upper_R':[-24,0,0],
 'hind_lower_L':[-18,0,0],'hind_lower_R':[22,0,0],'head':[5,0,0]}}

def uv_for(q):
    faces=list(FACES)
    if q.get('plane'):faces={'x':['east','west'],'y':['up','down'],'z':['north','south']}[q['plane']]
    ans={}
    for f in faces:
        mat=q.get('face_materials',{}).get(f,q['material'])
        if mat=='fur':mat='fur_top' if f=='up' else ('fur_under' if f=='down' else 'fur')
        rect=list(REGIONS[mat])
        if mat in ['face_side','jaw_side'] and f=='west':rect=[rect[2],rect[1],rect[0],rect[3]]
        if q['name'].endswith('_R') and mat in ['ear','membrane','fringe']:rect=[rect[2],rect[1],rect[0],rect[3]]
        # Reverse matching back faces so thin planes share one actual silhouette.
        if q.get('plane')=='z' and f=='south':rect=[rect[2],rect[1],rect[0],rect[3]]
        if q.get('plane')=='x' and f=='west':rect=[rect[2],rect[1],rect[0],rect[3]]
        if q.get('plane')=='y' and f=='down':rect=[rect[0],rect[3],rect[2],rect[1]]
        ans[f]=rect
    return ans

def paint():
    im=Image.new('RGBA',(256,256));d=ImageDraw.Draw(im)
    # Authored quiet fur fields and large directional clusters, never random noise.
    for name,base in [('fur',(48,48,56,255)),('fur_top',(60,60,69,255)),('fur_under',(27,28,34,255))]:
        u,v,x,y=REGIONS[name];d.rectangle((u,v,x-1,y-1),fill=base)
        for points,col in [([(2,10),(10,7),(17,7),(17,8),(13,9),(13,10),(8,11),(8,12),(4,12)],(58,58,66,255)),
          ([(25,7),(35,5),(45,6),(44,7),(36,8),(31,9),(26,9)],(55,56,64,255)),
          ([(44,20),(53,16),(61,16),(60,18),(53,19),(48,21)],(62,62,71,255)),
          ([(6,29),(14,25),(23,25),(23,27),(17,28),(13,30),(7,31)],(55,55,64,255)),
          ([(28,37),(37,32),(46,32),(46,34),(40,35),(35,39),(29,40)],(60,60,69,255)),
          ([(5,49),(15,45),(23,45),(21,47),(14,48),(10,51),(5,51)],(57,58,66,255)),
          ([(40,54),(49,48),(58,48),(58,50),(50,51),(47,55)],(54,55,63,255))]:
            if name=='fur_under':col=tuple(int(k*.57) for k in col[:3])+(255,)
            if name=='fur_top':col=tuple(min(100,k+9) for k in col[:3])+(255,)
            d.polygon([(u+a,v+b) for a,b in points],fill=col)
    d.rectangle((192,0,223,31),fill=(30,32,38,255))
    for box in [(195,6,204,8),(208,12,218,14),(198,21,210,23)]:d.rectangle(box,fill=(47,49,56,255))
    d.rectangle((224,0,231,7),fill=(22,22,29,255));d.rectangle((225,2,230,4),fill=(172,6,10,255));d.rectangle((226,3,229,3),fill=(255,31,29,255))
    d.rectangle((232,0,247,15),fill=(24,26,31,255));d.rectangle((233,2,245,3),fill=(52,53,61,255))
    d.rectangle((234,5,236,9),fill=(12,14,18,255));d.rectangle((243,5,245,9),fill=(12,14,18,255))
    # Gradual coat/skin transition: the skin and fur remain on a single forearm cube.
    d.rectangle((0,192,31,255),fill=(30,32,38,255));d.rectangle((0,192,31,223),fill=(48,48,56,255))
    for a,end in [(0,107),(5,100),(10,113),(15,104),(20,110),(25,98),(29,105)]:
        d.polygon([(a,220),(min(31,4+a),220),(min(31,2+a),end+128)],fill=(48,48,56,255))
        d.line([(a,208),(min(31,3+a),222)],fill=(59,58,67,255),width=2)
    for box in [(4,244,13,245),(18,249,28,250)]:d.rectangle(box,fill=(46,48,56,255))
    # A fixed, hand chosen lobe outline, sampled upside down in Z on native up faces.
    outline=[(0,95),(95,95),(91,80),(89,62),(92,45),(95,27),(84,34),(74,34),
             (66,26),(61,0),(50,16),(42,20),(31,20),(19,12),(14,34),(8,57)]
    poly=[(u,96+v) for u,v in outline];d.polygon(poly,fill=(58,36,49,255))
    for line in [[(2,188),(52,120),(60,101)],[(5,182),(72,144),(92,125)],[(3,170),(33,128),(42,117)]]:
        d.line(line,fill=(79,47,62,255),width=2)
    # Reapply alpha boundary after the intentional interior creases.
    mask=Image.new('L',(256,256));ImageDraw.Draw(mask).polygon(poly,fill=255)
    a=np.array(im);m=np.array(mask);a[96:192,0:96,3]=m[96:192,0:96];im=Image.fromarray(a);d=ImageDraw.Draw(im)
    ear=[(98,158),(99,139),(105,117),(126,97),(120,123),(114,145),(107,159)]
    d.polygon(ear,fill=(50,50,58,255));d.polygon([(102,148),(106,126),(120,105),(113,135)],fill=(33,31,40,255))
    d.line([(99,153),(104,128),(122,102)],fill=(76,75,84,255),width=2)
    # Coherent gum rows and selected fang hierarchy: no procedural tooth scattering.
    d.rectangle((128,64,223,66),fill=(56,29,34,255))
    for x,w,h in [(0,4,9),(6,3,7),(13,4,8),(20,4,12),(28,6,21),(36,3,10),(43,4,11),(51,3,9),(59,4,10),(67,3,8),(75,5,16),(83,3,8),(90,4,7)]:
        d.polygon([(128+x,66),(128+x+w,66),(128+x+w//2,64+h)],fill=(191,179,153,255))
        d.line([(129+x,67),(128+x+w//2,62+h)],fill=(223,213,187,255))
    d.rectangle((128,125,223,127),fill=(56,29,34,255))
    for x,w,h in [(3,3,7),(10,3,8),(17,4,11),(24,5,19),(32,3,9),(39,4,10),(47,3,8),(55,4,9),(63,3,7),(71,4,14),(79,3,8),(87,3,8),(93,2,6)]:
        d.polygon([(128+x,125),(128+x+w,125),(128+x+w//2,127-h)],fill=(191,179,153,255))
    # Separate sharp incisors with negative space: avoid a continuous tooth plate.
    d.rectangle((128,128,159,129),fill=(56,29,34,255))
    d.rectangle((160,158,191,159),fill=(56,29,34,255))
    for x,w,h in [(1,3,16),(7,2,10),(12,2,12),(17,2,11),(22,2,10),(27,3,15)]:
        d.polygon([(128+x,129),(128+x+w,129),(128+x+1,129+h)],fill=(204,193,168,255))
    for x,w,h in [(2,2,11),(7,2,8),(12,2,9),(17,2,8),(22,2,10),(27,2,12)]:
        d.polygon([(160+x,158),(160+x+w,158),(160+x+1,158-h)],fill=(197,185,160,255))
    d.polygon([(224,95),(255,67),(255,89)],fill=(56,56,64,255));d.line([(224,95),(255,67)],fill=(94,92,99,255))
    d.polygon([(227,96),(252,96),(240,127)],fill=(56,56,64,255));d.line([(227,96),(240,126)],fill=(85,84,93,255))
    fringe=[(192,128),(255,128),(255,166),(249,164),(250,183),(240,175),(234,190),(226,179),(217,188),(211,174),(200,182),(192,170)]
    d.polygon(fringe,fill=(46,46,54,255))
    for line in [[(197,140),(207,173)],[(216,133),(228,177)],[(238,138),(246,168)]]:d.line(line,fill=(65,64,74,255),width=3)
    # Muzzle and nose live on the cranial cube's own front/side UVs. No rostrum cube.
    for key in ['face_front','face_side','jaw_front','jaw_side']:
        u,v,x,y=REGIONS[key];d.rectangle((u,v,x-1,y-1),fill=(43,44,51,255))
    u,v,_,_=REGIONS['face_front']
    d.polygon([(u+22,v+12),(u+42,v+12),(u+40,v+35),(u+24,v+35)],fill=(57,57,65,255))
    d.polygon([(u+6,v+17),(u+21,v+19),(u+23,v+23),(u+7,v+21)],fill=(24,25,31,255))
    d.polygon([(u+41,v+19),(u+57,v+17),(u+56,v+21),(u+40,v+23)],fill=(24,25,31,255))
    d.rectangle((u+8,v+21,u+19,v+23),fill=(187,9,12,255));d.rectangle((u+43,v+21,u+54,v+23),fill=(187,9,12,255))
    d.rectangle((u+11,v+22,u+17,v+22),fill=(255,35,28,255));d.rectangle((u+46,v+22,u+52,v+22),fill=(255,35,28,255))
    d.polygon([(u+21,v+34),(u+43,v+34),(u+45,v+40),(u+38,v+46),(u+26,v+46),(u+19,v+40)],fill=(19,21,26,255))
    d.line([(u+25,v+35),(u+39,v+35)],fill=(72,72,80,255),width=1)
    d.line([(u+22,v+39),(u+25,v+42)],fill=(10,12,16,255),width=2);d.line([(u+41,v+39),(u+38,v+42)],fill=(10,12,16,255),width=2)
    d.rectangle((u+3,v+51,u+60,v+63),fill=(26,19,25,255));d.line([(u+5,v+52),(u+58,v+52)],fill=(73,36,41,255),width=2)
    for pts in [[(3,33),(13,30),(15,32),(9,35)],[(48,30),(60,33),(54,35),(48,32)],[(5,41),(15,38),(15,40),(10,44)],[(49,38),(58,41),(54,44),(49,40)]]:
        d.polygon([(u+a,v+b) for a,b in pts],fill=(57,57,65,255))
    u,v,_,_=REGIONS['face_side']
    d.polygon([(u+2,v+27),(u+18,v+20),(u+32,v+20),(u+24,v+31),(u+3,v+39)],fill=(55,56,64,255))
    # Eyes occupy the cranial front only; duplicating them on sides reads as four eyes.
    d.polygon([(u+20,v+23),(u+38,v+19),(u+42,v+22),(u+25,v+28)],fill=(47,48,56,255))
    d.polygon([(u,v+33),(u+13,v+32),(u+15,v+42),(u,v+44)],fill=(20,22,27,255))
    d.rectangle((u,v+52,u+63,v+63),fill=(25,19,24,255));d.line([(u,v+52),(u+59,v+52)],fill=(70,34,40,255),width=2)
    for key in ['jaw_front','jaw_side']:
        u,v,x,y=REGIONS[key];d.rectangle((u,v,x-1,v+6),fill=(28,19,25,255));d.line([(u+2,v+3),(x-3,v+3)],fill=(73,35,41,255),width=2)
        d.line([(u+8,v+17),(x-9,v+17)],fill=(54,55,64,255),width=2)
    neutral=im.copy();arr=np.array(neutral)
    for name,rect in REGIONS.items():
        u,v,x,y=rect;col=(175,181,184) if name.startswith('fur') or name in ['ear','fringe'] else (138,150,158)
        if 'teeth' in name or name.startswith('front_'):col=(216,216,206)
        if name in ['eye','nose','fur_under']:col=(65,75,84)
        arr[v:y,u:x,:3]=col
    neutral=Image.fromarray(arr)
    glow=Image.new('RGBA',(256,256));ga=np.array(glow);ia=np.array(im)
    red=(ia[:,:,0]>140)&(ia[:,:,1]<60)&(ia[:,:,2]<70)&(ia[:,:,3]>128);ga[red]=ia[red];glow=Image.fromarray(ga)
    return im,neutral,glow

def matrices(pose):
    mats={}
    for b in B:mats[b['name']]=mats.get(b.get('parent'),np.eye(4))@transform(b['pivot'],pose.get(b['name'],[0,0,0]))
    return mats

def euler(r):
    y=math.asin(float(np.clip(-r[2,0],-1,1)))
    return [math.degrees(math.atan2(r[2,1],r[2,2])),math.degrees(y),math.degrees(math.atan2(r[1,0],r[0,0]))]

def state(key):
    out=copy.deepcopy(B);mats=matrices(POSES[key])
    for b in out:
        m=mats[b['name']];b['pivot']=(m@np.array([*b['pivot'],1]))[:3].tolist()
        for q in b['cubes']:
            if key=='glide' and b['name'].startswith('patagium_'):
                s=1 if b['name'].endswith('L') else -1
                q.update(name='open_membrane_'+b['name'][-1],origin=[6.1 if s==1 else -25.3,16.7,-15.6],
                         size=[19.2,.018,24.1],pivot=[s*6.1,16.7,-6],rotation=[0,0,s*10.2],plane='y')
            cm=m@transform(q['pivot'],q['rotation'])
            center=cm@np.array([*(np.array(q['origin'])+np.array(q['size'])/2),1])
            q['origin']=(center[:3]-np.array(q['size'])/2).tolist();q['pivot']=center[:3].tolist();q['rotation']=euler(cm[:3,:3])
    return out

def serialize(bones,image,name):
    nodes={};elems=[]
    for b in bones:
        node={'name':b['name'],'uuid':uid(b['name']),'origin':b['pivot'],'rotation':[0,0,0],
              'visibility':True,'export':True,'isOpen':False,'children':[]};nodes[b['name']]=node
        if b.get('parent'):nodes[b['parent']]['children'].append(node)
        for q in b['cubes']:
            eid=uid(b['name']+'/'+q['name']);uv=uv_for(q)
            faces={f:{'uv':uv[f],'texture':0} if f in uv else {'uv':[0,0,0,0],'texture':None} for f in FACES}
            elems.append({'uuid':eid,'name':q['name'],'type':'cube','from':q['origin'],
              'to':(np.array(q['origin'])+q['size']).tolist(),'origin':q['pivot'],'rotation':q['rotation'],
              'box_uv':False,'autouv':0,'color':0,'visibility':True,'export':True,'faces':faces,'comment':q['why']})
            node['children'].append(eid)
    stream=io.BytesIO();image.save(stream,format='PNG')
    bb={'meta':{'format_version':'5.0','model_format':'bedrock','box_uv':False},'name':name,
        'model_identifier':name,'resolution':{'width':256,'height':256},'elements':elems,'outliner':[nodes['root']],
        'textures':[{'name':'hyde_v11_preliminary.png','uuid':uid('texture'),'id':'0','mode':'bitmap','saved':True,'internal':True,
        'width':256,'height':256,'uv_width':256,'uv_height':256,'source':'data:image/png;base64,'+base64.b64encode(stream.getvalue()).decode()}],
        'animations':[],'credit':'Hyde v11 native cube reconstruction, preliminary texture; geometry awaits review, no entity integration.'}
    geo=[]
    def geo_uv(q):
        result={}
        for face,rect in uv_for(q).items():
            # Blockbench 5.2.4 bedrock codec reverses both top/bottom UV axes.
            start=rect[2:] if face in ['up','down'] else rect[:2]
            extent=[rect[0]-rect[2],rect[1]-rect[3]] if face in ['up','down'] else [rect[2]-rect[0],rect[3]-rect[1]]
            result[face]={'uv':start,'uv_size':extent}
        return result
    for b in bones:
        p=b['pivot'];g={'name':b['name'],'pivot':[-p[0],p[1],p[2]],'cubes':[]}
        if b.get('parent'):g['parent']=b['parent']
        for q in b['cubes']:
            o,s,p,r=q['origin'],q['size'],q['pivot'],q['rotation']
            g['cubes'].append({'origin':[-o[0]-s[0],o[1],o[2]],'size':s,'pivot':[-p[0],p[1],p[2]],
                'rotation':[-r[0],-r[1],r[2]],'uv':geo_uv(q)})
        geo.append(g)
    return bb,{'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':'geometry.'+name,
        'texture_width':256,'texture_height':256,'visible_bounds_width':8,'visible_bounds_height':5,'visible_bounds_offset':[0,1.5,0]},'bones':geo}]}

def points(q):
    x,y,z=q['origin'];a,b,d=q['size']
    v=np.array([[x,y,z,1],[x+a,y,z,1],[x+a,y+b,z,1],[x,y+b,z,1],
                [x,y,z+d,1],[x+a,y,z+d,1],[x+a,y+b,z+d,1],[x,y+b,z+d,1]])
    return (transform(q['pivot'],q['rotation'])@v.T).T[:,:3]

def render(bones,texture,yaw=145,pitch=16,size=(1200,800),scale=12.2,center=(0,15,5),label='',neutral=False,comparison=False,head=False):
    w,h=size;canvas=np.full((h,w,3),(230,232,230),dtype=np.uint8);zbuf=np.full((h,w),-1e12)
    cam=matrix_rotation((pitch,0,0))@matrix_rotation((0,yaw,0));cen=np.array(center)@cam.T
    image=Image.fromarray(canvas);d=ImageDraw.Draw(image)
    def project(p):
        v=np.array(p)@cam.T;return ((v[0]-cen[0])*scale+w/2,-(v[1]-cen[1])*scale+h/2)
    if pitch<80 and not head:
        for v in range(-64,81,16):
            d.line([project((v,0,-56)),project((v,0,64))],fill=(213,217,216));d.line([project((-64,0,v)),project((64,0,v))],fill=(213,217,216))
    canvas=np.array(image);tex=np.array(texture)
    cubes=[q for b in bones for q in b['cubes']]
    if comparison:
        for n,o,s in [('head',[-17,22.8,-47],[6,6,6]),('body',[-17.5,13.8,-46],[7,9,4]),
          ('armL',[-20,13,-45.8],[2.5,9.8,3.5]),('armR',[-10.5,13,-45.8],[2.5,9.8,3.5]),
          ('legL',[-17.2,0,-46],[2.9,13.8,3.5]),('legR',[-13.7,0,-46],[2.9,13.8,3.5])]:
            cubes.append({'name':n,'origin':o,'size':s,'pivot':[0,0,0],'rotation':[0,0,0],'material':'skin','player':True})
    light=np.array([-.35,.8,-.48]);light/=np.linalg.norm(light)
    for q in cubes:
        verts=points(q);pv=verts@cam.T
        for face,rect in uv_for(q).items():
            ids=FACES[face];poly=pv[list(ids)];world=verts[list(ids)]
            n=np.cross(world[1]-world[0],world[2]-world[0]);ln=np.linalg.norm(n)
            if ln<1e-9:continue
            n/=ln;shade=.69+.31*abs(float(n@light))
            if q['material']=='eye' and not neutral:shade=1.0
            xy=poly.copy();xy[:,0]=(poly[:,0]-cen[0])*scale+w/2;xy[:,1]=-(poly[:,1]-cen[1])*scale+h/2
            u,v,x,y=rect;uv=np.array([[u,y],[x,y],[x,v],[u,v]],float)
            for inds in [(0,1,2),(0,2,3)]:
                a=xy[list(inds)];t=uv[list(inds)]
                xa,xb=max(0,int(a[:,0].min())),min(w-1,math.ceil(a[:,0].max()));ya,yb=max(0,int(a[:,1].min())),min(h-1,math.ceil(a[:,1].max()))
                if xa>xb or ya>yb:continue
                yy,xx=np.mgrid[ya:yb+1,xa:xb+1]
                den=(a[1,1]-a[2,1])*(a[0,0]-a[2,0])+(a[2,0]-a[1,0])*(a[0,1]-a[2,1])
                if abs(den)<1e-9:continue
                aa=((a[1,1]-a[2,1])*(xx-a[2,0])+(a[2,0]-a[1,0])*(yy-a[2,1]))/den
                bb=((a[2,1]-a[0,1])*(xx-a[2,0])+(a[0,0]-a[2,0])*(yy-a[2,1]))/den;cc=1-aa-bb
                zz=aa*a[0,2]+bb*a[1,2]+cc*a[2,2]
                uu=np.clip((aa*t[0,0]+bb*t[1,0]+cc*t[2,0]).astype(int),0,255);vv=np.clip((aa*t[0,1]+bb*t[1,1]+cc*t[2,1]).astype(int),0,255)
                pixel=tex[vv,uu];hit=(aa>=-1e-5)&(bb>=-1e-5)&(cc>=-1e-5)&(zz>zbuf[ya:yb+1,xa:xb+1])&(pixel[:,:,3]>128)
                color=np.clip(pixel[:,:,:3]*shade,0,255).astype(np.uint8)
                if not neutral:
                    emissive=(pixel[:,:,0]>140)&(pixel[:,:,1]<60)&(pixel[:,:,2]<70)
                    color[emissive]=pixel[:,:,:3][emissive]
                if q.get('player'):color[:]=(131,149,158)
                canvas[ya:yb+1,xa:xb+1][hit]=color[hit];zbuf[ya:yb+1,xa:xb+1][hit]=zz[hit]
    image=Image.fromarray(canvas);d=ImageDraw.Draw(image);font=ImageFont.truetype('C:/Windows/Fonts/segoeui.ttf',20)
    d.text((26,20),'HYDE V11 / CUBOS E PLANOS / '+('NEUTRO' if neutral else 'TEXTURA PRELIMINAR'),font=font,fill=(56,70,80))
    d.text((26,h-35),label,font=font,fill=(60,75,84));return image

def main():
    image,neutral,glow=paint()
    image.save(OUT/'hyde_v11_preliminary.png');neutral.save(OUT/'neutral_structure.png');glow.save(OUT/'hyde_v11_preliminary_glowmask.png')
    (OUT/'authored-cubes.json').write_text(json.dumps({'concept':'v11','bones':B,'poses':POSES,'regions':REGIONS,
      'note':'Manually chosen native volumes and pixel clusters; no mesh conversion or rejected anatomy input.'},indent=2),encoding='utf8')
    states={k:state(k) for k in POSES}
    for k,name in [('rest','hyde_v11_native'),('glide','hyde_v11_native_glide_study')]:
        bb,geo=serialize(states[k],image,name)
        (OUT/(name+'.bbmodel')).write_text(json.dumps(bb,indent=2),encoding='utf8');(OUT/(name+'.geo.json')).write_text(json.dumps(geo,indent=2),encoding='utf8')
    for folder in ['preliminary','neutral']:(OUT/folder).mkdir(exist_ok=True)
    views=[('lateral',90,0,'rest','Perfil'),('frontal',180,0,'rest','Frontal'),('traseira',0,0,'rest','Traseira'),
      ('tres_quartos',145,16,'rest','Repouso · três quartos'),('superior_aberto',180,90,'glide','Superior · patágio anterior aberto'),
      ('planagem',145,25,'glide','Planagem estática · posteriores livres'),
      ('corrida',145,16,'run','Estudo estático de corrida · sem animação final'),
      ('escala',90,0,'rest','Escala indicativa · jogador 1,80 m')]
    for mode,tex in [('preliminary',image),('neutral',neutral)]:
        for label,yaw,pitch,key,title in views:
            render(states[key],tex,yaw,pitch,scale=10.7 if label=='escala' else (8.5 if pitch==90 else 12.2),
                center=(0,15,9) if pitch==90 else (0,15,3),label=title,neutral=mode=='neutral',comparison=label=='escala').save(OUT/mode/(label+'.png'))
        names={'head','jaw','ear_L','ear_R'}
        for key,label,title in [('rest','cabeca','Dentição exposta em repouso'),('jaw_open','mandibula_aberta','Estudo estático de abertura da mandíbula')]:
            hb=[q for q in states[key] if q['name'] in names]
            render(hb,tex,145,12,scale=29,center=(0,23,-23.5),label=title,neutral=mode=='neutral',head=True).save(OUT/mode/(label+'.png'))
    report={'cubes_and_planes':sum(len(b['cubes']) for b in B),'solid_cubes':sum(not q.get('plane') for b in B for q in b['cubes']),
      'alpha_planes':sum(bool(q.get('plane')) for b in B for q in b['cubes']),'bones':len(B),'meshes':0,'new_render_dependencies':0,
      'native_format':'Bedrock 1.12 / GeckoLib 4 cubes','runtime_integration':False,'texture_status':'preliminary, not final'}
    (OUT/'measurements.json').write_text(json.dumps(report,indent=2),encoding='utf8');print(json.dumps(report))
    for folder in ['preliminary','neutral']:
        board=Image.new('RGB',(1800,2000),(230,232,230))
        for index,label in enumerate(['tres_quartos','lateral','frontal','traseira','superior_aberto','planagem','cabeca','mandibula_aberta','corrida','escala']):
            tile=Image.open(OUT/folder/(label+'.png')).resize((600,400),Image.Resampling.LANCZOS)
            board.paste(tile,((index%3)*600,(index//3)*400))
        board.crop((0,0,1800,1600)).save(OUT/('prancha_'+folder+'.png'))

if __name__=='__main__':main()
