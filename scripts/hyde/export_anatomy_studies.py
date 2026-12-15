"""Serialize and photograph explicitly authored Stage 2 volumes.

No anatomy generation, presets, randomization, morphing or reference-asset imports.
Every anatomical volume, pivot, orientation and purpose is in the three anatomy.json
documents. This file only converts coordinates/formats and produces comparable views.
It never writes into src/, never launches Blockbench or Minecraft.
"""
from __future__ import annotations
import base64
import copy
import io
import json
import math
from pathlib import Path
import uuid
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from reference_renderer import matrix_rotation, transform

ROOT = Path(__file__).resolve().parents[2]
STUDIES = ROOT / 'docs/hyde/explorations/02'
PALETTE = {'body': (176, 171, 158, 255), 'skull': (153, 153, 148, 255),
           'horn': (202, 198, 184, 255), 'membrane': (113, 132, 142, 255),
           'eye': (48, 53, 57, 255), 'player': (117, 147, 156, 255)}
FACES = {'north': (0,1,2,3), 'south': (5,4,7,6), 'west': (4,0,3,7),
         'east': (1,5,6,2), 'up': (3,2,6,7), 'down': (4,5,1,0)}
PANEL = (800, 700)
SCALE = 10.2
FONT = ImageFont.truetype('C:/Windows/Fonts/segoeui.ttf', 17)
SMALL = ImageFont.truetype('C:/Windows/Fonts/segoeui.ttf', 14)
TITLE = ImageFont.truetype('C:/Windows/Fonts/segoeuib.ttf', 23)


