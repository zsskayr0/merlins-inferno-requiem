"""Technical cube IO/rasterization reused independently of rejected artistic geometry."""
import io,base64,math,uuid
import numpy as np
from PIL import Image,ImageDraw,ImageFont
from reference_renderer import matrix_rotation,transform
FACES={"north":(0,1,2,3),"south":(5,4,7,6),"west":(4,0,3,7),"east":(1,5,6,2),"up":(3,2,6,7),"down":(4,5,1,0)}
REGIONS={}
uid=lambda s:str(uuid.uuid5(uuid.NAMESPACE_URL,"hyde-head-study/"+s))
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

def euler(r):
    y=math.asin(float(np.clip(-r[2,0],-1,1)))
    return [math.degrees(math.atan2(r[2,1],r[2,2])),math.degrees(y),math.degrees(math.atan2(r[1,0],r[0,0]))]

def serialize(bones,image,name):
    width,height=image.size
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
        'model_identifier':name,'resolution':{'width':width,'height':height},'elements':elems,'outliner':[nodes[b['name']] for b in bones if not b.get('parent')],
        'textures':[{'name':'hyde_head_preliminary.png','uuid':uid('texture'),'id':'0','mode':'bitmap','saved':True,'internal':True,
        'width':width,'height':height,'uv_width':width,'uv_height':height,'source':'data:image/png;base64,'+base64.b64encode(stream.getvalue()).decode()}],
        'animations':[],'credit':'Hyde head study, preliminary texture; head-only candidate, no entity integration.'}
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
        'texture_width':width,'texture_height':height,'visible_bounds_width':8,'visible_bounds_height':5,'visible_bounds_offset':[0,1.5,0]},'bones':geo}]}

def points(q):
    x,y,z=q['origin'];a,b,d=q['size']
    v=np.array([[x,y,z,1],[x+a,y,z,1],[x+a,y+b,z,1],[x,y+b,z,1],
                [x,y,z+d,1],[x+a,y,z+d,1],[x+a,y+b,z+d,1],[x,y+b,z+d,1]])
    return (transform(q['pivot'],q['rotation'])@v.T).T[:,:3]

def blockbench_face_uv(face,rect):
    u,v,x,y=rect
    if face in ['north','south','east','west']:
        return np.array([[x,y],[u,y],[u,v],[x,v]],float)
    return np.array([[u,v],[x,v],[x,y],[u,y]],float)

def render(bones,texture,yaw=145,pitch=16,size=(1200,800),scale=12.2,center=(0,15,5),label='',neutral=False,comparison=False,head=False,heading='HYDE / ESTUDO CRANIANO'):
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
            uv=blockbench_face_uv(face,rect)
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
                uu=np.clip((aa*t[0,0]+bb*t[1,0]+cc*t[2,0]).astype(int),0,tex.shape[1]-1);vv=np.clip((aa*t[0,1]+bb*t[1,1]+cc*t[2,1]).astype(int),0,tex.shape[0]-1)
                pixel=tex[vv,uu];hit=(aa>=-1e-5)&(bb>=-1e-5)&(cc>=-1e-5)&(zz>zbuf[ya:yb+1,xa:xb+1])&(pixel[:,:,3]>128)
                color=np.clip(pixel[:,:,:3]*shade,0,255).astype(np.uint8)
                if not neutral:
                    emissive=(pixel[:,:,0]>140)&(pixel[:,:,1]<60)&(pixel[:,:,2]<70)
                    color[emissive]=pixel[:,:,:3][emissive]
                if q.get('player'):color[:]=(131,149,158)
                canvas[ya:yb+1,xa:xb+1][hit]=color[hit];zbuf[ya:yb+1,xa:xb+1][hit]=zz[hit]
    image=Image.fromarray(canvas);d=ImageDraw.Draw(image);font=ImageFont.truetype('C:/Windows/Fonts/segoeui.ttf',20)
    d.text((26,20),heading+' / '+('NEUTRO' if neutral else 'TEXTURA PRELIMINAR'),font=font,fill=(56,70,80))
    d.text((26,h-35),label,font=font,fill=(60,75,84));return image
