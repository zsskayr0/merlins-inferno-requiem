"""Hyde head only. Explicit anatomical cubes/rotations and authored UV pixel clusters.

No body geometry, mesh conversion or third-party parts/textures are input.
Shared helpers contain only serialization, projection and cube matrix arithmetic.
"""
from pathlib import Path
import copy,json,hashlib
import numpy as np
from PIL import Image,ImageDraw
import native_cube_io as io
from reference_renderer import transform

ROOT=Path(__file__).resolve().parents[2]
OUT=ROOT/'docs/hyde/model/04_head/study_05'
OUT.mkdir(parents=True,exist_ok=True)
REGIONS={'coat':(0,0,64,64),'coat_top':(64,0,128,64),'coat_under':(128,0,160,64),'jaw_fringe':(160,0,192,64),
 'muzzle_front':(192,0,256,64),'muzzle_side':(0,64,64,128),
 'orbital':(64,64,128,128),'pinna':(128,64,192,128),
 'gum':(192,64,224,96),'tongue':(224,64,256,96),'malar_fringe':(192,96,256,128),
 'teeth_upper':(0,128,128,192),'teeth_lower':(0,192,128,256),
 'teeth_front_upper':(128,128,192,192),'teeth_front_lower':(128,192,192,256),
 'fringe':(192,128,256,192),'ear_tip':(192,192,256,256)}
