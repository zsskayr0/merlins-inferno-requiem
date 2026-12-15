"""Serialize the explicitly authored v11 anatomy; no rejected geometry is read.

Dimensions, joints, axes, sections and masks below are deliberate artistic choices.
Helpers only repeat bilateral structures, serialize formats and photograph the file.
No random noise, sculpting generator, voxelizer or imported third-party geometry.
"""
from pathlib import Path
import sys, json, copy, base64, io, uuid, math
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from reference_renderer import render, transform, matrix_rotation

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT/'docs/hyde/model/03b/v1'
OUT.mkdir(parents=True, exist_ok=True)
FACES=('north','south','east','west','up','down')
UUID=lambda key:str(uuid.uuid5(uuid.NAMESPACE_URL,'hyde-v11-model/'+key))
B=[]
def bone(name,pivot,parent='root'):
    b={'name':name,'pivot':pivot,'cubes':[]}
    if parent: b['parent']=parent
    B.append(b); return b
def cube(b,n,o,s,mat='fur',r=(0,0,0),p=None,why=''):
    b['cubes'].append({'name':n,'origin':o,'size':s,'rotation':list(r),
        'pivot':p or list(np.array(o)+np.array(s)/2),'material':mat,'why':why})

root=bone('root',[0,0,0],None)
body=bone('thorax',[0,17,-5])
cube(body,'ribcage',[-6,9,-12],[12,13,19],r=(6,0,0),why='Deep anterior ribcage, primary load-bearing mass.')
cube(body,'withers',[-6.7,18,-10],[13.4,6.7,14],r=(9,0,0),why='High sloped shoulder-to-back arc, not a detached armor plate.')
cube(body,'sternum',[-5.1,7.7,-12.5],[10.2,7.2,10],r=(-12,0,0),why='Deep brisket connects the pectoral mass to the support limbs.')
waist=bone('waist',[0,15,5],'thorax')
cube(waist,'abdominal_section',[-4.5,10.8,1],[9,9.5,15],r=(-7,0,0),why='Narrower and shallower waist before the pelvis; Rabid Dog section hierarchy.')
hips=bone('pelvis',[0,16,14],'waist')
cube(hips,'pelvic_mass',[-5.6,11,10],[11.2,10,11],r=(-9,0,0),why='Compact haunch mass continuous with the abdomen.')
neck=bone('neck',[0,20,-11],'thorax')
cube(neck,'cervical_wedge',[-5.4,15,-19],[10.8,9,13],r=(-19,0,0),why='Inclined cervical mass flows into the high shoulders, no mane collar.')

head=bone('head',[0,21,-19],'neck')
cube(head,'cranial_vault',[-4.2,18.8,-26],[8.4,6.9,10],r=(8,0,0),why='Broad low bear cranial vault behind a projecting lupine rostrum.')
cube(head,'nasal_bridge',[-2.9,20.5,-31],[5.8,3.7,8.5],r=(10,0,0),why='Longer, narrowing Warg bridge avoids the flat pig/Ravager face.')
cube(head,'upper_rostrum',[-3,18.6,-32],[6,3.4,8.7],r=(2,0,0),why='Tooth-bearing upper muzzle, narrower than the skull.')
cube(head,'nose',[-2.6,19.2,-33],[5.2,2.1,2.1],mat='skin',r=(8,0,0),why='Small blunt nasal plane continuous with the rostrum.')
cube(head,'oral_cavity',[-2.95,16.5,-31.5],[5.9,3,10],mat='mouth',why='Open dark space behind the exposed upper and lower arcades.')
for sign,side in [(1,'L'),(-1,'R')]:
    x=lambda a,w: a if sign==1 else -a-w
    cube(head,'cheek_'+side,[x(2.55,3),18.2,-25.5],[3,5.2,7.3],r=(7,sign*11,sign*19),why='Rotated temporal/cheek plane; Giant Rat/Scourge face-plane construction, no horns.')
    cube(head,'orbital_brow_'+side,[x(3.55,1.9),22.6,-26.5],[1.9,1.55,5.9],r=(5,sign*8,sign*19),why='Heavy orbital ridge creates a deep-set predatory eye without accessories.')
    cube(head,'eye_'+side,[x(4.2,.18),21.9,-25.55],[.18,.75,2.05],mat='eye',r=(0,sign*10,sign*5),why='Neutral eye landmark; no final red/emissive texture at this stage.')
    ear=bone('ear_'+side,[sign*3.5,24.7,-19.5],'head')
    cube(ear,'ear_root_'+side,[x(2.2,2.5),23.5,-20],[2.5,2.6,4],r=(-35,sign*8,sign*-14),why='Soft pinna root integrated into the skull, never a horn.')
    cube(ear,'swept_pinna_'+side,[x(2.4,4.8),24.4,-19.8],[4.8,8.8,.12],mat='ear',r=(49,sign*12,sign*-15),p=[sign*3.5,24.7,-19.5],why='One thin tapered pinna silhouette, elongated and swept backward like approved v11.')

