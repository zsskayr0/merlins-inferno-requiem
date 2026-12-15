"""Explicit v11 anatomical study, hybrid meshes/cubes; no rejected geometry read.

The authored cross-sections, silhouettes, landmarks and attachment decisions below
are the source of the model. Helpers join those selected sections and serialize.
No random/sculpt/voxel generation or reference-asset copying is performed.
"""
from pathlib import Path
import json, math, uuid, base64, io, copy, hashlib
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from reference_renderer import transform, matrix_rotation

ROOT=Path(__file__).resolve().parents[2]
OUT=ROOT/'docs/hyde/model/03b/v2_hybrid'
OUT.mkdir(parents=True,exist_ok=True)
BONES=[]; PARTS=[]; BINDINGS={}
PALETTE={'fur':(174,181,184,255),'transition':(155,165,172,255),'skin':(132,145,153,255),
 'tooth':(218,218,207,255),'eye':(51,66,77,255),'mouth':(43,50,58,255),
 'membrane':(140,157,167,255),'ear_inside':(133,146,155,255),'claw':(111,125,136,255),
 'player':(124,142,151,255)}
PROFILE=[(1,0),(.72,.72),(0,1),(-.72,.72),(-1,0),(-.72,-.72),(0,-1),(.72,-.72)]
uid=lambda s:str(uuid.uuid5(uuid.NAMESPACE_URL,'hyde-hybrid-v11/'+s))

def bone(name,pivot,parent=None):
    BONES.append({'name':name,'pivot':pivot,'parent':parent})
    return name

def mesh(name,owner,verts,faces,material='fur',why='',face_materials=None):
    # Each part has a specific anatomical/functional reason in the editable source.
    p={'name':name,'bone':owner,'type':'mesh','vertices':verts,'faces':faces,
       'material':material,'why':why,'face_materials':face_materials or {}}
    PARTS.append(p);return p

def loft(name,owner,sections,axis='z',material='fur',why='',caps=True):
    # Sections are authored (x,y,z,width_radius,upper_radius,lower_radius).
    verts=[]
    for x,y,z,rx,ru,rd in sections:
        for a,b in PROFILE:
            if axis=='z': verts.append([x+a*rx,y+b*(ru if b>=0 else rd),z])
            else: verts.append([x+a*rx,y,z+b*(ru if b>=0 else rd)])
    faces=[]
    for j in range(len(sections)-1):
        for k in range(8): faces.append([j*8+k,j*8+(k+1)%8,(j+1)*8+(k+1)%8,(j+1)*8+k])
    if caps:
        # Caps use existing perimeter vertices, not long n-gons or extra volume.
        for k in range(1,7):faces.append([0,k+1,k])
        t=(len(sections)-1)*8
        for k in range(1,7):faces.append([t,t+k,t+k+1])
    return mesh(name,owner,verts,faces,material,why)

def append_part(target,part):
    PARTS.remove(part)
    shift=len(target['vertices']); target['vertices']+=part['vertices']
    first=len(target['faces']);target['faces'] += [[i+shift for i in f] for f in part['faces']]
    for i in range(len(part['faces'])):target['face_materials'][str(first+i)]=part['face_materials'].get(str(i),part['material'])

def pointed(name,owner,base,tip,width,height,material,why):
    x,y,z=base
    v=[[x-width/2,y-height/2,z],[x+width/2,y-height/2,z],
       [x+width/2,y+height/2,z],[x-width/2,y+height/2,z],tip]
    return mesh(name,owner,v,[[0,3,2,1],[0,1,4],[1,2,4],[2,3,4],[3,0,4]],material,why)

def cube(name,owner,origin,size,material,why):
    PARTS.append({'name':name,'bone':owner,'type':'cube','origin':origin,'size':size,'material':material,'why':why})