REGIONS={name:tuple(v//4 for v in rect) for name,rect in REGIONS.items()}
io.REGIONS=REGIONS
B=[]
def bone(name,pivot,parent=None):
    b={'name':name,'pivot':pivot,'cubes':[]}
    if parent:b['parent']=parent
    B.append(b);return b
def c(b,name,center,size,rot=(0,0,0),mat='coat',why='',plane=None,faces=None):
    q={'name':name,'origin':(np.array(center)-np.array(size)/2).tolist(),'size':size,
       'pivot':center,'rotation':list(rot),'material':mat,'why':why}
    if plane:q['plane']=plane
    if faces:q['face_materials']=faces
    b['cubes'].append(q);return q

head=bone('head',[0,6,1])
# Main facial masses are continuous. No applied brows, cheek plates or nasal cap.
c(head,'cranial_inner_core',[0,7.3,2.4],[6.4,7.3,6.2],(-10,0,0),
  why='Posterior braincase is pulled back so it cannot fill or erase the real frontal concavity and orbital cavities.')
c(head,'oral_roof',[0,4.3,-5.7],[4.8,.6,8.5],(-9,0,0),'gum',why='Recessed oral roof establishes cavity depth in the open pose.')
maxillae={};mandibles={}
def on_face(b,name,owner,offset,height,material,why):
    # Artist-selected attachment to an existing face; arithmetic preserves its exact rotation.
    pos=transform(owner['pivot'],owner['rotation'])@np.array([*(np.array(owner['pivot'])+np.array(offset)),1])
    return c(b,name,pos[:3].tolist(),[0,height,owner['size'][2]-.12],owner['rotation'],material,why,plane='x')
for s,side in [(1,'L'),(-1,'R')]:
    skull=c(head,'cranial_half_'+side,[s*2.6,7.1,2.4],[5.6,7.6,6.8],(-10,s*15,s*-10),
      why='The main temporal mass ends behind the orbit, leaving genuine empty space at the anterior corner instead of painting an eye on an intact box.')
    c(head,'frontal_inset_surface_'+side,[s*float(np.cos(np.radians(25))*1.575),8.35,-2.5],[3.15,3.2,0],(0,s*25,0),'coat',
      why='Native zero-thickness frontal polygon. Its middle edge recedes behind its lateral edge, forming a concave V rather than an outward central ridge.',plane='z')
    c(head,'orbital_roof_'+side,[s*3.9,9.75,-2.8],[1.7,1.25,4.5],(-8,s*42,s*-7),
      why='One broad continuation of the upper cranium roofs the cut-out orbit. Its outer surface projects beyond the recessed eye backing, not over a solid cheek box.')
    rotation=[-8,s*42,s*-7];r=transform([0,0,0],rotation)[:3,:3]
    position=np.array([s*3.9,8.7,-2.8])+r@np.array([s*.15,0,0])
    socket=c(head,'recessed_eye_'+side,position.tolist(),[0,1.6,3.7],rotation,'orbital',
      why='Eye backing sits inside the diagonal cavity, oriented approximately 42 degrees toward the front as in the Night Fury construction. Red slit retains the selected pixel design.',plane='x')
    socket['uv_rect']=[16,17,22,23]
    c(head,'cheek_return_surface_'+side,[s*4.65,6.1,-1.15],[0,5.0,2.8],(-5,s*15,s*-8),'coat',
      why='Single native side-wall polygon closes the cheek below and behind the cavity, preventing a see-through gap while preserving the recessed eye.',plane='x')
    muzzle=c(head,'upper_muzzle_'+side,[s*1.9,6.0,-6.5],[3.6,3.6,8.4],(-11,s*14,0),'muzzle_side',
      why='Single converging upper muzzle per side, incorporating bridge and tip. A change of section from the skull creates the developed snout without separate rostral steps.')
    muzzle['face_uv']={'north':[56 if s==1 else 48,0,64 if s==1 else 56,16]};maxillae[side]=muzzle
    c(head,'cheek_fur_outline_'+side,[s*6.0,4.8,3.0],[0,7.3,8.6],(-13,s*16,s*10),'fringe',
      why='One grouped coat edge per cheek completes the silhouette and softens the mandibular hinge, replacing three overlapping fringe planes.',plane='x')
    ear=bone('ear_'+side,[s*4.4,10.1,2.7],'head')
    c(ear,'auricular_body_'+side,[s*4.8,10.5,4.5],[2.8,4.6,1.8],(68,s*20,s*-18),
      why='Single thick root remains within the pinna outline; inner ear material is restricted to its forward face.',faces={'north':'pinna'})
    # Two halves share a midrib. They form a shallow cup, never intersecting blades.
    base=np.array([s*6.1,11.9,7.0]);rbase=transform([0,0,0],[68,s*20,s*-18])[:3,:3]
    for h,part in [(-1,'inner'),(1,'outer')]:
        r=rbase@transform([0,0,0],[0,h*20,0])[:3,:3];position=base+r@np.array([h*1.4,0,0])
        leaf=c(ear,'pinna_leaf_'+part+'_'+side,position.tolist(),[2.8,10.7,0],io.euler(r),'ear_tip',
          why='One half of a cupped lanceolate pinna. Its inner edge coincides with the other half along the entire midrib, including the single pointed tip.',plane='z')
        u=48 if h*s==-1 else 56;leaf['uv_rect']=[u if s==1 else u+8,48,u+8 if s==1 else u,64]

jaw=bone('jaw',[0,4.3,.8],'head')
for s,side in [(1,'L'),(-1,'R')]:
    mandibles[side]=c(jaw,'mandibular_sweep_'+side,[s*2.4,2.5,-4.6],[2.6,3.3,11.3],(-8,s*12,s*-4),
      why='A continuous sloping mandibular body per side joins hinge to chin; rear width and counter-angle carry bite strength without separately stacked muscle blocks.')
c(jaw,'chin_union',[0,2.05,-9.6],[4.3,2.65,3.1],(-6,0,0),'muzzle_side',
  why='Compact anterior union joins the two converging mandibular bodies, maintaining a robust chin.')
c(jaw,'oral_floor',[0,3.2,-5.5],[3.7,.65,8.5],(-3,0,0),'gum',why='Recessed interior floor fills the U-shaped lower jaw without changing its external contour.')
c(jaw,'tongue',[0,3.6,-4.2],[2.4,.45,6.5],(-2,0,0),'tongue',why='One subdued tongue volume indicates oral depth in the open pose.')

# Lateral and frontal bands share their corner edges, in the owner's local frame.
def dental_front(b,name,owner,side,offset,height,material):
    s=1 if side=='L' else -1;r=transform(owner['pivot'],owner['rotation'])[:3,:3]
    z=-owner['size'][2]/2-.035;y=offset[1];outer=offset[0]
    inner=-(owner['pivot'][0]+r[0,1]*y+r[0,2]*z)/r[0,0]
    midpoint=(inner+outer)/2
    pos=transform(owner['pivot'],owner['rotation'])@np.array([*(np.array(owner['pivot'])+[midpoint,y,z]),1])
    q=c(b,name,pos[:3].tolist(),[abs(outer-inner),height,0],owner['rotation'],material,
      why='Front half-arcade shares its entire outside edge with the lateral band, and meets the opposite half at the cranial midline.',plane='z')
    u,v,x,w=REGIONS[material];mid=(u+x)/2;q['uv_rect']=[mid if s==1 else u,v,x if s==1 else mid,w]
    return q
for s,side in [(1,'L'),(-1,'R')]:
    upper=on_face(head,'upper_dental_'+side,maxillae[side],[s*1.835,-2.65,0],2.2,'teeth_upper',
      'One zero-thickness lateral arcade sits 0.035 units outside the existing muzzle face, with irregular teeth defined by alpha.')
    lower=on_face(jaw,'lower_dental_'+side,mandibles[side],[s*1.335,2.3,0],1.8,'teeth_lower',
      'One zero-thickness lower arcade follows the existing mandibular face with an exact small offset and dedicated UV.')
    upper['size'][2]=maxillae[side]['size'][2]+.07;upper['origin'][2]=upper['pivot'][2]-upper['size'][2]/2
    lower['size'][2]=mandibles[side]['size'][2]+.07;lower['origin'][2]=lower['pivot'][2]-lower['size'][2]/2
    dental_front(head,'upper_front_arcade_'+side,maxillae[side],side,[s*1.835,-2.65,0],2.2,'teeth_front_upper')
    dental_front(jaw,'lower_front_arcade_'+side,mandibles[side],side,[s*1.335,2.3,0],1.8,'teeth_front_lower')

def paint():
    # Native 64px atlas, drawn in its actual texels. No high-resolution intermediate.
    atlas=Image.new('RGBA',(64,64));d=ImageDraw.Draw(atlas)
    colors={'coat':(43,46,52),'coat_top':(53,56,63),'coat_under':(29,32,38),
      'muzzle_front':(52,54,59),'muzzle_side':(48,51,57),'orbital':(43,46,52),
      'pinna':(39,39,47),'gum':(50,27,34),'tongue':(84,48,58)}
    for name,col in colors.items():
        u,v,x,y=REGIONS[name];d.rectangle((u,v,x-1,y-1),fill=col+(255,))
    for name,shade in [('coat',54),('coat_top',64),('coat_under',36),('orbital',54)]:
        u,v,x,y=REGIONS[name]
        # Two grouped locks with stepped edges and generous quiet space.
        for points in [[(1,3),(4,3),(7,5),(10,7),(13,7),(11,9),(8,8),(5,5),(1,4)],
                       [(1,10),(4,9),(7,11),(10,13),(14,12),(12,15),(9,15),(5,12),(1,12)]]:
            pts=[(u+min(a,x-u-1),v+b) for a,b in points]
            d.polygon(pts,fill=(shade,shade+2,shade+8,255))
    u,v,_,_=REGIONS['muzzle_front']
    d.polygon([(u+3,v+2),(u+12,v+2),(u+14,v+5),(u+11,v+9),(u+5,v+9),(u+1,v+5)],fill=(17,20,25,255))
    d.rectangle((u+4,v+2,u+10,v+2),fill=(76,78,84,255))
    d.rectangle((u+3,v+5,u+5,v+6),fill=(5,7,11,255));d.rectangle((u+10,v+5,u+12,v+6),fill=(5,7,11,255))
    d.line([(u+7,v+9),(u+7,v+12)],fill=(25,26,32,255));d.line([(u+2,v+14),(u+13,v+14)],fill=(32,25,31,255))
    u,v,_,_=REGIONS['muzzle_side']
    d.polygon([(u,v+11),(u+6,v+12),(u+10,v+12),(u+15,v+10),(u+15,v+15),(u,v+15)],fill=(35,31,38,255))
    d.line([(u+1,v+6),(u+4,v+5),(u+7,v+7)],fill=(65,67,72,255))
    u,v,_,_=REGIONS['orbital']
    # Lateral orbit, moved toward the front edge as requested; no duplicate front eye.
    d.polygon([(u,v+2),(u+3,v+1),(u+5,v+3),(u+4,v+5),(u+1,v+5),(u,v+4)],fill=(17,19,25,255))
    d.rectangle((u+1,v+3,u+4,v+3),fill=(194,5,12,255));d.point((u+3,v+4),fill=(170,4,10,255))
    d.rectangle((u+2,v+3,u+3,v+3),fill=(255,37,29,255))
    d.line([(u,v+1),(u+3,v),(u+5,v+2)],fill=(65,67,75,255))
    u,v,_,_=REGIONS['pinna']
    d.polygon([(u+3,v+14),(u+2,v+8),(u+7,v+2),(u+12,v+5),(u+11,v+13)],fill=(24,22,30,255))
    d.polygon([(u+5,v+11),(u+5,v+7),(u+8,v+4),(u+10,v+7),(u+9,v+12)],fill=(48,34,46,255))
    for name,series,up in [
      ('teeth_upper',[(0,1,4),(3,1,6),(6,2,12),(10,1,5),(13,1,7),(16,2,5),(20,1,6),(23,2,9),(27,1,5),(30,1,4)],True),
      ('teeth_lower',[(1,1,4),(4,1,6),(7,2,10),(11,1,5),(14,1,7),(17,1,4),(20,2,8),(24,1,5),(27,1,6),(30,1,4)],False),
      ('teeth_front_upper',[(1,1,5),(4,1,4),(7,2,6),(11,1,4),(14,1,5)],True),
      ('teeth_front_lower',[(1,1,4),(4,1,5),(7,2,4),(11,1,5),(14,1,4)],False)]:
        u,v,x,y=REGIONS[name];root=v+1 if up else y-2
        d.rectangle((u,root-1,x-1,root+1),fill=(63,30,37,255))
        for a,w,h in series:
            tip=root+h if up else root-h
            d.polygon([(u+a,root),(u+a+w-1,root),(u+a,tip)],fill=(214,201,174,255))
            if w==1:d.line([(u+a,root),(u+a,tip)],fill=(214,201,174,255))
    u,v,_,_=REGIONS['fringe']
    outline=[(0,0),(15,0),(15,8),(13,10),(12,10),(13,12),(10,11),(9,14),(7,12),(4,15),(4,12),(1,13),(0,10)]
    d.polygon([(u+a,v+b) for a,b in outline],fill=(40,43,50,255))
    d.polygon([(u+2,v+2),(u+4,v+2),(u+7,v+6),(u+8,v+11),(u+5,v+8)],fill=(59,62,70,255))
    d.polygon([(u+9,v+2),(u+11,v+3),(u+13,v+8),(u+11,v+8)],fill=(54,57,64,255))
    u,v,_,_=REGIONS['ear_tip']
    # One continuous lanceolate pinna, no crossed blade or duplicated tip.
    d.polygon([(u+1,v+15),(u,v+11),(u+2,v+7),(u+5,v+3),(u+8,v),(u+11,v+4),(u+14,v+9),(u+15,v+15)],fill=(46,49,57,255))
    d.polygon([(u+4,v+13),(u+4,v+9),(u+7,v+4),(u+8,v+2),(u+10,v+7),(u+12,v+13)],fill=(25,23,32,255))
    d.line([(u+2,v+10),(u+4,v+6),(u+7,v+2)],fill=(73,75,84,255))
    gray=np.array(atlas);em=np.zeros_like(gray)
    red=(gray[:,:,0]>150)&(gray[:,:,1]<55)&(gray[:,:,2]<55)&(gray[:,:,3]>0);em[red]=gray[red]
    for name,(u,v,x,y) in REGIONS.items():
        color=(163,169,174) if name.startswith('coat') or name in ['fringe','ear_tip','pinna','orbital'] else (145,152,158)
        if name.startswith('teeth'):color=(211,208,194)
        if name in ['gum','tongue']:color=(68,73,82)
        gray[v:y,u:x,:3]=color
    return atlas,Image.fromarray(gray),Image.fromarray(em)

def uv_for(q):
    faces=list(io.FACES)
    if q.get('plane'):faces={'x':['east','west'],'y':['up','down'],'z':['north','south']}[q['plane']]
    result={}
    for face in faces:
        name=q.get('face_materials',{}).get(face,q['material'])
        if name=='coat':name='coat_top' if face=='up' else ('coat_under' if face=='down' else 'coat')
        uv=list(q.get('face_uv',{}).get(face,q.get('uv_rect',REGIONS[name])))
        if q['name'].endswith('_R') and name in ['ear_tip','pinna'] and not q.get('uv_rect'):uv=[uv[2],uv[1],uv[0],uv[3]]
        # The right face of an anatomical pair has matching front/back direction.
        if face=='west' and not q.get('plane') and name in ['orbital','muzzle_side']:uv=[uv[2],uv[1],uv[0],uv[3]]
        if q.get('plane')=='x' and face=='west':uv=[uv[2],uv[1],uv[0],uv[3]]
        if q.get('plane')=='z' and face=='south':uv=[uv[2],uv[1],uv[0],uv[3]]
        # Convert the authoring-oriented rectangles into actual Blockbench face UVs.
        # Verified against BufferGeometry.setShape + CubePreviewController.updateUV.
        if face in ['north','south','east','west']:uv=[uv[2],uv[1],uv[0],uv[3]]
        else:uv=[uv[0],uv[3],uv[2],uv[1]]
        result[face]=uv
    return result
io.uv_for=uv_for

def state(opened):
    result=copy.deepcopy(B);mats={}
    for b in result:
        m=mats.get(b.get('parent'),np.eye(4))@transform(b['pivot'],[-31,0,0] if opened and b['name']=='jaw' else [0,0,0])
        mats[b['name']]=m;b['pivot']=(m@np.array([*b['pivot'],1]))[:3].tolist()
        for q in b['cubes']:
            cm=m@transform(q['pivot'],q['rotation']);center=cm@np.array([*(np.array(q['origin'])+np.array(q['size'])/2),1])
            q['origin']=(center[:3]-np.array(q['size'])/2).tolist();q['pivot']=center[:3].tolist();q['rotation']=io.euler(cm[:3,:3])
    return result

def main():
    texture,clay,emissive=paint()
    for image,name in [(texture,'hyde_head_preliminary'),(clay,'hyde_head_neutral'),(emissive,'hyde_head_emissive_mask')]:image.save(OUT/(name+'.png'))
    for opened in [False,True]:
        key='open' if opened else 'closed';bones=state(opened)
        stem='hyde_head_v05_'+key
        bb,geo=io.serialize(bones,texture,stem)
        (OUT/(stem+'.bbmodel')).write_text(json.dumps(bb,indent=2),encoding='utf8')
        (OUT/(stem+'.geo.json')).write_text(json.dumps(geo,indent=2),encoding='utf8')
        for mode,tex in [('preliminary',texture),('neutral',clay)]:
            (OUT/mode).mkdir(exist_ok=True)
            for view,yaw,pitch in [('frontal',180,0),('lateral',90,0),('tres_quartos',140,10)]:
                io.render(bones,tex,yaw,pitch,size=(1100,900),scale=31,center=(0,6,-.7),
                  label=view.replace('_',' ')+' | '+('boca aberta' if opened else 'boca fechada'),neutral=mode=='neutral',head=True).save(OUT/mode/(view+'_'+key+'.png'))
    for mode in ['preliminary','neutral']:
        sheet=Image.new('RGB',(1980,1080),(230,232,230))
        for row,pose in enumerate(['closed','open']):
            for col,view in enumerate(['frontal','lateral','tres_quartos']):
                tile=Image.open(OUT/mode/(view+'_'+pose+'.png')).resize((660,540),Image.Resampling.LANCZOS);sheet.paste(tile,(col*660,row*540))
        sheet.save(OUT/('prancha_'+mode+'.png'))
    detail=[b for b in state(False) if b['name']=='head']
    for name,tex in [('preliminary',texture),('neutral',clay)]:
        io.render(detail,tex,145,15,size=(1200,900),scale=45,center=(0,7,-1.8),
          label='Cavidade orbital e superficie frontal recuada',neutral=name=='neutral',head=True).save(OUT/('cavidade_'+name+'.png'))
    cubes=[q for b in B for q in b['cubes']]
    concept=ROOT/'docs/hyde/concept/03a/hyde-concept-v11-basalt-organic.png'
    (OUT/'authored-head.json').write_text(json.dumps({'concept':'v11','anatomical_authority':str(concept.relative_to(ROOT)),
      'concept_sha256':hashlib.sha256(concept.read_bytes()).hexdigest(),'scope':'head only; body suspended',
      'bones':B,'regions':REGIONS,'jaw_open_degrees':31,'texture_resolution':[64,64],
      'eye_direction':'diagonal anterior orbital recess; preserve selected horizontal red slit'},indent=2),encoding='utf8')
    counts={'elements':len(cubes),'solid_cubes':sum(not q.get('plane') for q in cubes),'alpha_planes':sum(bool(q.get('plane')) for q in cubes),'bones':len(B),'meshes':0,'integration':False}
    (OUT/'measurements.json').write_text(json.dumps(counts,indent=2),encoding='utf8');print(json.dumps(counts))

if __name__=='__main__':main()
