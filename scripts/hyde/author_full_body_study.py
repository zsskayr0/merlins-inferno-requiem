"""Complete Hyde body study with the approved v05 head copied verbatim in local space.

Body masses are explicitly chosen cubes, not a conversion of any rejected model.
No UI automation, Minecraft execution, runtime integration or new dependencies.
"""
from pathlib import Path
import copy,json,hashlib
import numpy as np
from PIL import Image,ImageDraw
import native_cube_io as io
from reference_renderer import transform,matrix_rotation

ROOT=Path(__file__).resolve().parents[2]
HEAD=ROOT/'docs/hyde/model/04_head/study_05'
OUT=ROOT/'docs/hyde/model/06_full_body/study_03'
OUT.mkdir(parents=True,exist_ok=True)
HEAD_OFFSET=np.array([0,18.5,-20.0])
APPROVED=json.loads((HEAD/'hyde_head_v05_closed.bbmodel').read_text(encoding='utf8'))
REGIONS={'coat':(64,32,80,48),'coat_top':(80,32,96,48),'coat_under':(64,48,80,64),
 'fringe':(48,32,64,48),'membrane':(64,0,96,32),'forearm':(96,0,104,16),
 'skin':(104,0,120,16),'claw_top':(96,16,112,32),'claw_side':(112,16,128,32),
 'tail_fur':(96,32,112,48),'tail_cross_fur':(112,32,128,48),
 'tail_coat':(80,48,96,64),'paw_top':(96,48,112,64),'limb_fringe':(112,48,128,64)}
B=[]
def bone(name,pivot,parent=None):
    b={'name':name,'pivot':pivot,'cubes':[]}
    if parent:b['parent']=parent
    B.append(b);return b
def cube(b,name,center,size,rot=(0,0,0),material='coat',why='',plane=None):
    q={'name':name,'origin':(np.array(center)-np.array(size)/2).tolist(),'size':size,
       'pivot':center,'rotation':list(rot),'material':material,'why':why}
    if plane:q['plane']=plane
    b['cubes'].append(q);return q

bone('root',[0,0,0])
thorax=bone('thorax',[0,22,-7],'root')
cube(thorax,'thoracic_mass',[0,20.5,-7.8],[15.8,14.6,21.0],(14,0,0),
  why='One deep anterior mass gives the sloped withers and broad bear-like chest, without separate shoulder armor or individual muscle blocks.')
cube(thorax,'thoracic_bevel',[0,21.0,-7.8],[11.8,11.8,20.4],io.euler(matrix_rotation((14,0,0))@matrix_rotation((0,0,45))),
  why='A second large rotated thoracic section bevels the same ribcage into an octagonal cross-section, shaping rounded withers instead of a rectangular slab; not a separate muscle or armor plate.')
waist=bone('waist',[0,17.8,5.0],'thorax')
cube(waist,'abdominal_section',[0,18.2,6.7],[11.3,10.8,14.0],(10,0,0),
  why='Reduced abdominal width and height create a clear waist and tucked belly between chest and pelvis.')
pelvis=bone('pelvis',[0,15.8,16.2],'waist')
cube(pelvis,'pelvic_mass',[0,15.4,17.8],[10.0,8.4,12.6],(8,0,0),
  why='Compact hip changes section and axis from the waist, receiving the folded hindlimbs and tail.')
neck=bone('neck',[0,23,-11.8],'thorax')
cube(neck,'cervical_transition',[0,22.4,-14.0],[12.0,9.0,13.5],(15,0,0),
  why='Broad inclined neck bridges the chest and the approved skull. Its width approaches the head width, following Gronckle continuity without an enlarged mane.')

