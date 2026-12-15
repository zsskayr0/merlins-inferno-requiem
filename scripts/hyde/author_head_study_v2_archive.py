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
OUT=ROOT/'docs/hyde/model/04_head/study_02'
OUT.mkdir(parents=True,exist_ok=True)
REGIONS={'coat':(0,0,64,64),'coat_top':(64,0,128,64),'coat_under':(128,0,160,64),'jaw_fringe':(160,0,192,64),
 'muzzle_front':(192,0,256,64),'muzzle_side':(0,64,64,128),
 'orbital':(64,64,128,128),'pinna':(128,64,192,128),
 'gum':(192,64,224,96),'tongue':(224,64,256,96),'malar_fringe':(192,96,256,128),
 'teeth_upper':(0,128,128,192),'teeth_lower':(0,192,128,256),
 'teeth_front_upper':(128,128,192,192),'teeth_front_lower':(128,192,192,256),
 'fringe':(192,128,256,192),'ear_tip':(192,192,256,256)}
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
# Broad posterior vault, with paired converging sections instead of a frontal box.
c(head,'occipital_vault',[0,8.2,2.1],[8.2,6.6,7.9],(-12,0,0),why='Posterior braincase: broad ursine attachment for temporal musculature, lowered anterior roof.')
c(head,'nasal_bridge',[0,6.85,-5.8],[5.0,3.1,7.0],(-16,0,0),why='Broader and shorter nasal section descends directly from the vault; the separate stacked forehead volume is removed.')
c(head,'hard_palate',[0,4.1,-6.0],[4.8,.7,8.7],(-7,0,0),'gum',why='Dark upper oral roof behind the exposed dental bands; gives a real cavity when the jaw opens.')
for s,side in [(1,'L'),(-1,'R')]:
    c(head,'temporal_section_'+side,[s*2.65,7.5,.8],[5.2,6.4,8.4],(-12,s*12,s*-12),
      why='Converging temporal half: posterior width narrows toward the face with three-axis rotation, following reference section changes.')
    c(head,'zygomatic_cheek_'+side,[s*4.1,5.4,-.5],[3.6,4.3,6.5],(12,s*14,s*-24),
      why='Oblique cheek links temporal region, upper jaw and posterior mandibular attachment; part of the cranial contour, not a surface plate.')
    c(head,'maxillary_sweep_'+side,[s*2.65,5.7,-5.8],[3.8,3.5,7.0],(-5,s*17,s*9),'muzzle_side',
      why='Upper dental/maxillary mass converges forward from the cheek, creating the Warg muzzle without copying a wolf head literally.')
    c(head,'orbital_plane_'+side,[s*4.0,8.1,-2.7],[2.5,2.8,4.4],(-12,s*28,s*-18),
      why='Recessed lateral orbital plane turns toward the front; the eye is painted once on its outward face, under its own sloping upper edge.',
      faces={('east' if s==1 else 'west'):'orbital'})
    # Coherent, short peripheral fur wedges: alpha creates tufts, not solid spikes.
    c(head,'temporal_fur_edge_'+side,[s*5.5,5.3,2.4],[0,7.0,7.3],(-10,s*19,s*12),'fringe',
      why='Broad grouped fur edge extends the rear cheek silhouette and blends the mandibular hinge without a leonine mane.',plane='x')
    terminal=c(head,'premaxillary_half_'+side,[s*1.22,5.75,-9.35],[3.05,2.7,3.5],(-7,s*9,0),'muzzle_side',
      why='Paired oblique terminal facial sections narrow the upper muzzle organically. Nose halves are painted on these surfaces, never separate nose geometry.')
    terminal['face_uv']={'north':[224 if s==1 else 192,0,256 if s==1 else 224,64]}
    c(head,'malar_fur_edge_'+side,[s*4.85,3.7,-.45],[0,4.7,5.3],(-29,s*30,s*23),'malar_fringe',
      why='Short descending cheek tuft changes the lower outline; follows cheek flow instead of tiling small muscle cubes.',plane='x')
    ear=bone('ear_'+side,[s*4.4,10.1,2.7],'head')
    c(ear,'auricular_root_'+side,[s*4.75,10.0,3.6],[4.1,3.6,4.7],(45,s*18,s*-18),
      why='Thick fleshy auricular root buried in cranial fur; anchors an actual volumetric ear.')
    c(ear,'pinna_fold_'+side,[s*5.8,11.1,5.8],[3.3,4.8,1.7],(68,s*20,s*-18),'pinna',
      why='Broad folded ear body swept backward, with visible thickness and an inner concavity painted on its front plane.')
    c(ear,'pinna_sidewall_'+side,[s*6.1,11.9,7.0],[0,10.7,2.8],(68,s*20,s*-18),'ear_tip',
      why='Tapered sidewall makes the distal auricle readable in profile and gives depth to its thin cartilaginous point.',plane='x')
    c(ear,'pinna_point_'+side,[s*6.1,11.9,7.0],[5.6,10.7,0],(68,s*20,s*-18),'ear_tip',
      why='Transparent taper completes the existing ear blade, preserving a pointed soft-tissue silhouette rather than a horn.',plane='z')

