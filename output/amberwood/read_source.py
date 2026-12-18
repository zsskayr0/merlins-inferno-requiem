import io,zipfile,zlib
import nbtlib as nbt
import numpy as np
def read_world(path):
    blocks={}
    with zipfile.ZipFile(path) as archive:
        for name in archive.namelist():
            if '/region/' not in name or not name.endswith('.mca'): continue
            region=archive.read(name)
            if len(region)<8192: continue
            for index in range(1024):
                location=int.from_bytes(region[index*4:index*4+4],'big')
                if not location: continue
                start=(location>>8)*4096
                length=int.from_bytes(region[start:start+4],'big')
                raw=region[start+5:start+4+length]
                compression=region[start+4]
                if compression==2: raw=zlib.decompress(raw)
                elif compression!=3: raise ValueError(f'Unexpected region compression {compression}')
                chunk=nbt.File.parse(io.BytesIO(raw))
                cx,cz=int(chunk['xPos']),int(chunk['zPos'])
                for section in chunk.get('sections',[]):
                    states=section.get('block_states',{})
                    palette=states.get('palette',[])
                    selected={i for i,p in enumerate(palette) if str(p['Name']) not in ('minecraft:air','minecraft:white_terracotta')}
                    if not selected: continue
                    bits=max(4,(len(palette)-1).bit_length())
                    per=64//bits
                    indices=np.arange(4096)
                    if len(palette)==1: ids=np.zeros(4096,dtype=int)
                    else:
                        words=np.array(states['data'],dtype=np.int64).view(np.uint64)
                        ids=((words[indices//per]>>((indices%per)*bits).astype(np.uint64))&((1<<bits)-1)).astype(int)
                    for k in np.flatnonzero(np.isin(ids,list(selected))):
                        p=palette[int(ids[k])]
                        pos=(cx*16+(int(k)&15),int(section['Y'])*16+(int(k)>>8),cz*16+((int(k)>>4)&15))
                        blocks[pos]=(str(p['Name']),{str(a):str(b) for a,b in p.get('Properties',{}).items()})
    return blocks