jaw=bone('jaw',[0,18.5,-22],'head')
cube(jaw,'mandibular_body',[-3.25,15.55,-31.2],[6.5,1.8,11.7],r=(4,0,0),why='Strong exposed lower tooth-bearing jaw, offset from the maxilla at rest.')
for sign,side in [(1,'L'),(-1,'R')]:
    x=lambda a,w: a if sign==1 else -a-w
    cube(jaw,'jaw_angle_'+side,[x(2.3,2.4),16,-24],[2.4,3.7,5.4],r=(3,sign*7,sign*-16),why='Ursine mandibular angle/hinge supports a strong expressive bite.')
    # Four explicitly located teeth per lateral arcade; mask makes a sharp native plane.
    for n,z,h,w in [('canine',-29.4,2.8,1.25),('subcanine',-27.4,2.05,.9),('premolar',-25.7,1.65,.82),('rear',-24.2,1.35,.72)]:
        cube(head,'upper_'+n+'_'+side,[sign*3.04-.04,18.85-h,z],[.08,h,w],mat='tooth_down',why='Exposed upper piercing tooth, individually positioned; silhouette and species identity.')
    for n,z,h,w in [('canine',-28.35,2.4,1.1),('subcanine',-26.55,1.8,.85),('premolar',-24.95,1.35,.7)]:
        cube(jaw,'lower_'+n+'_'+side,[sign*3.14-.04,17.0,z],[.08,h,w],mat='tooth_up',why='Staggered lower piercing tooth; preserves an unsealed monstrous resting mouth.')
cube(head,'upper_incisors',[-2.55,17.2,-32.02],[5.1,1.75,.08],mat='incisors_down',why='Single economical front arcade plane instead of a cuboid per small incisor.')
cube(jaw,'lower_incisors',[-2.5,16.9,-31.85],[5,1.3,.08],mat='incisors_up',why='Lower front arcade remains visible at rest, separated from upper row.')