# Preserve exact head cubes, UVs, rotations, alpha and relative pivots from approval.
elements={q['uuid']:q for q in APPROVED['elements']}
def import_head(node,parent):
    b=bone(node['name'],(np.array(node['origin'])+HEAD_OFFSET).tolist(),parent)
    for child in node['children']:
        if isinstance(child,dict):import_head(child,node['name']);continue
        e=elements[child];size=(np.array(e['to'])-e['from']).tolist()
        q={'name':e['name'],'origin':(np.array(e['from'])+HEAD_OFFSET).tolist(),'size':size,
          'pivot':(np.array(e['origin'])+HEAD_OFFSET).tolist(),'rotation':copy.deepcopy(e['rotation']),
          'material':'approved_head','why':e['comment'],
          'native_uv':{f:copy.deepcopy(v['uv']) for f,v in e['faces'].items() if v.get('texture') is not None},
          'approved_uuid':e['uuid']}
        zero=[i for i,v in enumerate(size) if abs(v)<1e-9]
        if zero:q['plane']='xyz'[zero[0]]
        b['cubes'].append(q)
for node in APPROVED['outliner']:import_head(node,'neck')

for s,side in [(1,'L'),(-1,'R')]:
    upper=bone('fore_upper_'+side,[s*6.3,23.0,-8.0],'thorax')
    cube(upper,'fore_upper_mass_'+side,[s*6.05,16.3,-10.3],[6.7,13.8,8.2],(-8,0,s*3),
      why='Single upper forelimb nests within the chest and widens the shoulder silhouette. It turns toward the elbow instead of adding a separate muscle plate.')
    lower=bone('fore_lower_'+side,[s*7.1,9.8,-10.7],'fore_upper_'+side)
    cube(lower,'forearm_'+side,[s*7.0,7.3,-12.7],[5.2,9.6,5.4],(15,0,s*-2),'forearm',
      why='Counter-angled forearm receives the elbow and advances the wrist. Fur-to-skin transition is painted on this same mass.')
    paw=bone('fore_paw_'+side,[s*7.4,2.2,-14.4],'fore_lower_'+side)
    cube(paw,'fore_palm_'+side,[s*7.2,1.82,-15.7],[6.8,2.2,8.0],(-9,0,0),material='skin',
      why='Broad mammalian load-bearing palm joins the wrist. Four toe divisions are painted, without a cube for each phalanx.')
    cube(paw,'fore_claw_fan_'+side,[s*7.2,.8,-20.7],[6.4,0,4.2],(-18,0,0),material='claw_top',plane='y',
      why='One alpha plane shows four straight angular claw tips from above, instead of eight crossed planes per paw.')
    cube(paw,'fore_claw_profile_'+side,[s*7.2,.8,-20.7],[0,1.3,4.2],material='claw_side',plane='x',
      why='Shared side contour gives thickness to the existing claw fan in profile; it does not create an extra toe.')
    thigh=bone('hind_upper_'+side,[s*5.4,17.7,18.6],'pelvis')
    cube(thigh,'propulsive_thigh_'+side,[s*6.2,12.2,16.3],[6.5,11.0,9.0],(24,0,s*-6),
      why='One folded haunch reaches forward into the knee, communicating propulsion while remaining integrated into the hip.')
    hock=bone('hind_lower_'+side,[s*6.5,9.2,13.7],'hind_upper_'+side)
    cube(hock,'hind_hock_'+side,[s*6.7,6.2,17.1],[3.7,8.8,4.6],(-26,0,s*3),'forearm',
      why='Counter-angle carries the shin back toward the heel; keeps a readable knee-hock chain rather than a rigid pillar.')
    hindpaw=bone('hind_paw_'+side,[s*6.8,2.1,18.0],'hind_lower_'+side)
    cube(hindpaw,'hind_palm_'+side,[s*6.8,1.7,15.9],[5.8,2.0,7.0],(-9,0,0),material='skin',
      why='Low hind palm receives the rearward hock at its heel and extends forward into a stable four-toed contact.')
    cube(hindpaw,'hind_claw_fan_'+side,[s*6.8,.75,11.2],[5.6,0,3.8],(-18,0,0),material='claw_top',plane='y',
      why='Four hind claw contours share one cutout plane, retaining pointed digits with restrained geometry.')
    cube(hindpaw,'hind_claw_profile_'+side,[s*6.8,.75,11.2],[0,1.2,3.8],material='claw_side',plane='x',
      why='Side silhouette of the same hind claw fan.')
    membrane=bone('patagium_'+side,[s*7.6,17,-5.0],'thorax')
    cube(membrane,'folded_patagium_'+side,[s*4.9,16.4,2.1],[0,3.4,13.0],(0,0,0),'membrane',plane='x',
      why='Folded anterior membrane reserve lies alongside the ribcage/waist. There is no attachment to pelvis or hindlimbs.')
    cube(thorax,'shoulder_fur_outline_'+side,[s*7.7,19.2,-6.7],[0,10.0,14.0],(12,0,s*3),'limb_fringe',plane='x',
      why='One restrained grouped fur edge per side softens the chest-to-waist contour; no mane, dorsal spines or individual hair cubes.')

