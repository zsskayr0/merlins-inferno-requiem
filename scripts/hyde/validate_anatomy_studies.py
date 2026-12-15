"""Offline checks for editable/runtime geometry parity and review-sheet framing.

No game bootstrap. This validates serialization and mechanical contacts; it does
not approve the artistic direction, animation quality, or actual in-game mounting.
"""
import base64
import io
import json
from pathlib import Path
import numpy as np
from PIL import Image
from export_anatomy_studies import STUDIES, PANEL, SCALE, VIEWS, matrices, surface_cubes, matrix_rotation, transform, player


def from_geo(geo):
    result={'bones':[]}
    for b in geo['minecraft:geometry'][0]['bones']:
        p=b['pivot'];r=b.get('rotation',[0,0,0])
        out={'name':b['name'],'pivot':[-p[0],p[1],p[2]],'rotation':[-r[0],-r[1],r[2]],'cubes':[]}
        if 'parent' in b:out['parent']=b['parent']
        for c in b.get('cubes',[]):
            o,s=c['origin'],c['size'];p=c['pivot'];r=c['rotation']
            out['cubes'].append({'origin':[-o[0]-s[0],o[1],o[2]],'size':s,
                                'pivot':[-p[0],p[1],p[2]],'rotation':[-r[0],-r[1],r[2]]})
        result['bones'].append(out)
    return result


def from_bb(bb):
    groups={g['uuid']:g for g in bb['groups']};elements={c['uuid']:c for c in bb['elements']}
    result={'bones':[]}
    def walk(node,parent=None):
        g=groups[node['uuid']]
        b={'name':g['name'],'pivot':g['origin'],'rotation':g['rotation'],'cubes':[]}
        if parent:b['parent']=parent
        result['bones'].append(b)
        for ch in node['children']:
            if isinstance(ch,dict):walk(ch,b['name'])
            else:
                c=elements[ch];b['cubes'].append({'origin':c['from'],'size':(np.array(c['to'])-c['from']).tolist(),
                     'pivot':c['origin'],'rotation':c['rotation'],'name':c['name']})
    for n in bb['outliner']:walk(n)
    return result


def vertices_by_bone(data,pose):
    # Traversal ordering may differ between source and Blockbench outliner.
    out={};world=matrices(data,pose)
    from export_anatomy_studies import xyz
    for b in data['bones']:
        for index,c in enumerate(b.get('cubes',[])):
            m=world[b['name']]@transform(c.get('pivot',[0,0,0]),c.get('rotation',[0,0,0]))
            out[(b['name'],index)]=(m@xyz(c).T).T[:,:3]
    return out


def equivalent(a,b):
    assert a.keys()==b.keys(),'Lost or reassigned cubes'
    worst=max(float(np.max(np.abs(a[k]-b[k]))) for k in a)
    assert worst<1e-5,f'Geometry mismatch {worst}'
    return worst


def main():
    worst=0
    for folder in sorted(STUDIES.glob('*/')):
        if not (folder/'anatomy.json').exists():continue
        data=json.loads((folder/'anatomy.json').read_text(encoding='utf8'))
        assert len({c['name'] for b in data['bones'] for c in b.get('cubes',[])})==sum(len(b.get('cubes',[])) for b in data['bones'])
        for pose in ['rest','run','glide']:
            suffix='' if pose=='rest' else '_pose_'+pose
            expected=vertices_by_bone(data,{} if pose=='rest' else data['poses'][pose])
            stem=folder/(data['id']+suffix)
            geo=json.loads(stem.with_suffix('.geo.json').read_text(encoding='utf8'))
            bb=json.loads(stem.with_suffix('.bbmodel').read_text(encoding='utf8'))
            worst=max(worst,equivalent(expected,vertices_by_bone(from_geo(geo),{})),
                      equivalent(expected,vertices_by_bone(from_bb(bb),{})))
            assert bb['animations']==[],'Only static study poses are allowed'
            for c in bb['elements']:
                assert c['comment'] and set(c['faces'])=={'north','south','east','west','up','down'}
                for face in c['faces'].values():assert all(0<=v<=16 for v in face['uv'])
            texture=Image.open(io.BytesIO(base64.b64decode(bb['textures'][0]['source'].split(',',1)[1])))
            assert texture.tobytes()==Image.open(folder/'neutral_materials.png').tobytes()
        # Each source load-bearing volume covers its deliberately authored hinge
        # endpoints. This catches floating elbows/jarretes without booting the game.
        bones={b['name']:b for b in data['bones']}
        for limb in ['front','hind']:
            for side in ['left','right']:
                upper=bones[f'{limb}_{side}'];lower=bones[f'{limb}_{side}_lower'];paw=bones[f'{limb}_{side}_paw']
                for b,points in [(upper,[upper['pivot'],lower['pivot']]),(lower,[lower['pivot'],paw['pivot']])]:
                    c=b['cubes'][0];inv=np.linalg.inv(transform(c['pivot'],c['rotation']))
                    for p in points:
                        q=(inv@np.array([*p,1]))[:3]
                        assert np.all(q>=np.array(c['origin'])-.35) and np.all(q<=np.array(c['origin'])+c['size']+.35),(data['id'],b['name'],'hinge gap')
        # Same cameras, unit scale, panel size and center for the three candidates;
        # no auto-fitting that would conceal differences of size.
        for name,label,yaw,pitch,pose in VIEWS:
            cubes=surface_cubes(data,{} if pose=='rest' else data['poses'][pose])
            if name=='escala':cubes+=surface_cubes(player(),{})
            vv=np.concatenate([v for c,m,v in cubes]);view=matrix_rotation((pitch,0,0))@matrix_rotation((0,yaw,0))
            center=np.array((-12,14,2) if name=='escala' else (0,14,-2))@view.T
            q=vv@view.T-center
            xy=np.column_stack([q[:,0]*SCALE+PANEL[0]/2,-q[:,1]*SCALE+PANEL[1]/2])
            assert np.all(xy.min(0)>=[20,50]) and np.all(xy.max(0)<=[PANEL[0]-20,PANEL[1]-40]),(data['id'],name,'cropped view')
            assert Image.open(folder/(name+'.png')).size==PANEL
        print(data['id'],': PASS — BBModel/Geo parity, 3 static poses, hinges, neutral material, 8 uncropped matched views')
    print('Maximum serialization error:',f'{worst:.9f}','model units')


if __name__=='__main__':main()