jaw=bone('jaw',[0,4.3,.8],'head')
for s,side in [(1,'L'),(-1,'R')]:
    c(jaw,'ascending_ramus_'+side,[s*3.75,3.0,.0],[3.1,5.2,4.8],(-12,s*11,s*-15),
      why='Ascending posterior ramus rises into the cheek at the hinge; remains connected in both closed and open poses.')
    c(jaw,'posterior_mandibular_body_'+side,[s*3.1,2.8,-3.2],[2.5,3.5,6.4],(-10,s*17,s*-12),
      why='Thicker posterior mandibular muscle/angle flows out of the ramus before narrowing forward.')
    c(jaw,'anterior_mandibular_body_'+side,[s*2.1,2.65,-8.0],[1.9,2.65,5.5],(-4,s*10,s*-5),
      why='Shorter anterior mandibular segment counter-angles into the chin, maintaining thickness without a long rectangular bar.')
    c(jaw,'mandibular_fur_'+side,[s*3.3,1.8,-.2],[0,4.2,5.8],(-30,s*19,s*17),'jaw_fringe',
      why='A limited chin/ramus fur contour hides the anatomical hinge seam, while moving with the mandible.',plane='x')
c(jaw,'mandibular_symphysis',[0,2.25,-9.7],[4.5,2.5,3.4],(-6,0,0),'muzzle_side',
  why='Rounded-by-section chin/symphysis joins both mandibular bodies at the narrowed tip.')
c(jaw,'oral_floor',[0,3.25,-6.1],[3.7,.65,9.4],(-2,0,0),'gum',why='Lower oral floor sits between the mandibular bodies, not across their external contour.')
c(jaw,'tongue_root',[0,3.63,-2.4],[2.5,.55,3.9],(-8,0,0),'tongue',why='Subdued tongue root reveals oral depth in the open view.')
c(jaw,'tongue_body',[0,3.65,-5.8],[2.2,.45,3.5],(3,0,0),'tongue',why='Short tongue continuation stays inside the dental arcade rather than filling the mouth with a solid block.')

# Each arcade is its own zero-thickness UV block, slightly outside the oral edges.
for s,side in [(1,'L'),(-1,'R')]:
    for part,x,z,length,angle,uv in [('anterior',3.75,-8.75,5.0,25,[0,128,64,192]),('posterior',5.2,-4.35,4.4,10,[64,128,128,192])]:
        row=c(head,'upper_dental_'+part+'_'+side,[s*x,4.02,z],[0,2.35,length],(-2,s*angle,0),'teeth_upper',
          why='Independent upper dental band segment follows the curved maxillary edge; UV is a continuous section of the irregular Scourge-inspired arcade.',plane='x');row['uv_rect']=uv
    for part,x,z,length,angle,uv in [('anterior',3.1,-8.8,4.8,15,[0,192,64,256]),('posterior',4.1,-4.35,4.4,11,[64,192,128,256])]:
        row=c(jaw,'lower_dental_'+part+'_'+side,[s*x,3.85,z],[0,1.9,length],(-3,s*angle,0),'teeth_lower',
          why='Independent lower dental band segment stays inside the upper dental arch and outside the lower bone surface, visible in repose.',plane='x');row['uv_rect']=uv