parent='pelvis'
for name,center,size,pivot,rot in [
 ('tail_base',[0,13.7,25.0],[6.0,6.0,10.0],[0,14.5,20.5],[20,0,0]),
 ('tail_middle',[0,10.6,34.0],[5.2,5.4,12.0],[0,12.0,29.0],[10,0,0]),
 ('tail_sweep',[.3,9.6,44.5],[4.3,4.5,13.0],[0,9.6,39.0],[-8,0,0]),
 ('tail_tip',[.6,12.5,54.0],[2.6,3.4,10.0],[.3,10.5,50.0],[-25,0,0])]:
    b=bone(name,pivot,parent);parent=name
    cube(b,name,center,size,rot,material='tail_coat',why='Tapered consecutive tail section changes axis to form the long downward sweep and upturned tip from v11; no dorsal ornaments.')
    if name in ['tail_middle','tail_sweep']:
        w,h=(7.1,7.6) if name=='tail_middle' else (5.7,6.7)
        cube(b,name+'_fur_side',center,[0,h,size[2]+3.0],rot,'tail_fur',plane='x',
          why='One tapered sagittal fur cutout blends this tail section into its neighbour without a tuft cube or hard collar.')
        cube(b,name+'_fur_cross',center,[w,0,size[2]+3.0],rot,'tail_cross_fur',plane='y',
          why='One horizontal cutout supplies the same soft taper in three-quarter/top view; paired with the side cutout, not extra solid mass.')
cube(b,'tail_fur_tip',[.6,12.6,54.5],[0,6.0,12.0],(-25,0,0),'tail_fur',plane='x',
  why='One soft cutout extends the existing tail tip fur silhouette without building individual tufts as cubes.')

POSES={'rest':{},'run':{'fore_upper_L':[-30,0,0],'fore_upper_R':[25,0,0],
 'fore_lower_L':[17,0,0],'fore_lower_R':[-15,0,0],
 'hind_upper_L':[25,0,0],'hind_upper_R':[-28,0,0],'hind_lower_L':[-15,0,0],'hind_lower_R':[20,0,0]},
 'glide':{'fore_upper_L':[0,0,80],'fore_upper_R':[0,0,-80],
 'fore_lower_L':[-6,0,4],'fore_lower_R':[-6,0,-4],
 'hind_upper_L':[-49,0,-6],'hind_upper_R':[-49,0,6],
 'hind_lower_L':[16,0,0],'hind_lower_R':[16,0,0],
 'neck':[-4,0,0],'head':[4,0,0]}}

def uv_for(q):
    if 'native_uv' in q:return q['native_uv']
    faces=list(io.FACES)
    # GeckoLib's native entityCutoutNoCull already renders a quad from both sides.
    # Two coincident faces produce directional-light z-fighting at zero thickness.
    # Approved head UV/face data returns above and is deliberately untouched.
    if q.get('plane'):faces={'x':['east'],'y':['up'],'z':['north']}[q['plane']]
    result={}
    for f in faces:
        material=q['material']
        if material=='coat':material='coat_top' if f=='up' else ('coat_under' if f=='down' else 'coat')
        if material=='skin' and f=='up':material='paw_top'
        rect=list(REGIONS[material])
        if material=='claw_top':rect=[rect[0],rect[3],rect[2],rect[1]]
        if q['name'].endswith('_R') and material in ['membrane','fringe']:rect=[rect[2],rect[1],rect[0],rect[3]]
        if q.get('plane')=='x' and f=='west':rect=[rect[2],rect[1],rect[0],rect[3]]
        if q.get('plane')=='y' and f=='down':rect=[rect[0],rect[3],rect[2],rect[1]]
        if q.get('plane')=='z' and f=='south':rect=[rect[2],rect[1],rect[0],rect[3]]
        if f in ['north','south','east','west']:rect=[rect[2],rect[1],rect[0],rect[3]]
        else:rect=[rect[0],rect[3],rect[2],rect[1]]
        result[f]=rect
    return result
