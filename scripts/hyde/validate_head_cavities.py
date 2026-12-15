"""Geometric regressions for the inset face, eye direction, dental joints and ear UVs."""
from pathlib import Path
import json
import numpy as np
from PIL import Image
from native_cube_io import points,blockbench_face_uv
from reference_renderer import transform

ROOT=Path(__file__).resolve().parents[2]
OUT=ROOT/'docs/hyde/model/04_head/study_05'

def main():
    authored=json.loads((OUT/'authored-head.json').read_text(encoding='utf8'))
    cubes={q['name']:q for b in authored['bones'] for q in b['cubes']}
    report={'status':'passed','measurements':{},'format_reference':'Blockbench 5.2.4: three_custom.js setShape; cube.js updateUV'}
    middle=[];outer=[]
    for side in ['L','R']:
        verts=points(cubes['frontal_inset_surface_'+side])
        middle.append(verts[[0,3] if side=='L' else [1,2]])
        outer.append(verts[[1,2] if side=='L' else [0,3]])
    assert np.allclose(middle[0],middle[1]) and np.max(np.abs(middle[0][:,0]))<1e-8
    depth=float(np.mean(middle[0][:,2])-np.mean(outer[0][:,2]));assert depth>.5
    assert points(cubes['cranial_inner_core'])[:,2].min()>middle[0][:,2].min()
    report['measurements']['frontal_inset_depth_units']=depth
    for side,s in [('L',1),('R',-1)]:
        eye=cubes['recessed_eye_'+side];roof=cubes['orbital_roof_'+side]
        r=transform([0,0,0],eye['rotation'])[:3,:3];normal=r[:,0]*s
        assert normal[2]<-.6 and normal[0]*s>.65
        inset=float((np.array(roof['pivot'])-eye['pivot'])@normal+roof['size'][0]/2)
        assert inset>.4
        for q in cubes.values():
            if q.get('plane'):continue
            local=(np.linalg.inv(transform(q['pivot'],q['rotation']))@np.array([*eye['pivot'],1]))[:3]
            inside=np.all(local>np.array(q['origin'])+1e-7) and np.all(local<np.array(q['origin'])+q['size']-1e-7)
            assert not inside,('eye buried inside solid',side,q['name'])
        report['measurements']['eye_recess_'+side+'_units']=inset
    # These are actual delivered cube vertices in both static poses, not source parameters.
    joint_errors=[]
    for pose in ['closed','open']:
        bb=json.loads((OUT/('hyde_head_v05_'+pose+'.bbmodel')).read_text(encoding='utf8'))
        delivered={q['name']:{'origin':q['from'],'size':(np.array(q['to'])-q['from']).tolist(),'pivot':q['origin'],'rotation':q['rotation']} for q in bb['elements']}
        for side in ['L','R']:
            for arch in ['upper','lower']:
                a=points(delivered[arch+'_dental_'+side])[[0,3]]
                b=points(delivered[arch+'_front_arcade_'+side])[[1,2] if side=='L' else [0,3]]
                error=float(np.max(np.min(np.linalg.norm(a[:,None,:]-b[None,:,:],axis=2),axis=1)))
                assert error<1e-7;joint_errors.append(error)
            a=points(delivered['pinna_leaf_inner_'+side])[[1,2]]
            b=points(delivered['pinna_leaf_outer_'+side])[[0,3]]
            error=float(np.max(np.min(np.linalg.norm(a[:,None,:]-b[None,:,:],axis=2),axis=1)))
            assert error<1e-7;joint_errors.append(error)
    report['measurements']['max_dental_and_pinna_edge_error_units']=max(joint_errors)
    # Literal corner expectations from the installed Blockbench vertex/UV contract.
    for face in ['north','south','east','west']:
        assert np.array_equal(blockbench_face_uv(face,[3,5,11,13]),[[11,13],[3,13],[3,5],[11,5]])
    for face in ['up','down']:
        assert np.array_equal(blockbench_face_uv(face,[3,5,11,13]),[[3,5],[11,5],[11,13],[3,13]])
    image=np.array(Image.open(OUT/'hyde_head_preliminary.png'))
    reference=np.array(Image.open(OUT.parent/'study_04/hyde_head_preliminary.png'))
    assert image.shape[:2]==(64,64) and np.array_equal(image[16:32,16:32],reference[16:32,16:32])
    report['selected_eye_texels_preserved']=True
    (OUT/'cavity-validation.json').write_text(json.dumps(report,indent=2),encoding='utf8')
    print(json.dumps(report))

if __name__=='__main__':main()