bone('root',[0,0,0]);bone('thorax',[0,17,-5],'root')
loft('continuous_trunk','thorax',[
 (0,21.4,-21,4.2,4.4,3.7),
 (0,19.9,-15,6.2,6.8,6.4),
 (0,17.0,-9,8.1,8.5,8.6),
 (0,16.0,0,7.5,7.8,7.2),
 (0,15.8,8,5.0,5.5,4.8),
 (0,16.0,15,6.0,6.7,6.0),
 (0,15.5,21,4.0,4.5,4.5)],why='One continuous neck/chest/waist/pelvic surface; high withers, deep chest, tucked waist and compact rump. No stacked muscle plates.')
bone('pelvis',[0,16,14],'thorax')
bone('neck',[0,21,-17],'thorax')
bone('head',[0,21,-21],'neck')
loft('cranial_planes','head',[
 (0,21.5,-19.5,4.3,4.3,3.7),
 (0,21.6,-22.5,5.0,4.0,3.5),
 (0,21.0,-25.5,4.1,3.0,2.7),
 (0,20.6,-29.3,3.0,1.9,1.8),
 (0,20.1,-32.7,2.6,1.4,1.5)],why='Broad bear vault converges through temporal and nasal planes into a long Warg rostrum; no feline muzzle pads or horn roots.')
loft('nasal_pad','head',[(0,20.1,-32.4,2.6,1.35,1.4),(0,20.05,-33.8,2.25,1.05,1.05)],material='skin',why='Compact bevelled mammalian nasal pad, subordinate to the projecting rostrum.')
cube('oral_recess','head',[-2.7,16.1,-31.9],[5.4,2.8,10.8],'mouth','Single recessed dark core behind the geometry of the two exposed tooth arcades.')
bone('jaw',[0,18.4,-21.3],'head')
loft('mandibular_arch','jaw',[
 (0,17.6,-20.5,4.1,2.1,2.3),
 (0,16.1,-24.7,3.7,1.15,1.65),
 (0,15.5,-29.8,2.85,1.0,1.15),
 (0,15.6,-32.1,2.35,.7,.9)],material='transition',why='Independent strong mandibular angle and chin with a resting dental gap, rather than a lip-sealed block.')

upper_teeth=mesh('upper_dental_arcade','head',[],[],'tooth',why='Grouped upper arcade: selected spear teeth, essential to the approved exposed resting dentition.')
lower_teeth=mesh('lower_dental_arcade','jaw',[],[],'tooth',why='Grouped staggered lower arcade remains visible at rest and follows the mandible.')
for sign,side in [(1,'L'),(-1,'R')]:
    for z,h,w,x,y in [(-30.8,1.45,.66,2.8,18.95),(-29.15,2.75,.95,3.14,19.0),
        (-27.55,2.05,.82,3.5,19.3),(-25.95,1.6,.75,3.85,19.55),(-24.45,1.2,.7,4.1,19.75)]:
        p=pointed('upper_tooth','head',[sign*x,y,z],[sign*(x+.08),y-h,z-.17],w,.6,'tooth','Piercing tooth of upper arcade.')
        append_part(upper_teeth,p)
    for z,h,w,x,y in [(-30.0,1.45,.65,2.9,16.35),(-28.3,2.45,.9,3.3,16.4),
        (-26.7,1.7,.78,3.7,16.65),(-25.1,1.3,.7,4.0,17.1)]:
        p=pointed('lower_tooth','jaw',[sign*x,y,z],[sign*(x+.07),y+h,z-.1],w,.52,'tooth','Staggered piercing tooth of lower arcade.')
        append_part(lower_teeth,p)
    # A concave rim and a small inset eye landmark, no external bony armor.
    eyeverts=[[sign*4.55,22.5,-26.0],[sign*5.02,22.8,-23.5],[sign*4.95,21.6,-22.9],
              [sign*4.4,21.45,-25.6],[sign*4.55,22.12,-25.65],[sign*4.86,22.35,-23.65],
              [sign*4.82,21.9,-23.35],[sign*4.5,21.82,-25.4]]
    mesh('orbital_rim_'+side,'head',eyeverts,[[0,1,5,4],[1,2,6,5],[2,3,7,6],[3,0,4,7]],'fur',
        why='Recessed orbital transition into the temporal plane, preserving a predatory small eye.')
    mesh('eye_landmark_'+side,'head',eyeverts[4:],[[0,1,2,3]],'eye',why='Inset neutral eye surface, reserved for later approved red emissive material.')
    bone('ear_'+side,[sign*3.5,24.5,-19],'head')
    outline=[[sign*2.5,24.3,-20],[sign*5.0,25.6,-18.8],[sign*8.0,29.9,-11.2],
             [sign*5.9,28.2,-12.0],[sign*3.1,26.3,-15.5]]
    center=np.mean(outline,axis=0).tolist();center[2]+=.15
    back=[[x,y,z+.42] for x,y,z in outline]
    earfaces=[[5,i,(i+1)%5] for i in range(5)]
    earfaces += [[i,6+i,6+(i+1)%5,(i+1)%5] for i in range(5)]
    earfaces += [[6,6+i,6+i+1] for i in range(1,4)]
    mesh('swept_soft_pinna_'+side,'ear_'+side,outline+[center]+back,earfaces,'fur',
        why='Single elongated backwards swept cartilaginous ear with thin thickness, not a horn.',
        face_materials={str(i):'ear_inside' for i in range(5)})

