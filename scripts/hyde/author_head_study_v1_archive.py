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
OUT=ROOT/'docs/hyde/model/04_head/study_01'
OUT.mkdir(parents=True,exist_ok=True)
REGIONS={'coat':(0,0,64,64),'coat_top':(64,0,128,64),'coat_under':(128,0,192,64),
 'muzzle_front':(192,0,256,64),'muzzle_side':(0,64,64,128),
 'orbital':(64,64,128,128),'pinna':(128,64,192,128),
 'gum':(192,64,224,96),'tongue':(224,64,256,96),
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
c(head,'sagittal_forehead',[0,8.8,-1.5],[5.5,2.3,7.2],(-20,0,0),why='Low sloping forehead continues into the nasal bridge; not an applied armor ridge.')
c(head,'nasal_bridge',[0,6.85,-6.3],[4.6,2.7,8.0],(-13,0,0),why='Developed nasal section descending from forehead into the upper muzzle, not a painted flat cranial front.')
c(head,'premaxillary_section',[0,5.8,-10.45],[5.1,2.7,3.8],(-7,0,0),mat='muzzle_side',
  why='Terminal upper muzzle changes section again. The nose/nostrils are painted on this facial volume, not a separate nose cube.',faces={'north':'muzzle_front','up':'muzzle_side'})
c(head,'hard_palate',[0,4.1,-6.6],[4.5,.7,9.6],(-7,0,0),'gum',why='Dark upper oral roof behind the exposed dental bands; gives a real cavity when the jaw opens.')
for s,side in [(1,'L'),(-1,'R')]:
    c(head,'temporal_section_'+side,[s*2.65,7.5,.8],[5.2,6.4,8.4],(-12,s*12,s*-12),
      why='Converging temporal half: posterior width narrows toward the face with three-axis rotation, following reference section changes.')
    c(head,'zygomatic_cheek_'+side,[s*4.1,5.4,-.5],[3.6,4.3,6.5],(12,s*14,s*-24),
      why='Oblique cheek links temporal region, upper jaw and posterior mandibular attachment; part of the cranial contour, not a surface plate.')
    c(head,'maxillary_sweep_'+side,[s*2.45,5.65,-6.1],[3.5,3.2,8.5],(-4,s*13,s*7),'muzzle_side',
      why='Upper dental/maxillary mass converges forward from the cheek, creating the Warg muzzle without copying a wolf head literally.')
    c(head,'orbital_plane_'+side,[s*4.0,8.1,-2.7],[2.5,2.8,4.4],(-12,s*28,s*-18),
      why='Recessed lateral orbital plane turns toward the front; the eye is painted once on its outward face, under its own sloping upper edge.',
      faces={('east' if s==1 else 'west'):'orbital'})
    # Coherent, short peripheral fur wedges: alpha creates tufts, not solid spikes.
    c(head,'temporal_fur_edge_'+side,[s*5.5,5.3,2.4],[0,7.0,7.3],(-10,s*19,s*12),'fringe',
      why='Broad grouped fur edge extends the rear cheek silhouette and blends the mandibular hinge without a leonine mane.',plane='x')
    c(head,'malar_fur_edge_'+side,[s*4.85,3.7,-.45],[0,5.1,5.5],(-29,s*30,s*23),'fringe',
      why='Short descending cheek tuft changes the lower outline; follows cheek flow instead of tiling small muscle cubes.',plane='x')
    ear=bone('ear_'+side,[s*4.4,10.1,2.7],'head')
    c(ear,'auricular_root_'+side,[s*4.65,10.2,3.0],[3.6,3.4,4.0],(32,s*18,s*-16),
      why='Thick fleshy auricular root buried in cranial fur; anchors an actual volumetric ear.')
    c(ear,'pinna_fold_'+side,[s*5.8,11.7,4.8],[2.2,4.4,1.4],(57,s*24,s*-18),'pinna',
      why='Broad folded ear body swept backward, with visible thickness and an inner concavity painted on its front plane.')
    c(ear,'pinna_sidewall_'+side,[s*6.2,12.8,6.3],[0,10.2,1.7],(57,s*24,s*-18),'ear_tip',
      why='Tapered sidewall makes the distal auricle readable in profile and gives depth to its thin cartilaginous point.',plane='x')
    c(ear,'pinna_point_'+side,[s*6.2,12.8,6.3],[4.4,10.2,0],(57,s*24,s*-18),'ear_tip',
      why='Transparent taper completes the existing ear blade, preserving a pointed soft-tissue silhouette rather than a horn.',plane='z')

jaw=bone('jaw',[0,4.3,.8],'head')
for s,side in [(1,'L'),(-1,'R')]:
    c(jaw,'ascending_ramus_'+side,[s*3.65,3.0,.0],[2.6,4.9,4.4],(-12,s*11,s*-15),
      why='Ascending posterior ramus rises into the cheek at the hinge; remains connected in both closed and open poses.')
    c(jaw,'mandibular_corpus_'+side,[s*2.55,2.85,-6.0],[2.15,2.4,10.3],(-5,s*11,s*-5),
      why='Paired lower mandibular bodies taper toward the symphysis; avoids a second full-width box below the skull.')
    c(jaw,'mandibular_fur_'+side,[s*3.3,1.8,-.2],[0,4.2,5.8],(-30,s*19,s*17),'fringe',
      why='A limited chin/ramus fur contour hides the anatomical hinge seam, while moving with the mandible.',plane='x')
c(jaw,'mandibular_symphysis',[0,2.5,-10.3],[4.45,1.9,3.8],(-6,0,0),'muzzle_side',
  why='Rounded-by-section chin/symphysis joins both mandibular bodies at the narrowed tip.')
c(jaw,'oral_floor',[0,3.25,-6.1],[3.7,.65,9.4],(-2,0,0),'gum',why='Lower oral floor sits between the mandibular bodies, not across their external contour.')
c(jaw,'tongue_root',[0,3.63,-2.4],[2.5,.55,3.9],(-8,0,0),'tongue',why='Subdued tongue root reveals oral depth in the open view.')
c(jaw,'tongue_body',[0,3.65,-5.8],[2.2,.45,3.5],(3,0,0),'tongue',why='Short tongue continuation stays inside the dental arcade rather than filling the mouth with a solid block.')

# Each arcade is its own zero-thickness UV block, slightly outside the oral edges.
for s,side in [(1,'L'),(-1,'R')]:
    c(head,'upper_dental_band_'+side,[s*3.95,4.02,-7.1],[0,2.35,10.1],(-2,s*13,0),'teeth_upper',
      why='Independent zero-thickness upper arcade: irregular teeth painted as negative-space cutouts, inspired by Scourge Beast.',plane='x')
    c(jaw,'lower_dental_band_'+side,[s*3.85,3.75,-7.0],[0,1.9,10.0],(-3,s*11,0),'teeth_lower',
      why='Independent lower arcade follows the tapered jaw and articulates around the posterior ramus pivot.',plane='x')
c(head,'upper_front_arcade',[0,4.2,-12.52],[4.7,2.2,0],(-7,0,0),'teeth_front_upper',why='Separate front upper dental plane, slightly forward of the upper muzzle, not individual solid tooth blocks.',plane='z')
c(jaw,'lower_front_arcade',[0,3.5,-12.31],[4.2,1.7,0],(-6,0,0),'teeth_front_lower',why='Separate front lower dental plane joins the two lateral rows and moves with the chin.',plane='z')

def paint():
    atlas=Image.new('RGBA',(256,256));d=ImageDraw.Draw(atlas)
    for name,color in [('coat',(52,54,60)),('coat_top',(64,66,72)),('coat_under',(33,35,41)),('muzzle_side',(59,60,65)),('muzzle_front',(57,58,63)),('orbital',(53,55,62)),('pinna',(44,44,51))]:
        u,v,x,y=REGIONS[name];d.rectangle((u,v,x-1,y-1),fill=color+(255,))
    # Explicit flowing fur clusters. No noise generator, no imported asset pixels.
    clusters=[[(3,12),(10,5),(19,3),(14,9),(7,15)],[(19,20),(27,11),(38,9),(31,16),(24,23)],
      [(40,15),(50,5),(60,5),(55,10),(48,16)],[(0,33),(8,24),(18,19),(12,27),(5,35)],
      [(28,38),(37,25),(47,21),(42,29),(34,39)],[(47,41),(56,30),(63,27),(62,32),(54,43)],
      [(5,57),(14,43),(22,37),(18,45),(12,56)],[(28,62),(35,50),(44,42),(41,51),(36,60)],[(48,61),(55,50),(63,46),(60,54),(55,62)]]
    for name,base in [('coat',52),('coat_top',64),('coat_under',33)]:
        u,v,_,_=REGIONS[name]
        for pts in clusters:d.polygon([(u+a,v+b) for a,b in pts],fill=(base+7,base+9,base+14,255))
        for x,y in [(10,11),(29,15),(51,10),(7,29),(38,29),(16,47),(37,52)]:
            d.line([(u+x,v+y),(u+x-4,v+y+5)],fill=(base+11,base+12,base+17,255),width=1)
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
    fringe=[(0,0),(63,0),(63,39),(56,34),(59,51),(48,45),(49,60),(36,49),(31,63),(23,50),(12,57),(12,42),(0,46)]
    d.polygon([(u+a,v+b) for a,b in fringe],fill=(48,50,57,255))
    for a,b in [(6,8),(21,5),(37,8),(51,6)]:
        d.polygon([(u+a,v+b),(u+a+5,v+b),(u+a+10,v+43),(u+a+4,v+36)],fill=(72,74,81,255))
    u,v,_,_=REGIONS['ear_tip']
    d.polygon([(u+3,v+62),(u+9,v+30),(u+32,v),(u+49,v+25),(u+60,v+62)],fill=(51,53,60,255))
    d.polygon([(u+15,v+60),(u+23,v+30),(u+32,v+9),(u+41,v+36),(u+46,v+60)],fill=(27,25,33,255))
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
        uv=list(REGIONS[name])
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
