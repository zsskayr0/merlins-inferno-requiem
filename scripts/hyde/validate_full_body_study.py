"""Offline checks of editable files, approved-head preservation and runtime isolation."""
import base64, hashlib, io, json
from pathlib import Path
import numpy as np
from PIL import Image
import native_cube_io as geom

ROOT=Path(__file__).resolve().parents[2]
OUT=ROOT/'docs/hyde/model/06_full_body/study_03'
HEAD=ROOT/'docs/hyde/model/04_head/study_05'
read=lambda p:json.loads(p.read_text(encoding='utf8'))
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()

def nodes_of(bb):
    nodes={};refs=[]
    def walk(n,parent=None):
        assert n['name'] not in nodes
        nodes[n['name']]=(n,parent)
        for c in n['children']:
            if isinstance(c,dict):walk(c,n['name'])
            else:refs.append(c)
    for n in bb['outliner']:walk(n)
    assert len(refs)==len(set(refs)) and set(refs)=={e['uuid'] for e in bb['elements']}
    return nodes

def main():
    authored=read(OUT/'authored-body.json');offset=np.array(authored['head_offset'])
    source=read(HEAD/'hyde_head_v05_closed.bbmodel')
    assert sha(HEAD/'hyde_head_v05_closed.bbmodel')==authored['approved_head_sha256']
    assert sha(ROOT/'docs/hyde/concept/03a/hyde-concept-v11-basalt-organic.png')==authored['concept_v11_sha256']
    for suffix in ['preliminary','neutral','emissive_mask']:
        small=Image.open(HEAD/f'hyde_head_{suffix}.png').convert('RGBA')
        full=Image.open(OUT/f'hyde_full_{suffix}.png').convert('RGBA')
        assert full.size==(128,64) and np.array_equal(np.array(small),np.array(full.crop((0,0,64,64))))
    rest=None;counts={}
    for pose in ['rest','run','glide']:
        bb=read(OUT/f'hyde_full_{pose}.bbmodel');geo=read(OUT/f'hyde_full_{pose}.geo.json')
        nodes=nodes_of(bb);byid={e['uuid']:e for e in bb['elements']}
        assert bb['meta']['model_format']=='bedrock' and not bb['animations']
        assert bb['resolution']=={'width':128,'height':64}
        embedded=Image.open(io.BytesIO(base64.b64decode(bb['textures'][0]['source'].split(',')[1]))).convert('RGBA')
        assert np.array_equal(np.array(embedded),np.array(Image.open(OUT/'hyde_full_preliminary.png').convert('RGBA')))
        for e in byid.values():
            assert e['type']=='cube' and e['comment']
            assert np.isfinite([*e['from'],*e['to'],*e['origin'],*e['rotation']]).all()
            assert (np.array(e['to'])-e['from']>=0).all()
        bones=geo['minecraft:geometry'][0]['bones']
        for b in bones:
            assert 'poly_mesh' not in b
            n,parent=nodes[b['name']];assert parent==b.get('parent')
            assert np.allclose(np.array(b['pivot'])*[-1,1,1],n['origin'])
            ids=[c for c in n['children'] if isinstance(c,str)]
            assert len(ids)==len(b['cubes'])
            for eid,c in zip(ids,b['cubes']):
                e=byid[eid];size=np.array(e['to'])-e['from'];origin=np.array(c['origin']);origin[0]=-origin[0]-size[0]
                assert np.allclose(origin,e['from']) and np.allclose(size,c['size'])
                assert np.allclose(np.array(c['rotation'])*[-1,-1,1],e['rotation'])
                for face,f in e['faces'].items():
                    if f['texture'] is None:assert face not in c['uv'];continue
                    a=np.array(c['uv'][face]['uv']);z=a+c['uv'][face]['uv_size']
                    assert np.allclose([*z,*a] if face in ['up','down'] else [*a,*z],f['uv'])
                    assert all(0<=v<=limit for v,limit in zip(f['uv'],[128,64,128,64]))
        for side in ['L','R']:
            assert nodes['patagium_'+side][1]=='thorax'
            assert nodes['hind_upper_'+side][1]=='pelvis'
        counts[pose]={'elements':len(byid),'bones':len(nodes)}
        if pose=='rest':rest=bb
    # Compare the actual delivered head, not just the authoring input.
    delivered={e['name']:e for e in rest['elements']}
    for s in source['elements']:
        d=delivered[s['name']]
        for field in ['from','to','origin']:assert np.allclose(np.array(d[field])-offset,s[field]),(s['name'],field)
        for field in ['rotation','faces','comment','box_uv']:assert d[field]==s[field],(s['name'],field)
    sn=nodes_of(source);dn=nodes_of(rest)
    for name,(node,parent) in sn.items():
        actual,ap=dn[name]
        assert np.allclose(np.array(actual['origin'])-offset,node['origin'])
        assert ap==(parent or 'neck')
    # Silhouette checks measured from rotated vertices, not unrotated box extents.
    bounds={}
    for b in authored['bones']:
        for q in b['cubes']:
            p=geom.points(q);bounds[q['name']]=[p.min(0).tolist(),p.max(0).tolist()]
    assert bounds['thoracic_bevel'][1][1]>bounds['pelvic_mass'][1][1]+5
    for side in ['L','R']:assert bounds['fore_palm_'+side][0][1]>=-.001
    glide=read(OUT/'hyde_full_glide.bbmodel')
    gl={e['name']:e for e in glide['elements']}
    for side in ['L','R']:
        def vertices(e):return geom.points({'origin':e['from'],'size':(np.array(e['to'])-e['from']).tolist(),'pivot':e['origin'],'rotation':e['rotation']})
        membrane=vertices(gl['open_patagium_'+side]);foot=vertices(gl['hind_palm_'+side])
        assert membrane[:,2].max()<foot[:,2].min()
        assert abs(vertices(gl['fore_palm_'+side])[:,0].mean())>20
    previous=read(OUT.parent/'study_02/authored-body.json')
    old_inventory={q['name']:q for b in previous['bones'] for q in b['cubes']}
    inventory={q['name']:q for b in authored['bones'] for q in b['cubes']}
    for name,q in inventory.items():
        if q.get('plane') and not q.get('approved_uuid'):
            delivered_plane=next(e for e in rest['elements'] if e['name']==name)
            assert sum(f.get('texture') is not None for f in delivered_plane['faces'].values())==1,name
    for name in ['thoracic_mass','thoracic_bevel','abdominal_section','pelvic_mass','cervical_transition',
      'propulsive_thigh_L','propulsive_thigh_R','tail_base','tail_middle','tail_sweep','tail_tip']:
        for field in ['origin','size','pivot','rotation']:assert inventory[name][field]==old_inventory[name][field],(name,field)
    # The larger membrane remains an anterior/flank structure and is hidden at rest.
    solids=[q for name,q in inventory.items() if name in ['thoracic_mass','thoracic_bevel','abdominal_section','pelvic_mass']]
    from reference_renderer import transform
    def inside(q,p):
        local=(np.linalg.inv(transform(q['pivot'],q['rotation']))@np.array([*p,1]))[:3]
        return ((local>=np.array(q['origin'])-1e-6)&(local<=np.array(q['origin'])+q['size']+1e-6)).all()
    for side in ['L','R']:
        q=inventory['folded_patagium_'+side]
        for a in np.linspace(0,1,9):
            for b in np.linspace(0,1,9):
                p=np.array(q['origin'])+np.array(q['size'])*[0,a,b]
                assert any(inside(s,p) for s in solids),('folded membrane exposed',side,p)
    alpha=np.array(Image.open(OUT/'hyde_full_preliminary.png'))[0:32,64:96,3]>128
    old_alpha=np.array(Image.open(OUT.parent/'study_02/hyde_full_preliminary.png'))[0:32,64:96,3]>128
    membrane_area=2*23.75*30*float(alpha.mean())
    old_area=2*20.3*24*float(old_alpha.mean())
    assert membrane_area>old_area*1.35
    runtime=read(ROOT/'docs/hyde/model/03b/v3_native/runtime-baseline.json')
    unchanged={p:sha(ROOT/p)==expected for p,expected in runtime.items()}
    assert all(unchanged.values()),unchanged
    report={'passed':True,'format':'native Bedrock cubes and zero-thickness planes','poses':counts,
      'approved_head_elements_exact_in_local_space':len(source['elements']),
      'head_uv_faces_and_original_64x64_pixels_preserved':True,
      'body_main_sections_and_tail_solids_unchanged':True,
      'membrane_surface_units_squared':membrane_area,'previous_membrane_surface_units_squared':old_area,
      'membrane_surface_increase_percent':round((membrane_area/old_area-1)*100,1),
      'folded_membrane_inside_torso':True,
      'runtime_files_unchanged':unchanged,'mesh_count':0,
      'shoulder_top':bounds['thoracic_bevel'][1][1],'hip_top':bounds['pelvic_mass'][1][1],
      'checks':'Hierarchy/UV/embedded texture; native geo round trip; source head preservation; descending dorsal silhouette; ground contact; front-only membranes and free hind feet.',
      'limitations':'Artifact checks are offline; real Minecraft fixture results are recorded separately in minecraft/result.json. No Blockbench launched. Static poses do not validate final skinning, gait, saddle or collisions.'}
    (OUT/'validation.json').write_text(json.dumps(report,indent=2),encoding='utf8')
    print(json.dumps(report,indent=2))

if __name__=='__main__':main()