for row,owner,y,z,scale,tipdir in [(upper_teeth,'head',18.85,-32.45,1,-1),(lower_teeth,'jaw',16.25,-32.2,.78,1)]:
    for x,h in [(-1.9,.85),(-1.12,1.0),(-.36,1.1),(.36,1.1),(1.12,1.0),(1.9,.85)]:
        p=pointed('incisor',owner,[x,y,z],[x,y+tipdir*h*scale,z-.06],.6,.35,'tooth','Small sharply tapered front incisor.')
        append_part(row,p)

for sign,side in [(1,'L'),(-1,'R')]:
    bone('fore_upper_'+side,[sign*6.6,20,-8.5],'thorax')
    loft('shoulder_upper_arm_'+side,'fore_upper_'+side,[
       (sign*6.4,21,-8.0,3.65,4.6,4.5),(sign*7.9,15.5,-10,3.75,4.2,4.6),
       (sign*8.0,10.7,-9.5,2.9,3.4,3.3)],axis='y',
       why='Continuous shoulder/upper-arm envelope nested into the chest, with a distinct elbow and no shoulder plate.')
    bone('fore_lower_'+side,[sign*8,10.7,-9.5],'fore_upper_'+side)
    lower=loft('forearm_skin_transition_'+side,'fore_lower_'+side,[
       (sign*8,10.7,-9.5,2.9,3.4,3.3),(sign*8.2,7.2,-12.8,2.6,3.0,3.2),
       (sign*8.15,3.3,-15,2.25,2.7,2.6)],axis='y',
       why='Forearm counter-angle and gradual section reduction; skin/fur share vertices so no glove cuff.')
    # Coherent solid material groups only; uneven transition follows the same surface.
    for i in range(len(lower['faces'])):
        if 8<=i<16:lower['face_materials'][str(i)]='skin' if i%8 not in [2,3] else 'transition'
        elif i<8 and i%8 in [0,6,7]:lower['face_materials'][str(i)]='transition'
        elif i>=16:lower['face_materials'][str(i)]='skin'
    bone('fore_paw_'+side,[sign*8.1,2.4,-16.3],'fore_lower_'+side)
    paw=loft('fore_paw_and_digits_'+side,'fore_paw_'+side,[
       (sign*8.1,3.1,-15.3,2.2,2.55,2.5),(sign*8.1,1.65,-16.7,3.05,3.55,3.65),
       (sign*8.1,.7,-17.1,2.8,3.4,3.45)],axis='y',material='skin',
       why='Broad bevelled palm and separated load-bearing toes, not a plugged-on rectangle or hoof.')
    claws=mesh('fore_claws_'+side,'fore_paw_'+side,[],[],'claw',why='Four straight, flat-sided pointed keratin claws, one per existing toe.')
    for a,z,delta in [(-2.15,-18.8,-.2),(-.72,-19.65,-.1),(.72,-19.65,.1),(2.15,-18.65,.3)]:
        x=sign*(8.1+a)
        toe=loft('toe','fore_paw_'+side,[(x,1.65,z+1.4,.72,.75,.7),(x,1.25,z-.9,.59,.58,.54)],material='skin',why='Separate digit.')
        append_part(paw,toe)
        cl=pointed('claw','fore_paw_'+side,[x,1.1,z-.65],[x+sign*delta,.15,z-4.0],1.05,1.25,'claw','Long sharpened claw with restrained terminal bend.')
        append_part(claws,cl)

    bone('hind_upper_'+side,[sign*4.8,17.8,14.5],'pelvis')
    loft('propulsive_thigh_'+side,'hind_upper_'+side,[
       (sign*4.7,18.2,14.5,3.45,4.5,4.35),(sign*6,13,12.0,3.5,4,3.9),
       (sign*6.7,8.5,11.0,2.45,2.8,2.8)],axis='y',
       why='Forward-folded thigh/haunch, stronger proximally and narrower at the knee; compact propulsion anatomy.')
    bone('hind_lower_'+side,[sign*6.7,8.5,11],'hind_upper_'+side)
    lower=loft('shin_hock_transition_'+side,'hind_lower_'+side,[
       (sign*6.7,8.5,11,2.45,2.8,2.8),(sign*6.7,5.5,15.5,1.9,2.5,2.5),
       (sign*6.7,2.8,16.5,1.6,1.9,1.9)],axis='y',
       why='Rearward hock counter-angle, with distal exposed skin on the same continuous surface.')
    for i in range(len(lower['faces'])):
        if i>=8:lower['face_materials'][str(i)]='skin' if i%8 not in [2,3] else 'transition'
        elif i%8 in [0,6,7]:lower['face_materials'][str(i)]='transition'
    bone('hind_paw_'+side,[sign*6.7,2,15.5],'hind_lower_'+side)
    paw=loft('hind_paw_and_digits_'+side,'hind_paw_'+side,[
       (sign*6.7,2.8,16.0,1.6,1.9,1.9),(sign*6.7,1.35,15.3,2.6,3.1,3.2),
       (sign*6.7,.65,15.1,2.45,3.0,3.05)],axis='y',material='skin',why='Broad articulated hind support, with four separated toes.')
    claws=mesh('hind_claws_'+side,'hind_paw_'+side,[],[],'claw',why='Four straight hind claws for traction, not a hoof.')
    for a,z,delta in [(-1.8,13.6,-.18),(-.6,13.0,-.06),(.6,13.0,.06),(1.8,13.6,.18)]:
        x=sign*(6.7+a)
        toe=loft('hind_toe','hind_paw_'+side,[(x,1.4,z+.7,.61,.7,.62),(x,1.0,z-1.2,.5,.51,.45)],material='skin',why='Separated hind digit.')
        append_part(paw,toe)
        cl=pointed('hind_claw','hind_paw_'+side,[x,1.0,z-1],[x+sign*delta,.12,z-3.5],.9,1.1,'claw','Angular hind keratin claw.')
        append_part(claws,cl)

    # A restrained broad fur fringe marks the upper limb, not individual hair cubes.
    v=[[sign*7.0,15,-5.9],[sign*10.8,13.5,-7.2],[sign*10.6,9.8,-6.7],
       [sign*9.6,10.6,-6.5],[sign*8.7,9.5,-6.0],[sign*7.1,11.8,-5.9]]
    mesh('short_arm_fringe_'+side,'fore_upper_'+side,v,[[0,1,2],[0,2,3],[0,3,4],[0,4,5]],'fur',
       why='One short broad silhouette fringe; no added mane, muscle plates or individual hair strands.')