c(head,'upper_front_arcade',[0,4.2,-11.45],[4.9,2.2,0],(-7,0,0),'teeth_front_upper',why='Separate front upper dental plane, slightly forward of the upper muzzle, not individual solid tooth blocks.',plane='z')
c(jaw,'lower_front_arcade',[0,3.6,-11.46],[4.2,1.7,0],(-6,0,0),'teeth_front_lower',why='Separate front lower dental plane joins the two lateral rows and moves with the chin.',plane='z')

def paint():
    atlas=Image.new('RGBA',(256,256));d=ImageDraw.Draw(atlas)
    for name,color in [('coat',(52,54,60)),('coat_top',(64,66,72)),('coat_under',(33,35,41)),('muzzle_side',(59,60,65)),('muzzle_front',(57,58,63)),('orbital',(53,55,62)),('pinna',(44,44,51))]:
        u,v,x,y=REGIONS[name];d.rectangle((u,v,x-1,y-1),fill=color+(255,))
    # Long connected locks with a coherent front-to-back flow, not scattered flecks.
    clusters=[[(0,6),(12,6),(24,10),(37,18),(48,22),(62,23),(51,27),(38,24),(26,16),(11,11),(0,11)],
      [(0,25),(12,23),(27,27),(40,37),(54,41),(64,39),(57,46),(44,45),(32,37),(20,31),(7,29),(0,30)],
      [(0,44),(9,42),(22,46),(36,54),(49,57),(63,54),(56,62),(41,62),(27,54),(13,48),(0,50)]]
    for name,base in [('coat',52),('coat_top',64),('coat_under',33)]:
        u,v,x,y=REGIONS[name];field=Image.new('RGBA',(64,64),(base,base+2,base+8,255));fd=ImageDraw.Draw(field)
        for pts in clusters:fd.polygon(pts,fill=(base+9,base+11,base+17,255))
        for line in [[(3,7),(17,9),(30,14),(40,21)],[(4,25),(20,27),(34,35),(45,40)],[(3,44),(17,47),(31,54),(42,58)]]:
            fd.line(line,fill=(base+17,base+19,base+24,255),width=1)
        if name=='coat_top':field=field.rotate(90)
        atlas.paste(field.resize((x-u,y-v),Image.Resampling.NEAREST),(u,v));d=ImageDraw.Draw(atlas)
    u,v,_,_=REGIONS['muzzle_front']
    d.polygon([(u+11,v+7),(u+52,v+7),(u+58,v+19),(u+48,v+35),(u+32,v+39),(u+15,v+33),(u+6,v+19)],fill=(19,21,26,255))
    d.line([(u+18,v+9),(u+45,v+9),(u+50,v+15)],fill=(76,78,84,255),width=2)
    for a in [14,43]:d.polygon([(u+a,v+20),(u+a+7,v+17),(u+a+7,v+25),(u+a+2,v+28)],fill=(6,8,12,255))
    d.line([(u+32,v+39),(u+32,v+49)],fill=(23,24,30,255),width=2)
    d.line([(u+6,v+53),(u+25,v+56),(u+39,v+56),(u+58,v+53)],fill=(32,25,31,255),width=2)
    u,v,_,_=REGIONS['muzzle_side']
    d.polygon([(u,v+42),(u+21,v+45),(u+42,v+48),(u+63,v+38),(u+63,v+63),(u,v+63)],fill=(40,36,43,255))
    d.line([(u+1,v+45),(u+22,v+48),(u+40,v+49)],fill=(81,73,76,255),width=1)
    for x,y in [(5,22),(17,27),(29,32),(39,20),(51,15)]:
        d.polygon([(u+x,v+y),(u+x+7,v+y-4),(u+x+9,v+y-4),(u+x+4,v+y+1)],fill=(77,77,82,255))
    u,v,_,_=REGIONS['orbital']
    d.polygon([(u+4,v+14),(u+29,v+11),(u+45,v+17),(u+50,v+27),(u+19,v+33),(u+5,v+28)],fill=(20,22,28,255))
    d.polygon([(u+6,v+22),(u+29,v+19),(u+42,v+22),(u+33,v+26),(u+13,v+28)],fill=(190,5,11,255))
    d.line([(u+12,v+23),(u+29,v+22),(u+35,v+23)],fill=(255,39,32,255),width=2)
    d.polygon([(u+4,v+13),(u+29,v+8),(u+48,v+16),(u+34,v+14),(u+15,v+17)],fill=(77,79,87,255))
    for pts in [[(5,39),(18,33),(29,34),(17,40)],[(34,41),(44,33),(56,29),(51,36),(42,42)],[(14,54),(25,46),(34,43),(27,52)]]:
        d.polygon([(u+a,v+b) for a,b in pts],fill=(65,67,76,255))
    u,v,_,_=REGIONS['pinna']
    d.polygon([(u+8,v+52),(u+12,v+18),(u+31,v+4),(u+54,v+8),(u+46,v+40),(u+29,v+58)],fill=(24,22,31,255))
    d.polygon([(u+17,v+44),(u+22,v+20),(u+36,v+12),(u+43,v+12),(u+35,v+41),(u+26,v+49)],fill=(49,37,49,255))
    d.line([(u+8,v+54),(u+9,v+23),(u+29,v+3)],fill=(89,87,96,255),width=2)
    for name,col in [('gum',(48,28,36,255)),('tongue',(93,55,65,255))]:
        u,v,x,y=REGIONS[name];d.rectangle((u,v,x-1,y-1),fill=col)
        d.line([(u+4,v+5),(x-5,y-7)],fill=tuple(a+13 for a in col[:3])+(255,),width=2)
    # Deliberately irregular dental series: two dominant canines, staggered lengths.
    upper=[(0,6,16),(9,7,23),(20,6,19),(30,10,51),(44,6,26),(54,7,20),(64,6,29),(74,7,22),(85,6,25),(95,8,36),(107,6,20),(117,7,16)]
    lower=[(2,6,19),(12,6,24),(22,9,42),(35,6,22),(45,7,29),(56,6,21),(66,7,26),(77,6,20),(87,8,33),(99,6,23),(109,7,19),(120,5,15)]
    for name,series,up in [('teeth_upper',upper,True),('teeth_lower',lower,False)]:
        u,v,x,y=REGIONS[name];root=v+4 if up else y-5
        d.rectangle((u,root-2,x-1,root+2),fill=(68,34,42,255))
        for a,w,length in series:
            tip=root+length if up else root-length
            d.polygon([(u+a,root),(u+a+w,root),(u+a+w*.65,tip-3 if up else tip+3),(u+a+w*.35,tip)],fill=(202,190,166,255))
            d.line([(u+a+1,root),(u+a+w*.35,tip)],fill=(231,221,199,255),width=1)
    for name,series,up in [('teeth_front_upper',[(2,5,28),(11,6,35),(21,5,23),(31,6,27),(42,5,21),(52,8,37)],True),
                           ('teeth_front_lower',[(3,5,24),(13,5,30),(23,6,20),(34,5,25),(44,6,22),(54,6,32)],False)]:
        u,v,x,y=REGIONS[name];root=v+3 if up else y-4
        d.rectangle((u+1,root-2,x-2,root+2),fill=(68,34,42,255))
        for a,w,length in series:
            tip=root+length if up else root-length
            d.polygon([(u+a,root),(u+a+w,root),(u+a+w*.3,tip)],fill=(215,202,177,255))
    u,v,_,_=REGIONS['fringe']
    fringe=[(0,0),(63,0),(63,30),(60,35),(55,38),(50,39),(51,44),(55,50),(50,49),(43,44),(40,44),
      (39,50),(36,56),(31,62),(30,54),(27,49),(22,48),(18,53),(12,57),(13,50),(12,46),(6,45),(0,48)]
    d.polygon([(u+a,v+b) for a,b in fringe],fill=(48,50,57,255))
    for pts in [[(3,6),(9,6),(19,18),(26,37),(29,50),(24,43),(18,29),(10,17)],
                [(26,6),(31,6),(40,19),(44,33),(49,43),(43,39),(36,24)],
                [(45,7),(50,7),(56,18),(59,30),(55,32),(51,22)]]:
        d.polygon([(u+a,v+b) for a,b in pts],fill=(69,72,80,255))
    for key,outline in [
      ('malar_fringe',[(0,0),(63,0),(63,12),(57,12),(57,15),(53,18),(48,18),(50,23),(44,22),(39,19),(39,24),(36,29),(32,31),(28,24),(24,21),(19,26),(14,27),(14,23),(9,20),(2,22),(0,18)]),
      ('jaw_fringe',[(0,0),(31,0),(31,35),(29,40),(23,45),(21,51),(16,61),(16,49),(12,46),(7,52),(3,57),(4,47),(2,40),(0,37)])]:
        u,v,x,y=REGIONS[key];d.polygon([(u+a,v+b) for a,b in outline],fill=(45,48,55,255))
        if key=='malar_fringe':
            d.polygon([(u+4,v+3),(u+13,v+3),(u+25,v+13),(u+31,v+25),(u+21,v+16)],fill=(68,71,80,255))
            d.polygon([(u+29,v+3),(u+36,v+3),(u+47,v+13),(u+43,v+17)],fill=(60,64,73,255))
        else:d.polygon([(u+4,v+4),(u+10,v+5),(u+19,v+27),(u+18,v+45),(u+13,v+30)],fill=(66,69,77,255))
    u,v,_,_=REGIONS['ear_tip']
    d.polygon([(u+7,v+63),(u+1,v+45),(u+7,v+26),(u+22,v+8),(u+43,v),(u+51,v+18),(u+61,v+43),(u+58,v+63)],fill=(51,53,60,255))
    d.polygon([(u+13,v+60),(u+10,v+43),(u+18,v+25),(u+39,v+8),(u+43,v+24),(u+49,v+46),(u+47,v+60)],fill=(27,25,33,255))
    d.line([(u+8,v+48),(u+12,v+29),(u+25,v+12),(u+39,v+3)],fill=(88,88,97,255),width=2)
    gray=np.array(atlas);em=np.zeros_like(gray)
    red=(gray[:,:,0]>150)&(gray[:,:,1]<55)&(gray[:,:,2]<55)&(gray[:,:,3]>0);em[red]=gray[red]
    for name,(u,v,x,y) in REGIONS.items():
        color=(163,169,174) if name.startswith('coat') or name in ['fringe','ear_tip','pinna'] else (145,152,158)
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
        # The right face of an anatomical pair has matching front/back direction.
        if face=='west' and not q.get('plane') and name in ['orbital','muzzle_side']:uv=[uv[2],uv[1],uv[0],uv[3]]
        if q.get('plane')=='x' and face=='west':uv=[uv[2],uv[1],uv[0],uv[3]]
        if q.get('plane')=='z' and face=='south':uv=[uv[2],uv[1],uv[0],uv[3]]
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
        bb,geo=io.serialize(bones,texture,'hyde_head_'+key)
        (OUT/('hyde_head_'+key+'.bbmodel')).write_text(json.dumps(bb,indent=2),encoding='utf8')
        (OUT/('hyde_head_'+key+'.geo.json')).write_text(json.dumps(geo,indent=2),encoding='utf8')
        for mode,tex in [('preliminary',texture),('neutral',clay)]:
            (OUT/mode).mkdir(exist_ok=True)
            for view,yaw,pitch in [('frontal',180,0),('lateral',90,0),('tres_quartos',140,10)]:
                io.render(bones,tex,yaw,pitch,size=(1100,900),scale=31,center=(0,6,-.7),
                  label=view.replace('_',' ')+' · '+('mandíbula aberta' if opened else 'mandíbula fechada'),neutral=mode=='neutral',head=True).save(OUT/mode/(view+'_'+key+'.png'))
    for mode in ['preliminary','neutral']:
        sheet=Image.new('RGB',(1980,1080),(230,232,230))
        for row,pose in enumerate(['closed','open']):
            for col,view in enumerate(['frontal','lateral','tres_quartos']):
                tile=Image.open(OUT/mode/(view+'_'+pose+'.png')).resize((660,540),Image.Resampling.LANCZOS);sheet.paste(tile,(col*660,row*540))
        sheet.save(OUT/('prancha_'+mode+'.png'))
    cubes=[q for b in B for q in b['cubes']]
    (OUT/'authored-head.json').write_text(json.dumps({'concept':'v11','scope':'head only; body suspended','bones':B,'regions':REGIONS,'jaw_open_degrees':31},indent=2),encoding='utf8')
    counts={'elements':len(cubes),'solid_cubes':sum(not q.get('plane') for q in cubes),'alpha_planes':sum(bool(q.get('plane')) for q in cubes),'bones':len(B),'meshes':0,'integration':False}
    (OUT/'measurements.json').write_text(json.dumps(counts,indent=2),encoding='utf8');print(json.dumps(counts))

if __name__=='__main__':main()
