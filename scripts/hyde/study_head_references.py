"""Read the four local reference projects again; head-only evidence, never Hyde parts."""
import json,hashlib,zipfile
from pathlib import Path
from PIL import Image,ImageDraw
from study_book_of_dragons import faces_in_rest,render as render_fauna
from study_reference_assets import load_geo,gecko_coordinates,head_only,clay_geometry
from reference_renderer import render

ROOT=Path(__file__).resolve().parents[2]
SOURCE=Path('D:/WorkspaceLocal/Minecraft Mods/src/Models')
OUT=ROOT/'docs/hyde/model/04_head/references'

def main():
    OUT.mkdir(parents=True,exist_ok=True);records=[]
    for name in ['nightfury','gronckle']:
        root=SOURCE/'book_of_dragons';p=root/'originais/decodificado/dragons'
        model=p/(name+'.fmdl.json');rig=p/(name+'.frig.json');project=root/'mobs/dragons'/(name+'.bbmodel')
        data=json.loads(model.read_text());r=json.loads(rig.read_text());bb=json.loads(project.read_text())
        bones=r['rig']['bones'];desc={b['index'] for b in bones if b['name']=='head0'}
        for b in bones:
            if b['parent'] in desc:desc.add(b['index'])
        names={bones[i]['name'] for i in desc};faces=[f for f in faces_in_rest(data,r) if f[0] in names]
        sheet=Image.new('RGB',(1800,540),(39,43,48))
        for i,(yaw,pitch) in enumerate([(180,0),(-90,0),(-140,12)]):sheet.paste(render_fauna(faces,yaw,pitch,size=(600,500)),(i*600,20))
        ImageDraw.Draw(sheet).text((18,520),name+' / original head rest FK / reference only / no Hyde geometry',fill=(225,222,211));sheet.save(OUT/(name+'-head.png'))
        selected=[]
        for key in ['head0','lower_jaw']:
            b=next(b for b in bones if b['name']==key)
            pieces=[i for i,c in enumerate(data['cubes']) if c['bone']==b['index']]
            selected.append({'bone':key,'pivot':[b[k] for k in ['pivotX','pivotY','pivotZ']],
              'rest_radians':[b[k] for k in ['restX','restY','restZ']],'direct_piece_indices':pieces,
              'example_corners_local_blocks':[c['point'] for c in data['cubes'][pieces[1]]['corners']]})
        records.append({'name':name,'files':[str(project),str(model),str(rig)],'project_elements':len(bb['elements']),
          'note':'Extracted mesh pieces preserve oriented original corners; no automatic mesh-to-cube conversion used for Hyde.','head_and_jaw':selected,
          'sha256':{str(f):hashlib.sha256(f.read_bytes()).hexdigest() for f in [project,model,rig]}})
    root=SOURCE/'Bloodborne'
    with zipfile.ZipFile(root/'BloodborneInMinecraft-Alpha3.0.jar') as jar:
        for name in ['rabid_dog','scourge_beast']:
            path=root/'mobs'/name;project=path/(name+'.bbmodel');bb=json.loads(project.read_text())
            internal='assets/bloodborne/geo/'+name+'.geo.json';g,_=load_geo(value=json.loads(jar.read(internal)))
            selected=[b for b in g['minecraft:geometry'][0]['bones'] if b['name'] in ['head2','head','jaw_root','jaw','left_ear','right_ear','leftear','rightear']]
            tex=Image.open(path/(name+'.png')).convert('RGBA');head=head_only(gecko_coordinates(g,tex.size),['head2' if name=='rabid_dog' else 'head'])
            sheet=Image.new('RGB',(1800,540),(28,32,39))
            for i,(yaw,pitch) in enumerate([(180,0),(90,0),(140,12)]):sheet.paste(render(head,tex,yaw,pitch,size=(600,500)),(i*600,20))
            ImageDraw.Draw(sheet).text((18,520),name+' / canonical head, texture and hierarchy / reference only',fill=(225,222,211));sheet.save(OUT/(name+'-head.png'))
            records.append({'name':name,'files':[str(project),str(path/(name+'.png')),str(root/'BloodborneInMinecraft-Alpha3.0.jar')+'!/'+internal],
              'project_elements':len(bb['elements']),'head_bones_canonical':selected,'sha256_project':hashlib.sha256(project.read_bytes()).hexdigest()})
    (OUT/'reopened-sources.json').write_text(json.dumps(records,indent=2),encoding='utf8');print('Four reference heads reopened, measured and rendered.')
if __name__=='__main__':main()