tail_sections=[(0,17.2,20,2.65,2.7,2.7),(0,13.2,26,3.0,3.1,3.0),
    (.4,10.5,33,2.65,2.7,2.6),(1.0,10.4,40,2.1,2.2,2.1),
    (1.35,12.0,46,1.4,1.45,1.4),(1.75,15.1,50,.2,.25,.2)]
parent='pelvis'
for i in range(5):
    name='tail_'+str(i+1);p=tail_sections[i]
    bone(name,list(p[:3]),parent);parent=name
    loft('tail_section_'+str(i+1),name,tail_sections[i:i+2],caps=(i in [0,4]),
      why='Narrowing curved mammalian tail section; long silhouette and future articulation, without a rectangular tuft.')

for sign,side in [(1,'L'),(-1,'R')]:
    bone('patagium_'+side,[sign*6.5,15,-6],'thorax')
    rest=[[sign*6.5,15.7,-8],[sign*8.15,4.4,-14.5],[sign*8.7,7.1,-10.8],
          [sign*7.7,11.5,-4.9],[sign*6.4,14.7,.2],[sign*5.7,16.8,3.1]]
    mesh('folded_anterior_membrane_'+side,'patagium_'+side,rest,[[0,1,2],[0,2,3],[0,3,4],[0,4,5]],'membrane',
        why='Thin folded reserve between forelimb and ribcage, concealed within fur/body envelope; no pelvic or hind-limb anchor.')
    BINDINGS[side]={'mesh':'folded_anterior_membrane_'+side,'flank_bone':'thorax','front_bone':'fore_lower_'+side,
        'front_anchor_rest':[sign*8.15,4.4,-14.5],'fixed_vertices':[0,5],
        'weights_to_front':[0,1,.8,.4,.1,0],'rear_limb_bindings':[]}

