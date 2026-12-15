"""Offline checks for the native editable Hyde candidate, not an in-game test."""
from pathlib import Path
import base64, hashlib, io, json
import numpy as np
from PIL import Image

ROOT=Path(__file__).resolve().parents[2]
OUT=ROOT/'docs/hyde/model/03b/v3_native'
checks=[]
def check(condition,label):
    if not condition:raise AssertionError(label)
    checks.append(label)

auth=json.loads((OUT/'authored-cubes.json').read_text())
regions=auth['regions']
for name,(u,v,x,y) in regions.items():
    check(0<=u<x<=256 and 0<=v<y<=256,'UV bounds: '+name)
    for other,(a,b,c,d) in regions.items():
        if name<other:check(x<=a or c<=u or y<=b or d<=v,'UV islands separate: '+name+'/'+other)
texture=np.array(Image.open(OUT/'hyde_v11_preliminary.png').convert('RGBA'))
for name in ['fur','fur_top','fur_under','forearm','face_front','face_side','jaw_front','jaw_side','skin']:
    u,v,x,y=regions[name];check(bool((texture[v:y,u:x,3]==255).all()),'Solid material is opaque: '+name)
for name in ['upper_teeth','lower_teeth','front_upper','front_lower','ear','membrane']:
    u,v,x,y=regions[name];alpha=texture[v:y,u:x,3]
    check(bool((alpha==0).any() and (alpha==255).any()),'Cutout alpha: '+name)

for stem in ['hyde_v11_native','hyde_v11_native_glide_study']:
    bb=json.loads((OUT/(stem+'.bbmodel')).read_text())
    geo=json.loads((OUT/(stem+'.geo.json')).read_text())
    elements=bb['elements'];byid={q['uuid']:q for q in elements};groups={};refs=[]
    def walk(node,parent=None):
        name=node['name'];check(name not in groups,'Unique bone: '+stem+'/'+name)
        groups[name]=(node,parent)
        for item in node['children']:
            if isinstance(item,dict):walk(item,name)
            else:refs.append(item)
    for root in bb['outliner']:walk(root)
    check(len(byid)==len(elements)==len(refs)==len(set(refs)),'Unique referenced elements: '+stem)
    check(set(byid)==set(refs),'All cubes attached to bones: '+stem)
    check(len(elements)==93 and len(groups)==27,'Recorded counts: '+stem)
    check(bb['meta']['model_format']=='bedrock','Native Bedrock project: '+stem)
    check(not bb['animations'],'No final animation clips: '+stem)
    embedded=base64.b64decode(bb['textures'][0]['source'].split(',',1)[1])
    check(np.array_equal(np.array(Image.open(io.BytesIO(embedded))),texture),'Embedded texture matches PNG: '+stem)
    for q in elements:
        check(q['type']=='cube','Native cube element: '+q['name'])
        check(bool(q.get('comment')),'Element has anatomical purpose: '+q['name'])
        check(np.isfinite([*q['from'],*q['to'],*q['origin'],*q['rotation']]).all(),'Finite geometry: '+q['name'])
        check((np.array(q['to'])>=q['from']).all(),'Nonnegative dimensions: '+q['name'])
    gb=geo['minecraft:geometry'][0]['bones']
    check(geo['format_version']=='1.12.0' and len(gb)==len(groups),'Native geometry schema: '+stem)
    check(all('poly_mesh' not in bone for bone in gb),'No runtime meshes: '+stem)
    for bone in gb:
        node,parent=groups[bone['name']]
        check(parent==bone.get('parent'),'Hierarchy matches: '+stem+'/'+bone['name'])
        expected=np.array(node['origin'])*[-1,1,1]
        check(np.allclose(expected,bone['pivot']),'Bone pivot parity: '+bone['name'])
        ids=[i for i in node['children'] if isinstance(i,str)]
        check(len(ids)==len(bone['cubes']),'Cube count parity: '+bone['name'])
        for eid,g in zip(ids,bone['cubes']):
            q=byid[eid];size=np.array(q['to'])-q['from'];origin=np.array(g['origin']);origin[0]=-origin[0]-size[0]
            check(np.allclose(size,g['size']) and np.allclose(origin,q['from']),'Coordinate parity: '+q['name'])
            check(np.allclose(np.array(g['pivot'])*[-1,1,1],q['origin']) and np.allclose(np.array(g['rotation'])*[-1,-1,1],q['rotation']),'Rotation parity: '+q['name'])
            for face,uv in q['faces'].items():
                if uv['texture'] is None:check(face not in g['uv'],'Inactive face omitted: '+q['name']+'/'+face);continue
                start=np.array(g['uv'][face]['uv']);end=start+g['uv'][face]['uv_size']
                back=[*end,*start] if face in ['up','down'] else [*start,*end]
                check(np.allclose(back,uv['uv']),'Bedrock UV roundtrip: '+q['name']+'/'+face)
    teeth=[q for q in elements if 'arcade' in q['name'] or 'teeth' in q['name']]
    check(len(teeth)==6,'Six separate dental blocks: '+stem)
    check(all(np.count_nonzero(np.isclose(np.array(q['to'])-q['from'],0))==1 for q in teeth),'Dental blocks have exactly zero thickness: '+stem)
    check(not any('rostrum' in q['name'] or 'nasal_pad' in q['name'] for q in elements),'Muzzle is on cranial UV: '+stem)
    for side in ['L','R']:
        check(groups['patagium_'+side][1]=='thorax','Membrane attaches to thorax: '+side)
        upper=[byid[i]['name'] for i in groups['head'][0]['children'] if isinstance(i,str)]
        lower=[byid[i]['name'] for i in groups['jaw'][0]['children'] if isinstance(i,str)]
        check('upper_arcade_'+side in upper and 'lower_arcade_'+side in lower,'Teeth follow head/jaw separately: '+side)

baseline=json.loads((OUT/'runtime-baseline.json').read_text())
for rel,sha in baseline.items():
    check(hashlib.sha256((ROOT/rel).read_bytes()).hexdigest()==sha,'Runtime unchanged: '+rel)
for folder in ['preliminary','neutral']:
    for name in ['lateral','frontal','traseira','tres_quartos','superior_aberto','planagem','corrida','escala','cabeca','mandibula_aberta']:
        check(Image.open(OUT/folder/(name+'.png')).size==(1200,800),'Preview generated: '+folder+'/'+name)
report={'status':'passed','checks':len(checks),'scope':'Offline structure, UV, hierarchy, native export parity and recorded runtime hashes; not Blockbench UI or Minecraft validation.','dental_blocks':6,'dental_thickness':0,'counts':json.loads((OUT/'measurements.json').read_text())}
(OUT/'validation.json').write_text(json.dumps(report,indent=2),encoding='utf8')
print(json.dumps(report,ensure_ascii=False))