for sign,side in [(1,'L'),(-1,'R')]:
    x=lambda a,w: a if sign==1 else -a-w
    upper=bone('fore_upper_'+side,[sign*6,19,-8],'thorax')
    cube(upper,'scapulohumeral_mass_'+side,[x(4.5,5.5),10.2,-13.8],[5.5,12.2,9.3],r=(-12,0,sign*13),why='Broad shoulder-to-upper-arm volume; no separate muscle plates.')
    lower=bone('fore_lower_'+side,[sign*7.6,11,-10.4],'fore_upper_'+side)
    cube(lower,'forearm_'+side,[x(5.9,4.6),3.7,-16],[4.6,9.4,6.9],r=(17,0,sign*-5),why='Forearm counter-angle projects the wrist forward and avoids a straight pillar.')
    cube(lower,'distal_skin_'+side,[x(6.3,3.95),2.7,-16.4],[3.95,4.5,5.6],mat='skin',r=(11,0,sign*-5),why='Tapered distal section, skin material starts within the existing forearm mass.')
    foot=bone('fore_paw_'+side,[sign*8.1,3.3,-14.7],'fore_lower_'+side)
    cube(foot,'palm_'+side,[x(5.65,5.5),.65,-19.2],[5.5,3.3,7.4],mat='skin',r=(4,0,0),why='Broad plantigrade contact and finger base, not a hoof or plugged-on foot.')
    # Four toes/claws: central pair slightly longer; lateral digits splay modestly.
    for n,a,z,w,rz in [('outer',5.65,-20.35,1.25,-9),('mid_outer',7.02,-21,1.3,-3),('mid_inner',8.46,-20.9,1.3,3),('inner',9.9,-20.05,1.16,10)]:
        cube(foot,'digit_'+n+'_'+side,[x(a,w),.55,z],[w,1.8,3.6],mat='skin',r=(0,sign*rz,0),why='Separate load-bearing toe preserves the mammalian paw.')
        cube(foot,'claw_'+n+'_'+side,[x(a+.07,w-.15),.3,z-3.4],[w-.15,2.1,3.9],mat='claw',r=(0,sign*rz,0),why='One long flat-sided angular claw per existing digit, with a neutral sharp cutout.')
    thigh=bone('hind_upper_'+side,[sign*4.8,17.8,14.5],'pelvis')
    cube(thigh,'haunch_'+side,[x(3.7,5.2),8.4,9],[5.2,11.5,10.8],r=(-23,0,sign*-8),why='Forward-folded thigh and large haunch suggest explosive acceleration.')
    shin=bone('hind_lower_'+side,[sign*6,9.2,11.4],'hind_upper_'+side)
    cube(shin,'shin_'+side,[x(4.8,3.8),3,10.8],[3.8,7.2,5.3],r=(-27,0,sign*4),why='Rearward hock counter-angle distinct from the forelimb support.')
    cube(shin,'ankle_skin_'+side,[x(4.85,3.5),1.9,14.15],[3.5,4.4,3.9],mat='skin',r=(13,0,0),why='Low distal skin region overlaps the shin rather than ending at a glove seam.')
    foot=bone('hind_paw_'+side,[sign*6.4,2.8,16.3],'hind_lower_'+side)
    cube(foot,'hind_palm_'+side,[x(3.95,4.9),.55,12.9],[4.9,2.8,7],mat='skin',r=(3,0,0),why='Broad hind contact below the folded propulsion chain.')
    for n,a,z,w,rz in [('outer',4.05,11.7,1.05,-8),('mid_outer',5.25,11.3,1.1,-2),('mid_inner',6.5,11.4,1.1,3),('inner',7.75,12.0,1.0,9)]:
        cube(foot,'hind_digit_'+n+'_'+side,[x(a,w),.45,z],[w,1.65,3.2],mat='skin',r=(0,sign*rz,0),why='Distinct hind toe, no fused or cloven hoof.')
        cube(foot,'hind_claw_'+n+'_'+side,[x(a+.06,w-.12),.25,z-2.6],[w-.12,1.75,3.15],mat='claw',r=(0,sign*rz,0),why='Straight sharpened hind claw for traction.')
    membrane=bone('patagium_'+side,[sign*6.5,14.2,-10],'thorax')
    cube(membrane,'folded_membrane_'+side,[x(6.05,.12),10.7,-11],[.12,5.2,13],mat='membrane',r=(0,0,sign*10),why='Thin reserve folded beside ribcage, hidden within body envelope, no hind attachment.')

tail_parent='pelvis'
for name,o,s,p,r in [
    ('tail_base',[-2.5,12.6,17],[5,5,9],[0,16,18],(20,0,0)),
    ('tail_mid',[-2.2,8.9,24],[4.4,4.5,10],[0,13.4,25],(6,0,0)),
    ('tail_sweep',[-1.7,8.4,32],[3.4,3.8,9],[0,10.8,33],(-13,0,0)),
    ('tail_tip',[-1.05,10.3,39],[2.1,2.8,8],[0,10.8,40],(-30,0,0))]:
    b=bone(name,p,tail_parent); tail_parent=name
    cube(b,name+'_mass',o,s,r=r,why='Successively narrowing continuous mammalian tail section, curvature and future articulation.')

# Few broad outline planes, not individual hairs or a dorsal spike collection.
cube(neck,'nape_fur',[-5.7,18,-17],[11.4,7,.08],mat='fringe',r=(43,0,0),why='Single broad short-fur contour over the cervical transition; no added mane.')

DATA={'id':'hyde_v11_geometry_03b','units_per_block':16,'concept':'../../../concept/03a/hyde-concept-v11-basalt-organic.png',
    'bones':B,'art_notes':'Explicitly authored cuboids and structural cutout planes. No rejected anatomy reused.',
    'poses':{'rest':{},'glide':{
        'fore_upper_L':{'rotation':[0,0,82]},'fore_upper_R':{'rotation':[0,0,-82]},
        'fore_lower_L':{'rotation':[-8,0,0]},'fore_lower_R':{'rotation':[-8,0,0]},
        'hind_upper_L':{'rotation':[-43,0,-3]},'hind_upper_R':{'rotation':[-43,0,3]},
        'neck':{'rotation':[-6,0,0]},'head':{'rotation':[5,0,0]}}}}