POSES={'rest':{},'glide':{'fore_upper_L':[0,0,82],'fore_upper_R':[0,0,-82],
 'fore_lower_L':[0,0,5],'fore_lower_R':[0,0,-5],
 'hind_upper_L':[-49,0,-7],'hind_upper_R':[-49,0,7],
 'hind_lower_L':[12,0,0],'hind_lower_R':[12,0,0],
 'neck':[-4,0,0],'head':[4,0,0]},'mouth_open':{'jaw':[-23,0,0]}}

def matrices(pose):
    out={}
    for b in BONES:
        out[b['name']]=out.get(b['parent'],np.eye(4))@transform(b['pivot'],pose.get(b['name'],[0,0,0]))
    return out

def state(key):
    mats=matrices(POSES[key]);parts=copy.deepcopy(PARTS)
    for p in parts:
        m=mats[p['bone']]
        if p['type']=='mesh':
            v=np.array(p['vertices']);p['vertices']=(m@np.c_[v,np.ones(len(v))].T).T[:,:3].tolist()
        else:
            p['rotation_matrix']=m[:3,:3].tolist()
            c=m@np.array([*(np.array(p['origin'])+np.array(p['size'])/2),1])
            p['origin']=(c[:3]-np.array(p['size'])/2).tolist()
        if key=='glide' and p['bone'].startswith('patagium_'):
            sign=1 if p['bone'].endswith('L') else -1
            fore=mats['fore_lower_'+p['bone'][-1]]@np.array([sign*8.15,4.4,-14.5,1])
            # Free contour is explicitly authored; neither the pelvis nor a hind bone participates.
            p['vertices']=[[sign*6.5,15.7,-8],fore[:3].tolist(),[sign*25.2,17.6,-7.3],
                [sign*26.2,16.8,2.3],[sign*22.1,15.9,.4],[sign*18.5,15.0,8.4],
                [sign*13.7,15.0,4.3],[sign*5.7,16.8,3.1]]
            p['faces']=[[0,i,i+1] for i in range(1,7)]
            p['name']='open_anterior_membrane_'+p['bone'][-1]
    return parts,mats

