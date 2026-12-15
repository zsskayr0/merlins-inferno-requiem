"""Package the current offline art study and record the local reference evidence."""
import hashlib,json,math,zipfile,shutil
from pathlib import Path
from PIL import Image
import author_full_body_study as art

ROOT=art.ROOT;OUT=art.OUT
def main():
    source=ROOT.parent/'src/Models/book_of_dragons';sources=[];observations={}
    for creature in ['nightfury','gronckle']:
        files=[source/f'mobs/dragons/{creature}.bbmodel',
          source/f'originais/decodificado/dragons/{creature}.fmdl.json',
          source/f'originais/decodificado/dragons/{creature}.frig.json']
        for p in files:
            data=p.read_bytes();json.loads(data)
            sources.append({'file':str(p),'sha256':hashlib.sha256(data).hexdigest(),'bytes':len(data)})
        project=json.loads(files[0].read_text(encoding='utf8'))
        rig=json.loads(files[2].read_text(encoding='utf8'))['rig']['bones']
        selected={b['name']:{'pivot':[b['pivotX'],b['pivotY'],b['pivotZ']],
          'rest_degrees':[math.degrees(b['restX']),math.degrees(b['restY']),math.degrees(b['restZ'])]}
          for b in rig if b['name'] in ['upper_body','upper_torso','lower_torso','L_F_upperarm','L_F_forearm','L_F_paw','neck1','neck2','tail','tail2']}
        observations[creature]={'reconstructed_elements':len(project['elements']),'rig_bones':len(rig),'selected_bones':selected}
    demon=ROOT/'docs/hyde/concept/03a/references-supplied/demon-boar-hydra-team.png'
    Image.open(demon).verify()
    sources.append({'file':str(demon),'sha256':hashlib.sha256(demon.read_bytes()).hexdigest(),
      'kind':'supplied visual reference, not an editable model',
      'application':'Large primary masses, sparse fur cutouts and facial contrast. No porcine muzzle, tusks or copied pixels.'})
    evidence={'sources_opened':sources,'observed':observations,
      'application':{'thorax_waist_pelvis':'Different sections and inclined axes following the construction of Night Fury, with a deeper bear-like anterior mass.',
       'neck':'Broad sectional connection from Gronckle; no copied skull or individual asset pieces.',
       'limbs':'Counter-angled upper/lower/paw chain following Night Fury construction; palms and distal skin are mammalian.',
       'tail':'Consecutive tapered sections as in Night Fury, enlarged and lengthened to match the approved Hyde v11.'},
      'no_geometry_or_pixels_copied':True,'native_cubes_and_planes_only':True,
      'anatomical_authority':'docs/hyde/concept/03a/hyde-concept-v11-basalt-organic.png'}
    (OUT/'reference-application.json').write_text(json.dumps(evidence,indent=2),encoding='utf8')
    # Compare delivered geometry and atlas, with identical camera, position and scale.
    comparison=Image.new('RGB',(1200,1200))
    for row,study in enumerate(['study_02','study_03']):
        folder=OUT.parent/study
        bb=json.loads((folder/'hyde_full_rest.bbmodel').read_text(encoding='utf8'));cubes=[]
        for e in bb['elements']:
            cubes.append({'name':e['name'],'origin':e['from'],'size':[b-a for a,b in zip(e['from'],e['to'])],
              'pivot':e['origin'],'rotation':e['rotation'],'material':'delivered',
              'native_uv':{f:v['uv'] for f,v in e['faces'].items() if v.get('texture') is not None}})
        im=art.io.render([{'cubes':cubes}],Image.open(folder/'hyde_full_preliminary.png'),90,0,
          size=(1200,600),center=(0,16,14.5),scale=10.7,
          heading='HYDE / COMPARACAO CORPORAL',label='Estudo 02 | base anterior' if row==0 else 'Estudo 03 | ombros, patas, pelagem e cauda')
        comparison.paste(im,(0,row*600))
    comparison.save(OUT/'comparacao_corporal.png')
    game=OUT/'minecraft';run=json.loads((game/'result.json').read_text(encoding='utf8'))
    assert run['status']=='completed' and run['actual_render_calls']>0
    assert not run['normal_hyde_renderer_replaced']
    expected={'jogador_ao_lado.png':False,'jogador_montado.png':True,'patagio_aberto.png':False,'patagio_superior.png':False}
    assert {c['file'] for c in run['captures']}==set(expected)
    photos=[]
    for c in run['captures']:
        assert c['riding']==expected[c['file']] and c['real_player'] and c['baked_cube_or_plane_elements']==73
        assert not(c['window_visible'] or c['window_focused'] or c['mouse_grabbed'])
        p=game/c['file'];im=Image.open(p);assert im.size==(1600,1000)
        photos.append({'file':p.name,'sha256':hashlib.sha256(p.read_bytes()).hexdigest(),'size':im.size})
    staged=json.loads((ROOT/'build/hyde-art-preview/staged-resources.json').read_text())
    for target,record in staged.items():
        built=ROOT/'build/resources/hydeArtPreview/assets/hyde_art_preview'/target
        assert hashlib.sha256(built.read_bytes()).hexdigest()==record['sha256']
        assert hashlib.sha256((ROOT/record['source']).read_bytes()).hexdigest()==record['sha256']
    (game/'resource-verification.json').write_text(json.dumps({'passed':True,'loaded_resources':staged,
      'raw_framebuffer_captures':photos,'fixture_only':True,'window_hidden_unfocused_mouse_ungrabbed_at_all_captures':True,
      'actual_player_riding_verified':True,'baked_elements_in_each_capture':73},indent=2),encoding='utf8')
    shutil.copyfile(ROOT/'build/hyde-art-preview/client-launch.log',game/'client-launch.log')
    paths=[p for p in OUT.rglob('*') if p.is_file() and p.suffix!='.zip' and not p.name.startswith('review-')]
    archive=OUT/'hyde_corpo_estudo_03.zip'
    with zipfile.ZipFile(archive,'w',zipfile.ZIP_DEFLATED) as z:
        for p in sorted(paths):z.write(p,p.relative_to(OUT))
    with zipfile.ZipFile(archive) as z:assert z.testzip() is None
    print(json.dumps({'archive':str(archive.relative_to(ROOT)),'files':len(paths),'bytes':archive.stat().st_size,'references':len(sources)}))

if __name__=='__main__':main()