# Solid neutral material swatches. The only alpha is an explicit structural outline,
# not a final painted coat, procedural shading, Basalt texture or emissive layer.
MATS={'fur':(0,0,16,16),'skin':(16,0,32,16),'eye':(32,0,48,16),'mouth':(48,0,64,16),
 'membrane':(64,0,80,16),'tooth_down':(0,32,32,64),'tooth_up':(0,64,32,96),
 'claw':(32,32,64,64),'ear':(64,32,96,64),'fringe':(96,32,128,64),
 'incisors_down':(128,32,192,64),'incisors_up':(128,64,192,96),'membrane_open':(0,96,128,224)}
COLORS={'fur':(177,183,186,255),'skin':(133,145,151,255),'eye':(64,76,85,255),
 'mouth':(50,58,65,255),'membrane':(136,153,164,255)}

def atlas():
    im=Image.new('RGBA',(256,256)); d=ImageDraw.Draw(im)
    for k,col in COLORS.items(): d.rectangle(MATS[k],fill=col)
    tooth=(224,225,215,255); claw=COLORS['skin']; fur=COLORS['fur']
    d.polygon([(1,32),(30,32),(16,63)],fill=tooth)
    d.polygon([(16,64),(30,95),(1,95)],fill=tooth)
    d.polygon([(33,33),(61,44),(63,63),(38,54),(33,50)],fill=claw)
    d.polygon([(65,62),(70,40),(94,33),(85,54),(77,63)],fill=fur)
    d.polygon([(96,32),(127,32),(127,50),(121,48),(122,60),(115,54),(110,63),(106,53),(99,59),(96,50)],fill=fur)
    for i in range(8):
        x=128+i*8
        d.polygon([(x,32),(x+7,32),(x+4,63)],fill=tooth)
        d.polygon([(x+4,64),(x+7,95),(x,95)],fill=tooth)
    # Outline is hand selected: free trailing lobes stop at the ribcage, no rear web.
    d.polygon([(0,96),(127,96),(122,117),(119,143),(123,171),(127,192),
        (113,184),(101,184),(92,190),(83,222),(69,204),(57,198),
        (44,199),(28,211),(20,187),(13,161),(8,130)],fill=COLORS['membrane'])
    return im

def uv(c):
    a,b,x,y=MATS[c['material']]
    return {f:{'uv':[a,b],'uv_size':[x-a,y-b]} for f in FACES}

def world(data,pose):
    mats={}
    for b in data['bones']:
        q=pose.get(b['name'],{})
        mats[b['name']]=mats.get(b.get('parent'),np.eye(4))@transform(b['pivot'],q.get('rotation',[0,0,0]))
    return mats

def posed(data,key):
    out=copy.deepcopy(data); pose=data['poses'][key]; mats=world(data,pose)
    if key=='glide':
        for b in out['bones']:
            if b['name'].startswith('patagium_'):
                sign=1 if b['name'].endswith('L') else -1
                c=b['cubes'][0]; c.update(name='open_membrane_'+b['name'][-1],
                    origin=[6 if sign==1 else -28,14.3,-16.5],size=[22,.025,25.5],
                    rotation=[0,0,0],pivot=[0,0,0],material='membrane_open',
                    why='Broad front-wrist/ribcage membrane; free scalloped trailing edge ends before the pelvis.')
    for b in out['bones']:
        m=mats[b['name']]
        b['pivot']=(m@np.array([*b['pivot'],1]))[:3].tolist()
        for c in b['cubes']:
            cm=m@transform(c['pivot'],c['rotation'])
            center=cm@np.array([*(np.array(c['origin'])+np.array(c['size'])/2),1])
            c['origin']=(center[:3]-np.array(c['size'])/2).tolist(); c['pivot']=center[:3].tolist()
            rr=cm[:3,:3]; y=math.asin(float(np.clip(-rr[2,0],-1,1)))
            c['rotation']=[math.degrees(math.atan2(rr[2,1],rr[2,2])),math.degrees(y),math.degrees(math.atan2(rr[1,0],rr[0,0]))]
    return out