io.uv_for=uv_for

def paint():
    im=Image.new('RGBA',(128,64));im.paste(Image.open(HEAD/'hyde_head_preliminary.png'),(0,0));d=ImageDraw.Draw(im)
    # Every original head texel is preserved. New body material fields occupy the right tile.
    # Explicit tapered locks rather than closed camouflage islands. Shared tones
    # cross the shoulder/wrist joints; the highlights stay on the dorsal planes.
    locks=[(0,0,9),(8,1,7),(3,4,10),(0,8,7),(8,9,7),(1,12,9)]
    for name,base,light,shadow in [('coat',(39,42,49),(47,50,57),(34,37,44)),
      ('coat_top',(45,48,55),(55,58,66),(40,43,50)),('coat_under',(29,32,39),(35,38,45),(25,28,35)),
      ('tail_coat',(39,42,49),(49,52,59),(34,37,44))]:
        u,v,x,y=REGIONS[name];d.rectangle((u,v,x-1,y-1),fill=(*base,255))
        for a,b,length in locks:
            d.polygon([(u+a,v+b),(u+min(a+2,15),v+b),(u+min(a+5,15),v+min(b+1,15)),
              (u+min(a+length,15),v+min(b+3,15)),(u+min(a+4,15),v+min(b+2,15)),(u+a,v+min(b+1,15))],fill=(*light,255))
            d.line([(u+a,v+min(b+2,15)),(u+min(a+3,15),v+min(b+2,15)),(u+min(a+length-1,15),v+min(b+4,15))],fill=(*shadow,255),width=1)
    d.rectangle((96,0,103,15),fill=(39,42,49,255))
    for a,b,end in [(0,0,5),(3,1,7),(6,0,4),(1,7,12),(5,8,15)]:
        d.line([(96+a,b),(96+a,b+2),(96+min(a+1,7),end)],fill=(48,51,58,255))
        if a>0:d.line([(95+a,b+1),(95+a,end-1)],fill=(34,37,44,255))
    d.rectangle((104,0,119,15),fill=(38,41,47,255))
    for x,top in [(107,5),(111,4),(115,6)]:d.line([(x,top),(x,13)],fill=(25,28,34,255))
    for x,y in [(105,2),(110,1),(115,3),(108,9),(113,11)]:d.line([(x,y),(x+2,y)],fill=(48,51,57,255))
    u,v,_,_=REGIONS['paw_top'];d.rectangle((u,v,u+15,v+15),fill=(38,41,47,255))
    # Fur at the heel tapers between exposed toes, without a horizontal cuff.
    for a,b,end in [(0,9,3),(4,11,5),(8,10,2),(12,12,4)]:
        d.polygon([(u+a,v+15),(u+a+3,v+15),(u+a+2,v+b),(u+a+1,v+end),(u+a,v+b)],fill=(45,48,55,255))
        d.line([(u+a+1,v+14),(u+a+1,v+b)],fill=(56,59,66,255))
    for x in [3,7,11]:d.line([(u+x,v+1),(u+x,v+7)],fill=(24,27,33,255))
    u,v=64,0
    outline=[(0,31),(31,31),(31,25),(30,20),(31,12),(28,15),(25,16),(22,14),(20,0),(17,5),(14,7),(10,6),(6,3),(0,0)]
    d.polygon([(u+a,v+b) for a,b in outline],fill=(53,31,45,255))
    for line in [[(2,30),(13,16),(19,1)],[(3,29),(22,19),(30,10)],[(2,26),(6,16),(7,8)]]:
        d.line([(u+a,v+b) for a,b in line],fill=(76,43,59,255),width=1)
    # Four pointed claws in one alpha fan; their individual widths stay coarse and readable.
    for x,tip in [(96,3),(100,0),(104,1),(108,4)]:
        d.polygon([(x,31),(x+2,31),(x+2,23),(x+1,16+tip),(x,24)],fill=(63,66,73,255))
        d.line([(x+1,29),(x+1,19+tip)],fill=(111,113,120,255))
    d.polygon([(112,31),(127,17),(126,24),(122,29)],fill=(63,66,73,255));d.line([(112,31),(127,17)],fill=(111,113,120,255))
    # Complementary soft envelopes. The sparse ragged tips point along the tail,
    # not perpendicular like spines. Root areas remain opaque and overlap solids.
    for name in ['tail_fur','tail_cross_fur']:
        u,v,_,_=REGIONS[name]
        outline=[(0,3),(4,2),(7,4),(10,4),(9,5),(13,6),(12,7),(15,8),
          (13,9),(14,10),(10,11),(11,12),(7,12),(5,14),(0,13)]
        d.polygon([(u+a,v+b) for a,b in outline],fill=(40,43,50,255))
        for a,b,length in [(1,4,6),(0,9,8),(4,7,8),(2,12,6)]:
            d.line([(u+a,v+b),(u+a+length-2,v+b),(u+a+length,v+b+1)],fill=(52,55,63,255))
    u,v,_,_=REGIONS['limb_fringe']
    d.polygon([(0+u,0+v),(15+u,0+v),(15+u,8+v),(13+u,11+v),(13+u,8+v),(10+u,14+v),
      (10+u,10+v),(7+u,15+v),(7+u,11+v),(4+u,13+v),(4+u,9+v),(0+u,10+v)],fill=(39,42,49,255))
    for a,b,c in [(1,3,7),(5,2,10),(9,1,9),(12,3,7)]:d.line([(u+a,v+b),(u+a+1,v+c)],fill=(50,53,60,255))
    neutral=Image.new('RGBA',(128,64));neutral.paste(Image.open(HEAD/'hyde_head_neutral.png'),(0,0));na=np.array(im)
    for name,(u,v,x,y) in REGIONS.items():
        if u<64:continue
        na[v:y,u:x,:3]=(150,159,164) if name=='membrane' else (128,139,148)
        if name=='tail_fur':na[v:y,u:x,:3]=(163,169,174)
    gray=np.array(neutral);gray[:,64:]=na[:,64:];neutral=Image.fromarray(gray)
    emission=Image.new('RGBA',(128,64));emission.paste(Image.open(HEAD/'hyde_head_emissive_mask.png'),(0,0))
    return im,neutral,emission