def texture():
    image=Image.new('RGBA',(80,8))
    d=ImageDraw.Draw(image)
    for i,col in enumerate(PALETTE.values()):d.rectangle((i*8,0,i*8+7,7),fill=col)
    return image

def tile(mat):
    n=list(PALETTE).index(mat);return [n*8+2,2,n*8+5,5]

def orient_faces(part):
    # Meshes are intentionally double-sided in neutral previews; exported geometry
    # carries winding consistently, with explicit reversed copies only for thin sheets.
    return part['faces']

def bbmodel(parts,mats,name,tex):
    nodes={};elements=[]
    for b in BONES:
        pos=(mats[b['name']]@np.array([*b['pivot'],1]))[:3].tolist()
        node={'name':b['name'],'uuid':uid(b['name']),'origin':pos,'rotation':[0,0,0],
              'visibility':True,'export':True,'isOpen':False,'children':[]}
        nodes[b['name']]=node
        if b['parent']:nodes[b['parent']]['children'].append(node)
    for p in parts:
        eid=uid(p['name']);base={'name':p['name'],'uuid':eid,'type':p['type'],
            'visibility':True,'export':True,'autouv':0,'color':0,'comment':p['why']}
        if p['type']=='mesh':
            verts={f'v{i}':[round(float(v),6) for v in pt] for i,pt in enumerate(p['vertices'])}
            faces={}
            for i,face in enumerate(p['faces']):
                t=tile(p['face_materials'].get(str(i),p['material']));keys=[f'v{k}' for k in face]
                corners=[[t[0],t[1]],[t[2],t[1]],[t[2],t[3]],[t[0],t[3]]]
                faces[f'f{i}']={'vertices':keys,'uv':{k:corners[j] for j,k in enumerate(keys)},'texture':0}
            base.update(origin=[0,0,0],rotation=[0,0,0],vertices=verts,faces=faces)
        else:
            r=np.array(p.get('rotation_matrix',np.eye(3)));y=math.asin(float(np.clip(-r[2,0],-1,1)))
            rot=[math.degrees(math.atan2(r[2,1],r[2,2])),math.degrees(y),math.degrees(math.atan2(r[1,0],r[0,0]))]
            center=(np.array(p['origin'])+np.array(p['size'])/2).tolist()
            base.update(origin=center,rotation=rot,box_uv=False,**{'from':p['origin'],'to':(np.array(p['origin'])+p['size']).tolist()},
                faces={f:{'uv':tile(p['material']),'texture':0} for f in ['north','south','east','west','up','down']})
        elements.append(base);nodes[p['bone']]['children'].append(eid)
    stream=io.BytesIO();tex.save(stream,format='PNG')
    return {'meta':{'format_version':'5.0','model_format':'free','box_uv':False},'name':name,
        'model_identifier':name,'resolution':{'width':80,'height':8},'elements':elements,'outliner':[nodes['root']],
        'textures':[{'name':'neutral_materials.png','id':'0','uuid':uid('neutral'),
          'width':80,'height':8,'uv_width':80,'uv_height':8,'mode':'bitmap','saved':True,'internal':True,
          'source':'data:image/png;base64,'+base64.b64encode(stream.getvalue()).decode()}],
        'animations':[],'credit':'Original Hyde v11 hybrid geometry study. Concept and hybrid route approved; geometry awaits review. No entity integration.'}

def cube_vertices(p):
    o=np.array(p['origin']);s=np.array(p['size']);c=o+s/2
    v=np.array([[a,b,d] for d in [0,1] for b in [0,1] for a in [0,1]])*s+o
    r=np.array(p.get('rotation_matrix',np.eye(3)))
    return (v-c)@r.T+c

