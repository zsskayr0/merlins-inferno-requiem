"""Validate head-only native assets and preservation of the recorded runtime files."""
import base64,hashlib,io,json,sys
from pathlib import Path
import numpy as np
from PIL import Image
ROOT=Path(__file__).resolve().parents[2]
OUT=ROOT/'docs/hyde/model/04_head'/(sys.argv[1] if len(sys.argv)>1 else 'study_05')

def main():
    geometry={};texture=np.array(Image.open(OUT/'hyde_head_preliminary.png'));height,width=texture.shape[:2]
    authored=json.loads((OUT/'authored-head.json').read_text());regions=authored['regions']
    inventory=[q for b in authored['bones'] for q in b['cubes']]
    dental_count=sum('dental' in q['name'] or 'arcade' in q['name'] for q in inventory)
    for name,(u,v,x,y) in regions.items():
        assert 0<=u<x<=width and 0<=v<y<=height
        for other,(a,b,c,d) in regions.items():
            if name<other:assert x<=a or c<=u or y<=b or d<=v,(name,other)
    for pose in ['closed','open']:
        stem=('hyde_head_v05_' if OUT.name=='study_05' else 'hyde_head_')+pose
        bb=json.loads((OUT/(stem+'.bbmodel')).read_text());geo=json.loads((OUT/(stem+'.geo.json')).read_text())
        elements={q['uuid']:q for q in bb['elements']};nodes={};refs=[]
        def walk(n,parent=None):
            assert n['name'] not in nodes;nodes[n['name']]=(n,parent)
            for child in n['children']:
                if isinstance(child,dict):walk(child,n['name'])
                else:refs.append(child)
        for root in bb['outliner']:walk(root)
        assert set(nodes)=={'head','jaw','ear_L','ear_R'} and len(elements)==len(inventory)
        assert len(refs)==len(set(refs)) and set(refs)==set(elements)
        assert bb['meta']['model_format']=='bedrock' and not bb['animations']
        assert bb['resolution']=={'width':width,'height':height}
        assert geo['minecraft:geometry'][0]['description']['texture_width']==width
        assert geo['minecraft:geometry'][0]['description']['texture_height']==height
        assert np.array_equal(np.array(Image.open(io.BytesIO(base64.b64decode(bb['textures'][0]['source'].split(',')[1])))),texture)
        assert all(q['type']=='cube' and q.get('comment') for q in elements.values())
        assert all(np.isfinite([*q['from'],*q['to'],*q['origin'],*q['rotation']]).all() for q in elements.values())
        dental=[q for q in elements.values() if 'dental' in q['name'] or 'arcade' in q['name']]
        assert len(dental)==dental_count and all(np.count_nonzero(np.isclose(np.array(q['to'])-q['from'],0))==1 for q in dental)
        assert 'sagittal_forehead' not in [q['name'] for q in elements.values()]
        for b in geo['minecraft:geometry'][0]['bones']:
            assert 'poly_mesh' not in b and b['name'] in nodes
            node,parent=nodes[b['name']];assert parent==b.get('parent')
            assert np.allclose(np.array(b['pivot'])*[-1,1,1],node['origin'])
            ids=[i for i in node['children'] if isinstance(i,str)];assert len(ids)==len(b['cubes'])
            for eid,g in zip(ids,b['cubes']):
                q=elements[eid];sz=np.array(q['to'])-q['from'];o=np.array(g['origin']);o[0]=-o[0]-sz[0]
                assert np.allclose(sz,g['size']) and np.allclose(o,q['from'])
                assert np.allclose(np.array(g['rotation'])*[-1,-1,1],q['rotation'])
                for face,data in q['faces'].items():
                    if data['texture'] is None:assert face not in g['uv'];continue
                    a=np.array(g['uv'][face]['uv']);z=a+g['uv'][face]['uv_size']
                    assert np.allclose([*z,*a] if face in ['up','down'] else [*a,*z],data['uv'])
                    assert all(0<=value<=bound for value,bound in zip(data['uv'],[width,height,width,height]))
        geometry[pose]=bb
    # Upper skull and ear geometry stays identical while only the mandibular chain moves.
    closed={q['name']:q for q in geometry['closed']['elements']};opened={q['name']:q for q in geometry['open']['elements']}
    jaw_ids=set(next(n for n in geometry['closed']['outliner'][0]['children'] if isinstance(n,dict) and n['name']=='jaw')['children'])
    for name,q in closed.items():
        if q['uuid'] not in jaw_ids:assert q==opened[name]
    baseline=json.loads((ROOT/'docs/hyde/model/03b/v3_native/runtime-baseline.json').read_text())
    for rel,sha in baseline.items():assert hashlib.sha256((ROOT/rel).read_bytes()).hexdigest()==sha,rel
    for mode in ['preliminary','neutral']:
        for pose in ['closed','open']:
            for view in ['frontal','lateral','tres_quartos']:assert Image.open(OUT/mode/(view+'_'+pose+'.png')).size==(1100,900)
    screenshots=[]
    required=[pose+'_'+mode+'_'+view+'.png' for pose in ['closed','open'] for mode in ['textured','solid'] for view in ['frontal','lateral','3q']] if OUT.name=='study_02' else (['closed_textured_3q.png'] if OUT.name=='study_03' else [p.name for p in sorted((OUT/'blockbench').glob('*.png'))] if (OUT/'blockbench').exists() else [])
    for filename in required:
        p=OUT/'blockbench'/filename;im=Image.open(p);assert im.size[0]>1000
        screenshots.append({'path':str(p.relative_to(OUT)),'sha256':hashlib.sha256(p.read_bytes()).hexdigest(),'size':im.size,'format':im.format})
    report={'status':'passed','counts':json.loads((OUT/'measurements.json').read_text()),'runtime_recorded_files_unchanged':list(baseline),
      'checks':['head-only hierarchy','native cube/plane schema','UV and coordinate roundtrip',str(dental_count)+' zero-thickness dental blocks','skull invariant across jaw poses','embedded texture parity','twelve offline views','direct Blockbench capture inventory'],
      'texture_size':[width,height],'blockbench_screenshots':screenshots,'minecraft_started':False,'artistic_approval':False}
    (OUT/'validation.json').write_text(json.dumps(report,indent=2),encoding='utf8');print(json.dumps({'status':'passed','elements':len(inventory),'bones':4,'direct_blockbench_captures':len(screenshots),'runtime_unchanged':True}))
if __name__=='__main__':main()