def matrices(pose):
    result={}
    for b in B:result[b['name']]=result.get(b.get('parent'),np.eye(4))@transform(b['pivot'],pose.get(b['name'],[0,0,0]))
    return result

def state(key):
    if key=='rest':return copy.deepcopy(B)
    out=copy.deepcopy(B);mats=matrices(POSES[key])
    for b in out:
        m=mats[b['name']];b['pivot']=(m@np.array([*b['pivot'],1]))[:3].tolist()
        for q in b['cubes']:
            if key=='glide' and b['name'].startswith('patagium_'):
                s=1 if b['name'].endswith('L') else -1
                q.update(name='open_patagium_'+b['name'][-1],origin=[5.65 if s==1 else -29.4,17.1,-16.0],
                  size=[23.75,0,30.0],pivot=[s*5.65,17.1,-1.0],rotation=[0,0,s*5.5],plane='y')
            cm=m@transform(q['pivot'],q['rotation']);center=cm@np.array([*(np.array(q['origin'])+np.array(q['size'])/2),1])
            q['origin']=(center[:3]-np.array(q['size'])/2).tolist();q['pivot']=center[:3].tolist();q['rotation']=io.euler(cm[:3,:3])
    return out

def frame(bones,yaw,pitch):
    cam=matrix_rotation((pitch,0,0))@matrix_rotation((0,yaw,0))
    projected=np.vstack([io.points(q) for b in bones for q in b['cubes']])@cam.T
    return (cam.T@((projected.min(0)+projected.max(0))/2)).tolist()