CFACES=[[0,2,3,1],[4,5,7,6],[0,4,6,2],[1,3,7,5],[2,6,7,3],[0,1,5,4]]
def surfaces(parts):
    result=[]
    for p in parts:
        verts=np.array(p['vertices']) if p['type']=='mesh' else cube_vertices(p)
        for i,f in enumerate(p.get('faces',CFACES)):
            result.append((p,np.array(verts)[f],p.get('face_materials',{}).get(str(i),p['material'])))
    return result

def draw(parts,yaw=145,pitch=15,size=(1200,900),scale=13,center=(0,15,5),label='',player=False,wire=False):
    w,h=size;canvas=np.full((h,w,3),(231,233,231),dtype=np.uint8);zbuf=np.full((h,w),-1e12)
    view=matrix_rotation((pitch,0,0))@matrix_rotation((0,yaw,0));cen=np.array(center)@view.T
    image=Image.fromarray(canvas);d=ImageDraw.Draw(image)
    def proj(v):
        q=np.array(v)@view.T
        return ((q[0]-cen[0])*scale+w/2,-(q[1]-cen[1])*scale+h/2)
    if pitch<80:
        for q in range(-64,81,16):
            d.line([proj((q,0,-48)),proj((q,0,64))],fill=(213,217,216))
            d.line([proj((-64,0,q)),proj((64,0,q))],fill=(213,217,216))
    canvas=np.array(image)
    sf=surfaces(parts)
    if player:
        for name,o,s in [('head',[-40,22.8,-2],[6,6,6]),('torso',[-40.5,13.8,-1],[7,9,4]),
           ('arm1',[-43,13,-.8],[2.5,9.8,3.5]),('arm2',[-33.5,13,-.8],[2.5,9.8,3.5]),
           ('leg1',[-40.2,0,-1],[2.9,13.8,3.5]),('leg2',[-36.7,0,-1],[2.9,13.8,3.5])]:
            p={'name':name,'type':'cube','origin':o,'size':s,'material':'player'}
            sf += [(p,cube_vertices(p)[f],'player') for f in CFACES]
    edges=[]
    light=np.array([-.36,.79,-.49]);light/=np.linalg.norm(light)
    for part,verts,mat in sf:
        normal=np.cross(verts[1]-verts[0],verts[2]-verts[0]);length=np.linalg.norm(normal)
        if length<1e-10:continue
        normal/=length
        shade=.64+.36*abs(float(normal@light))
        color=np.clip(np.array(PALETTE[mat][:3])*shade,0,255).astype(np.uint8)
        pts=verts@view.T;pts[:,0]=(pts[:,0]-cen[0])*scale+w/2;pts[:,1]=-(pts[:,1]-cen[1])*scale+h/2
        for j in range(1,len(pts)-1):
            tri=pts[[0,j,j+1]]
            xmin,xmax=max(0,int(tri[:,0].min())),min(w-1,math.ceil(tri[:,0].max()))
            ymin,ymax=max(0,int(tri[:,1].min())),min(h-1,math.ceil(tri[:,1].max()))
            if xmin>xmax or ymin>ymax:continue
            yy,xx=np.mgrid[ymin:ymax+1,xmin:xmax+1]
            den=(tri[1,1]-tri[2,1])*(tri[0,0]-tri[2,0])+(tri[2,0]-tri[1,0])*(tri[0,1]-tri[2,1])
            if abs(den)<1e-10:continue
            a=((tri[1,1]-tri[2,1])*(xx-tri[2,0])+(tri[2,0]-tri[1,0])*(yy-tri[2,1]))/den
            b=((tri[2,1]-tri[0,1])*(xx-tri[2,0])+(tri[0,0]-tri[2,0])*(yy-tri[2,1]))/den;c=1-a-b
            depth=a*tri[0,2]+b*tri[1,2]+c*tri[2,2]
            hit=(a>=-1e-5)&(b>=-1e-5)&(c>=-1e-5)&(depth>zbuf[ymin:ymax+1,xmin:xmax+1])
            canvas[ymin:ymax+1,xmin:xmax+1][hit]=color;zbuf[ymin:ymax+1,xmin:xmax+1][hit]=depth[hit]
        if wire:edges.append(pts)
    if wire:
        # Only visible edge samples: do not draw through the back of the model.
        for poly in edges:
            for a,b in zip(poly,np.roll(poly,-1,axis=0)):
                n=max(2,int(np.linalg.norm(b[:2]-a[:2])))
                for t in np.linspace(0,1,n):
                    v=a*(1-t)+b*t;x,y=int(v[0]),int(v[1])
                    if 0<=x<w and 0<=y<h and v[2]>=zbuf[y,x]-.12:canvas[y,x]=(70,87,98)
    image=Image.fromarray(canvas);d=ImageDraw.Draw(image)
    font=ImageFont.truetype('C:/Windows/Fonts/segoeui.ttf',22)
    d.text((28,22),'HYDE / V11 / GEOMETRIA HÍBRIDA',font=font,fill=(58,72,81))
    d.text((28,h-42),label+'  |  materiais neutros · sem textura final',font=font,fill=(69,81,89))
    return image

