"""Stage opt-in fixture resources; does not launch Minecraft or change normal assets."""
from pathlib import Path
import json,shutil,hashlib
ROOT=Path(__file__).resolve().parents[2]
OUT=ROOT/'docs/hyde/model/06_full_body/study_03'
BASE=ROOT/'build/hyde-art-preview'
def main():
    resources=BASE/'resources/assets/hyde_art_preview'
    for sub in ['geo','textures','animations']:(resources/sub).mkdir(parents=True,exist_ok=True)
    mapping={f'geo/{n}.geo.json':OUT/f'hyde_full_{n}.geo.json' for n in ['rest','glide']}
    mapping.update({'textures/hyde.png':OUT/'hyde_full_preliminary.png','textures/hyde_glowmask.png':OUT/'hyde_full_emissive_mask.png'})
    manifest={}
    for target,source in mapping.items():
        shutil.copyfile(source,resources/target)
        manifest[target]={'source':str(source.relative_to(ROOT)),'sha256':hashlib.sha256(source.read_bytes()).hexdigest()}
    (resources/'animations/empty.animation.json').write_text(json.dumps({'format_version':'1.8.0','animations':{}}),encoding='utf8')
    config=BASE/'run/config';config.mkdir(parents=True,exist_ok=True)
    (config/'fml.toml').write_text('earlyWindowControl = false\nversionCheck = false\n',encoding='utf8')
    (BASE/'run/options.txt').write_text('version:3955\nfullscreen:false\npauseOnLostFocus:false\nautoJump:false\nsoundCategory_master:0.0\nrenderDistance:4\nsimulationDistance:5\nmaxFps:45\nenableVsync:false\n',encoding='utf8')
    (BASE/'staged-resources.json').write_text(json.dumps(manifest,indent=2),encoding='utf8')
    print('Prepared isolated resources; no client launched.')
if __name__=='__main__':main()