def main():
    tex,neutral,emission=paint()
    for image,name in [(tex,'hyde_full_preliminary'),(neutral,'hyde_full_neutral'),(emission,'hyde_full_emissive_mask')]:image.save(OUT/(name+'.png'))
    states={key:state(key) for key in POSES}
    for key in POSES:
        name='hyde_full_'+key;bb,geo=io.serialize(states[key],tex,name)
        bb['textures'][0]['name']='hyde_full_preliminary.png';bb['credit']='Complete Hyde body study. Approved head v05 preserved; body awaits review, no runtime integration.'
        (OUT/(name+'.bbmodel')).write_text(json.dumps(bb,indent=2),encoding='utf8')
        (OUT/(name+'.geo.json')).write_text(json.dumps(geo,indent=2),encoding='utf8')
    views=[('tres_quartos',145,16,'rest','Repouso | criatura completa'),('lateral',90,0,'rest','Perfil | anatomia corporal'),
      ('frontal',180,0,'rest','Frontal'),('traseira',0,0,'rest','Traseira'),
      ('corrida',145,16,'run','Corrida | estudo estatico'),('planagem',145,24,'glide','Planagem | posteriores livres'),
      ('superior_aberto',180,90,'glide','Superior | membranas anteriores abertas'),('escala',90,0,'rest','Escala indicativa | jogador 1,80 m')]
    for mode,image in [('preliminary',tex),('neutral',neutral)]:
        (OUT/mode).mkdir(exist_ok=True)
        for label,yaw,pitch,key,title in views:
            center=(0,16,3) if label=='escala' else frame(states[key],yaw,pitch)
            scale=10.6 if label=='escala' else (8.7 if pitch==90 else 12.4)
            io.render(states[key],image,yaw,pitch,size=(1200,900),scale=scale,center=center,label=title,
              neutral=mode=='neutral',comparison=label=='escala',heading='HYDE / CRIATURA COMPLETA').save(OUT/mode/(label+'.png'))
        sheet=Image.new('RGB',(1800,1800),(230,232,230))
        for i,(label,*_) in enumerate(views):
            tile=Image.open(OUT/mode/(label+'.png')).resize((600,450),Image.Resampling.LANCZOS);sheet.paste(tile,((i%3)*600,(i//3)*450))
        sheet.crop((0,0,1800,1350)).save(OUT/('prancha_'+mode+'.png'))
    io.render(states['rest'],tex,145,16,size=(1400,1000),scale=17,center=frame(states['rest'],145,16),
      label='Estudo corporal | cabeca aprovada v05',heading='HYDE / CRIATURA COMPLETA').save(OUT/'preview.png')
    cubes=[q for b in B for q in b['cubes']]
    report={'elements':len(cubes),'solid_cubes':sum(not q.get('plane') for q in cubes),'planes':sum(bool(q.get('plane')) for q in cubes),
      'head_elements_preserved':len(APPROVED['elements']),'body_elements':len(cubes)-len(APPROVED['elements']),
      'bones':len(B),'meshes':0,'texture_size':[128,64],'head_translation':HEAD_OFFSET.tolist(),'runtime_integration':False}
    (OUT/'measurements.json').write_text(json.dumps(report,indent=2),encoding='utf8')
    (OUT/'authored-body.json').write_text(json.dumps({'bones':B,'poses':POSES,'regions':REGIONS,'head_offset':HEAD_OFFSET.tolist(),
      'approved_head_path':str((HEAD/'hyde_head_v05_closed.bbmodel').relative_to(ROOT)),
      'approved_head_sha256':hashlib.sha256((HEAD/'hyde_head_v05_closed.bbmodel').read_bytes()).hexdigest(),
      'concept_v11_sha256':hashlib.sha256((ROOT/'docs/hyde/concept/03a/hyde-concept-v11-basalt-organic.png').read_bytes()).hexdigest()},indent=2),encoding='utf8')
    print(json.dumps(report))

if __name__=='__main__':main()