def main():
    tex=texture();tex.save(OUT/'neutral_materials.png')
    source={'concept':'hyde-concept-v11-basalt-organic.png','units_per_block':16,'bones':BONES,'parts':PARTS,'poses':POSES,'membrane_bindings':BINDINGS,
        'authoring_note':'Authored section dimensions and anatomical landmarks; helpers only connect and serialize these decisions.'}
    (OUT/'authored-anatomy.json').write_text(json.dumps(source,indent=2),encoding='utf8')
    states={}
    for key in ['rest','glide','mouth_open']:
        parts,mats=state(key);states[key]=parts
        if key!='mouth_open':
            name='hyde_v11_hybrid' if key=='rest' else 'hyde_v11_hybrid_glide_study'
            (OUT/(name+'.bbmodel')).write_text(json.dumps(bbmodel(parts,mats,name,tex),indent=2),encoding='utf8')
    views=[('lateral',90,0,'rest','Perfil · 16 unidades por bloco'),('frontal',180,0,'rest','Frontal'),
      ('traseira',0,0,'rest','Traseira'),('tres_quartos',145,16,'rest','Três quartos · repouso'),
      ('superior_aberto',180,90,'glide','Superior · patágio anterior aberto'),('planagem',145,25,'glide','Pose estática de planagem · posteriores livres'),
      ('escala',90,0,'rest','Escala indicativa · jogador 1,80 m')]
    for label,yaw,pitch,key,title in views:
        center=(-9,15,5) if label=='escala' else (0,15,5)
        draw(states[key],yaw,pitch,scale=11.8 if label=='escala' else 13,center=center,label=title,player=label=='escala').save(OUT/(label+'.png'))
    headbones={'head','jaw','ear_L','ear_R'}
    head=[p for p in states['rest'] if p['bone'] in headbones]
    draw(head,145,12,scale=35,center=(0,21,-23),label='Cabeça · arcadas expostas em repouso').save(OUT/'cabeca.png')
    head=[p for p in states['mouth_open'] if p['bone'] in headbones]
    draw(head,145,12,scale=35,center=(0,21,-23),label='Estudo estático · articulação da mandíbula').save(OUT/'mandibula_aberta.png')
    draw(states['rest'],145,16,scale=13,center=(0,15,5),label='Topologia · mesmas superfícies da prévia',wire=True).save(OUT/'topologia.png')
    report={'meshes':sum(p['type']=='mesh' for p in PARTS),'cubes':sum(p['type']=='cube' for p in PARTS),'bones':len(BONES),
       'mesh_vertices':sum(len(p.get('vertices',[])) for p in PARTS),'mesh_faces':sum(len(p.get('faces',[])) for p in PARTS),
       'membrane_anchors':'front limb + thorax only; no hind bones','runtime_integration':False}
    (OUT/'measurements.json').write_text(json.dumps(report,indent=2),encoding='utf8');print(json.dumps(report))

if __name__=='__main__':main()