def bb(data,im,name):
    nodes={}; elements=[]; groups=[]
    for b in data['bones']:
        gid=UUID(b['name']); node={'uuid':gid,'children':[]}; nodes[b['name']]=node
        groups.append({'uuid':gid,'name':b['name'],'origin':b['pivot'],'rotation':[0,0,0],'visibility':True,'export':True,'isOpen':False})
        if b.get('parent'): nodes[b['parent']]['children'].append(node)
        for c in b['cubes']:
            eid=UUID(b['name']+'/'+c['name']); rect=MATS[c['material']]
            elements.append({'uuid':eid,'name':c['name'],'type':'cube','from':c['origin'],
                'to':(np.array(c['origin'])+c['size']).tolist(),'origin':c['pivot'],'rotation':c['rotation'],
                'box_uv':False,'autouv':0,'color':0,'visibility':True,'export':True,
                'faces':{f:{'uv':list(rect),'texture':0} for f in FACES},'comment':c['why']})
            node['children'].append(eid)
    buf=io.BytesIO(); im.save(buf,format='PNG')
    return {'meta':{'format_version':'5.0','model_format':'bedrock','box_uv':False},'name':name,
        'model_identifier':name,'resolution':{'width':256,'height':256},'elements':elements,'groups':groups,
        'outliner':[nodes['root']],'textures':[{'name':'neutral_structure.png','id':'0','uuid':UUID('material'),
        'width':256,'height':256,'uv_width':256,'uv_height':256,'source':'data:image/png;base64,'+base64.b64encode(buf.getvalue()).decode()}],
        'animations':[],'credit':'Hyde v11 anatomy approved 2026-12-12; geometry review only, no runtime integration.'}

def geo(data,name,inverse=True):
    bones=[]
    for b in data['bones']:
        p=b['pivot']; v={'name':b['name'],'pivot':[-p[0],p[1],p[2]] if inverse else p,'cubes':[]}
        if b.get('parent'): v['parent']=b['parent']
        for c in b['cubes']:
            o,s,p,r=c['origin'],c['size'],c['pivot'],c['rotation']
            v['cubes'].append({'origin':[-o[0]-s[0],o[1],o[2]] if inverse else o,'size':s,
                'pivot':[-p[0],p[1],p[2]] if inverse else p,
                'rotation':[-r[0],-r[1],r[2]] if inverse else r,'uv':uv(c)})
        bones.append(v)
    return {'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':'geometry.'+name,
        'texture_width':256,'texture_height':256,'visible_bounds_width':8,'visible_bounds_height':5,'visible_bounds_offset':[0,1.5,0]},'bones':bones}]}

def write():
    im=atlas(); im.save(OUT/'neutral_structure.png')
    (OUT/'authored-anatomy.json').write_text(json.dumps(DATA,indent=2),encoding='utf8')
    states={key:posed(DATA,key) for key in ['rest','glide']}
    for key,data in states.items():
        name='hyde_v11' if key=='rest' else 'hyde_v11_glide_study'
        (OUT/(name+'.bbmodel')).write_text(json.dumps(bb(data,im,name),indent=2),encoding='utf8')
        (OUT/(name+'.geo.json')).write_text(json.dumps(geo(data,name),indent=2),encoding='utf8')
    views=[('lateral','rest',90,0),('frontal','rest',180,0),('traseira','rest',0,0),
           ('tres_quartos','rest',145,15),('superior_aberto','glide',180,90),('planagem','glide',145,26),
           ('cabeca','rest',145,10)]
    font=ImageFont.truetype('C:/Windows/Fonts/segoeui.ttf',20)
    for label,key,yaw,pitch in views:
        data=copy.deepcopy(states[key])
        if label=='cabeca':
            names={'head','jaw','ear_L','ear_R'}
            data['bones']=[dict(b,parent=None) for b in data['bones'] if b['name'] in names]
        view=render(geo(data,'preview',False),im,yaw=yaw,pitch=pitch,size=(1100,850))
        ImageDraw.Draw(view).text((24,22),'HYDE v11 / '+label+' / material neutro',(222,227,230),font=font)
        view.save(OUT/(label+'.png'))
    report={'cubes':sum(len(b['cubes']) for b in B),'bones':len(B),'poses':list(states),
        'runtime_files_changed':False,'final_texture':False}
    (OUT/'measurements.json').write_text(json.dumps(report,indent=2),encoding='utf8')
    print(json.dumps(report))

if __name__=='__main__': write()