def uid(key): return str(uuid.uuid5(uuid.NAMESPACE_URL, 'hyde-stage2/' + key))
def tile(material):
    n = list(PALETTE).index(material)
    return [4 * (n % 4), 4 * (n // 4)]


def matrices(data, pose):
    world = {}
    for b in data['bones']:
        p = pose.get(b['name'], {})
        rot = np.array(b.get('rotation', [0,0,0])) + p.get('rotation', [0,0,0])
        m = transform(b['pivot'], rot, p.get('position', [0,0,0]))
        world[b['name']] = world.get(b.get('parent'), np.eye(4)) @ m
    return world


def xyz(c):
    x,y,z = c['origin']; dx,dy,dz = c['size']
    return np.array([(x,y,z,1),(x+dx,y,z,1),(x+dx,y+dy,z,1),(x,y+dy,z,1),
                     (x,y,z+dz,1),(x+dx,y,z+dz,1),(x+dx,y+dy,z+dz,1),(x,y+dy,z+dz,1)])


def surface_cubes(data, pose):
    world = matrices(data, pose)
    result = []
    for b in data['bones']:
        for c in b.get('cubes', []):
            m = world[b['name']] @ transform(c.get('pivot', [0,0,0]), c.get('rotation', [0,0,0]))
            result.append((c, m, (m @ xyz(c).T).T[:,:3]))
    return result


def to_geo(data):
    # Inverse of GeckoLib's BakedModelFactory. The study is authored in a single,
    # ordinary editor coordinate space; both bone and cube transforms are converted.
    bones = []
    for b in data['bones']:
        p = b['pivot']; r = b.get('rotation', [0,0,0])
        out = {'name': b['name'], 'pivot': [-p[0],p[1],p[2]], 'rotation': [-r[0],-r[1],r[2]]}
        if 'parent' in b: out['parent'] = b['parent']
        if b.get('cubes'):
            out['cubes'] = []
            for c in b['cubes']:
                o,s = c['origin'],c['size']; p = c.get('pivot', [0,0,0]); r = c.get('rotation',[0,0,0])
                out['cubes'].append({'origin':[-o[0]-s[0],o[1],o[2]], 'size':s,
                    'pivot':[-p[0],p[1],p[2]], 'rotation':[-r[0],-r[1],r[2]],
                    'uv':{f:{'uv':tile(c['material']), 'uv_size':[3,3]} for f in FACES}})
        bones.append(out)
    return {'format_version':'1.12.0','minecraft:geometry':[{'description':{
        'identifier':'geometry.'+data['id'],'texture_width':16,'texture_height':16,
        'visible_bounds_width':6,'visible_bounds_height':4,'visible_bounds_offset':[0,1,0]},'bones':bones}]}


def euler(r):
    # R = Rz @ Ry @ Rx; degrees, used only to serialize a static study pose.
    y = math.asin(float(np.clip(-r[2,0],-1,1)))
    x = math.atan2(r[2,1],r[2,2]); z = math.atan2(r[1,0],r[0,0])
    return [float(round(math.degrees(a),7)) for a in [x,y,z]]


def bake_pose(data, pose):
    out = copy.deepcopy(data)
    world = matrices(data, pose)
    for original,b in zip(data['bones'],out['bones']):
        b['pivot'] = (world[b['name']] @ np.array([*original['pivot'],1]))[:3].tolist()
        b['rotation'] = [0,0,0]
        for source,c in zip(original.get('cubes',[]),b.get('cubes',[])):
            m = world[b['name']] @ transform(source.get('pivot',[0,0,0]),source.get('rotation',[0,0,0]))
            center = m @ np.array([*(np.array(source['origin']) + np.array(source['size'])/2),1])
            c['origin'] = (center[:3]-np.array(source['size'])/2).tolist()
            c['pivot'] = center[:3].tolist()
            c['rotation'] = euler(m[:3,:3])
    return out


def to_bbmodel(data, texture):
    groups, elements, nodes = [], [], {}
    for b in data['bones']:
        key = data['id']+'/'+b['name']; gid = uid(key)
        g = {'name':b['name'],'uuid':gid,'origin':b['pivot'],'rotation':b.get('rotation',[0,0,0]),
             'visibility':True,'export':True,'isOpen':False}
        groups.append(g); node = {'uuid':gid,'children':[]}; nodes[b['name']] = node
        if 'parent' in b: nodes[b['parent']]['children'].append(node)
        for c in b.get('cubes',[]):
            eid = uid(key+'/'+c['name']); uv = tile(c['material'])
            elements.append({'name':c['name'],'type':'cube','uuid':eid,'from':c['origin'],
                'to':(np.array(c['origin'])+c['size']).tolist(),'origin':c.get('pivot',[0,0,0]),
                'rotation':c.get('rotation',[0,0,0]),'box_uv':False,'autouv':0,'color':list(PALETTE).index(c['material']),
                'visibility':True,'export':True,
                'faces':{f:{'uv':[*uv,uv[0]+3,uv[1]+3],'texture':0} for f in FACES},
                'comment':c['why']})
            node['children'].append(eid)
    buffer = io.BytesIO(); texture.save(buffer,format='PNG')
    return {'meta':{'format_version':'5.0','model_format':'bedrock','box_uv':False},
            'name':data['id'],'model_identifier':data['id'],'resolution':{'width':16,'height':16},
            'elements':elements,'groups':groups,'outliner':[nodes[b['name']] for b in data['bones'] if 'parent' not in b],
            'textures':[{'name':'neutral_materials.png','id':'0','uuid':uid('neutral-materials'),
                'width':16,'height':16,'uv_width':16,'uv_height':16,
                'source':'data:image/png;base64,'+base64.b64encode(buffer.getvalue()).decode()}], 'animations':[]}


def player():
    # Measurement mannequin only: 28.8u = 1.8 blocks. Identical in all three studies.
    cubes = [('head',[-3,22.8,-3],[6,6,6]),('torso',[-3.5,13.8,-2],[7,9,4]),
             ('left_arm',[3.5,12.8,-1.75],[2.5,10,3.5]),('right_arm',[-6,12.8,-1.75],[2.5,10,3.5]),
             ('left_leg',[.4,0,-1.7],[2.8,13.8,3.4]),('right_leg',[-3.2,0,-1.7],[2.8,13.8,3.4])]
    return {'bones':[{'name':'mannequin','pivot':[0,0,0],'cubes':[
        {'name':n,'origin':(np.array(o)+[-38,0,10]).tolist(),'size':s,'material':'player'} for n,o,s in cubes]}]}


def draw_view(data, pose, yaw, pitch, center=(0,14,-2), comparison=False, silhouette=False):
    w,h = PANEL; bg=(232,232,227)
    canvas = np.full((h,w,3),bg,dtype=np.uint8); depthbuf=np.full((h,w),-1e9)
    view=matrix_rotation((pitch,0,0)) @ matrix_rotation((0,yaw,0))
    center=np.array(center) @ view.T
    source=surface_cubes(data,pose)
    if comparison: source += surface_cubes(player(),{})
    polygons=[]
    for c,m,points in source:
        projected=points @ view.T
        for face,indices in FACES.items():
            verts=projected[list(indices)]
            normal=-np.cross(points[indices[1]]-points[indices[0]],points[indices[2]]-points[indices[0]])
            n=np.linalg.norm(normal)
            if n < 1e-10: continue
            normal /= n
            light=.53+.47*max(0,float(normal @ np.array([-.35,.83,-.43])))
            color=np.array((43,47,49) if silhouette else PALETTE[c['material']][:3])
            polygons.append((verts,np.clip(color*(1 if silhouette else light),0,255).astype(np.uint8)))
    # Common studio floor grid, projected using the exact same fixed camera and scale.
    back=Image.fromarray(canvas); dr=ImageDraw.Draw(back)
    def screen(p):
        v=np.array(p)@view.T
        return ((v[0]-center[0])*SCALE+w/2,-(v[1]-center[1])*SCALE+h/2)
    if pitch < 80:
        for q in range(-48,65,16):
            dr.line([screen((q,0,-48)),screen((q,0,48))],fill=(212,213,208),width=1)
            dr.line([screen((-48,0,q)),screen((64,0,q))],fill=(212,213,208),width=1)
    canvas=np.array(back)
    for verts,color in polygons:
        pts=verts.copy(); pts[:,0]=(verts[:,0]-center[0])*SCALE+w/2; pts[:,1]=-(verts[:,1]-center[1])*SCALE+h/2
        for tri in [(0,1,2),(0,2,3)]:
            v=pts[list(tri)]
            x0,x1=max(0,int(v[:,0].min())),min(w-1,math.ceil(v[:,0].max()))
            y0,y1=max(0,int(v[:,1].min())),min(h-1,math.ceil(v[:,1].max()))
            if x1<x0 or y1<y0: continue
            yy,xx=np.mgrid[y0:y1+1,x0:x1+1]
            d=(v[1,1]-v[2,1])*(v[0,0]-v[2,0])+(v[2,0]-v[1,0])*(v[0,1]-v[2,1])
            if abs(d)<1e-9: continue
            a=((v[1,1]-v[2,1])*(xx-v[2,0])+(v[2,0]-v[1,0])*(yy-v[2,1]))/d
            b=((v[2,1]-v[0,1])*(xx-v[2,0])+(v[0,0]-v[2,0])*(yy-v[2,1]))/d
            c=1-a-b; z=a*v[0,2]+b*v[1,2]+c*v[2,2]
            mask=(a>=-.0001)&(b>=-.0001)&(c>=-.0001)&(z>depthbuf[y0:y1+1,x0:x1+1])
            canvas[y0:y1+1,x0:x1+1][mask]=color; depthbuf[y0:y1+1,x0:x1+1][mask]=z[mask]
    return Image.fromarray(canvas)


VIEWS=[('lateral','Lateral',90,0,'rest'),('frontal','Frontal',180,0,'rest'),
       ('traseira','Traseira',0,0,'rest'),('tres_quartos','Três quartos',145,14,'rest'),
       ('superior_aberto','Superior · patágio aberto',180,90,'glide'),
       ('corrida','Estudo de corrida',90,0,'run'),('planagem','Estudo de planagem',145,26,'glide'),
       ('escala','Escala · jogador de 1,80 m',145,12,'rest')]


def export(folder):
    path=folder/'anatomy.json'; data=json.loads(path.read_text(encoding='utf8'))
    seen=set()
    for b in data['bones']:
        assert b['name'] not in seen
        assert 'parent' not in b or b['parent'] in seen
        seen.add(b['name'])
        for c in b.get('cubes',[]):
            assert c['why'] and all(s>0 for s in c['size'])
    tex=Image.new('RGBA',(16,16),PALETTE['body']); d=ImageDraw.Draw(tex)
    for name,color in PALETTE.items():
        u,v=tile(name); d.rectangle((u,v,u+3,v+3),fill=color)
    tex.save(folder/'neutral_materials.png')
    for pose in ['rest','run','glide']:
        selected=data if pose=='rest' else bake_pose(data,data['poses'][pose])
        stem=data['id']+('' if pose=='rest' else '_pose_'+pose)
        (folder/(stem+'.bbmodel')).write_text(json.dumps(to_bbmodel(selected,tex),indent=2,ensure_ascii=False)+'\n',encoding='utf8')
        (folder/(stem+'.geo.json')).write_text(json.dumps(to_geo(selected),indent=2,ensure_ascii=False)+'\n',encoding='utf8')
    sheet=Image.new('RGB',(4*PANEL[0],2*PANEL[1]+70),(246,245,239))
    ImageDraw.Draw(sheet).text((25,14),data['title']+'  /  exploração anatômica · materiais sólidos',font=TITLE,fill=(35,40,44))
    for i,(name,label,yaw,pitch,pose) in enumerate(VIEWS):
        center=(-12,14,2) if name=='escala' else (0,14,-2)
        panel=draw_view(data,{} if pose=='rest' else data['poses'][pose],yaw,pitch,center, name=='escala')
        pd=ImageDraw.Draw(panel); pd.text((20,15),label,font=FONT,fill=(40,45,48))
        pd.text((20,PANEL[1]-29),'16 u = 1 bloco · câmera/escala fixas entre A/B/C',font=SMALL,fill=(85,89,89))
        panel.save(folder/(name+'.png')); sheet.paste(panel,(i%4*PANEL[0],70+i//4*PANEL[1]))
    sheet.save(folder/'prancha.png')
    allrest=np.concatenate([v for c,m,v in surface_cubes(data,{})]); allglide=np.concatenate([v for c,m,v in surface_cubes(data,data['poses']['glide'])])
    stats={'id':data['id'],'title':data['title'],'cubes':sum(len(b.get('cubes',[])) for b in data['bones']),
        'bones':len(data['bones']),'rest_bounds_units':[allrest.min(0).tolist(),allrest.max(0).tolist()],
        'glide_bounds_units':[allglide.min(0).tolist(),allglide.max(0).tolist()],
        'camera_pixels_per_unit':SCALE,'panel_pixels':PANEL,'player_height_units':28.8,
        'purpose_per_cube':{c['name']:c['why'] for b in data['bones'] for c in b.get('cubes',[])}}
    (folder/'measurements.json').write_text(json.dumps(stats,indent=2,ensure_ascii=False)+'\n',encoding='utf8')
    print(data['title'],stats['cubes'],'cubos /',stats['bones'],'bones')
    return data,stats


def main():
    models=[export(STUDIES/n) for n in ['a_ursina','b_primordial','c_abissal']]
    summary=Image.new('RGB',(3*PANEL[0],3*PANEL[1]+70),(246,245,239))
    for j,(data,stats) in enumerate(models):
        ImageDraw.Draw(summary).text((j*PANEL[0]+20,15),data['title']+f" · {stats['cubes']} cubos / {stats['bones']} bones",font=TITLE,fill=(35,40,44))
        for i,(label,yaw,pitch,pose) in enumerate([('Perfil',90,0,{}),('Três quartos',145,14,{}),('Patágio aberto',180,90,data['poses']['glide'])]):
            im=draw_view(data,pose,yaw,pitch)
            ImageDraw.Draw(im).text((20,15),label,font=FONT,fill=(40,45,48))
            summary.paste(im,(j*PANEL[0],70+i*PANEL[1]))
    summary.save(STUDIES/'comparacao.png')
    overview=Image.new('RGB',(3*PANEL[0],490),(246,245,239))
    for j,(data,stats) in enumerate(models):
        im=draw_view(data,{},145,14).crop((0,140,800,560))
        overview.paste(im,(j*PANEL[0],70))
        ImageDraw.Draw(overview).text((j*PANEL[0]+20,15),data['title']+f" · {stats['cubes']} cubos / {stats['bones']} bones",font=TITLE,fill=(35,40,44))
    overview.save(STUDIES/'visao_geral.png')
    silhouettes=Image.new('RGB',(3*PANEL[0],3*PANEL[1]+70),(246,245,239))
    for j,(data,stats) in enumerate(models):
        ImageDraw.Draw(silhouettes).text((j*PANEL[0]+20,15),data['title'],font=TITLE,fill=(35,40,44))
        for i,(label,yaw,pitch,pose) in enumerate([('Perfil',90,0,{}),('Frente',180,0,{}),('Planagem · superior',180,90,data['poses']['glide'])]):
            im=draw_view(data,pose,yaw,pitch,silhouette=True)
            ImageDraw.Draw(im).text((20,15),label,font=FONT,fill=(40,45,48))
            silhouettes.paste(im,(j*PANEL[0],70+i*PANEL[1]))
    silhouettes.save(STUDIES/'silhuetas.png')
    (STUDIES/'summary.json').write_text(json.dumps([s for d,s in models],indent=2,ensure_ascii=False)+'\n',encoding='utf8')


if __name__=='__main__': main()
