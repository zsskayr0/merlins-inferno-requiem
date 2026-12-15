"""Hyde motion studies. Bake contact constraints to editable local GeckoLib 4 tracks."""
from pathlib import Path
import json, math, shutil
import numpy as np
from native_cube_io import transform, matrix_rotation, uid

base = Path('docs/hyde/model/07_basalt')
out = base.parent / '08_motion'
runtime = Path('src/main/resources/assets/merlins_inferno/animations')
bb = json.loads((base/'hyde_basalt.bbmodel').read_bytes())
bb['animations'] = []
bb['name'] = 'Hyde • Motion 02'
clips = {}
bones = json.loads((base/'hyde.geo.json').read_bytes())['minecraft:geometry'][0]['bones']
piv = {b['name']: np.array(b['pivot'])*[-1,1,1] for b in bones}
sides = [(1,'_L'),(-1,'_R')]
rad,deg = math.radians,math.degrees
def wave(t): return math.sin(2*math.pi*t)
def mix(a,b,v): return a+(b-a)*v
def bez(t,poses):
    # Ease on either side of a held pose, retain exact contact times.
    for (u,a),(v,b) in zip(poses,poses[1:]):
        if t<=v:
            k=max(0,(t-u)/(v-u))
            return mix(np.asarray(a),np.asarray(b),k*k*(3-2*k))
    return np.asarray(poses[-1][1])
def pose():
    p = {n:{'rotation':[0]*3} for n in piv if n not in ('root','saddle_anchor','armor_anchor') and 'patagium' not in n}
    for n in ['body','pelvis','front_L','front_R','hind_L','hind_R']: p[n]['position']=[0]*3
    for s,k in sides:p['patagium'+k]={'scale':[1]*3}
    return p
def rot(p,n,x=0,y=0,z=0):p[n]['rotation']=[x,y,z]
def pos(p,n,y=0,z=0,x=0):p[n]['position']=[-x,y,z]
def tail(p,bend,sway=(0,0,0,0)):
    for n,x,y in zip(['tail','tail_2','tail_3','tail_4'],bend,sway):rot(p,n,x,y)
def mat(p,n):
    return transform(piv[n],np.array(p[n]['rotation'])*[-1,-1,1],np.array(p[n]['position'])*[-1,1,1])
def ground(p,k,fore,z=0,lift=0,toe=0,offset=0,blade=0,ankle=None):
    # World target in the moving torso frame. Roll the upper joint toward its lane,
    # then solve elbow/knee in the local sagittal plane. No scaling of the bones.
    a,b,c,d = [n+k for n in (('front','forearm','hand','hand') if fore else ('hind','shin','hock','foot'))]
    m = mat(p,'body')
    if not fore:m=m@mat(p,'pelvis')
    R=m[:3,:3]
    target=piv[d]+[offset,lift,z]
    origin=piv[a].copy()
    origin[2]+=blade
    vec=R.T@(target-m[:3,3])-origin
    dx=piv[d][0]-origin[0]
    roll=math.atan2(vec[0],-vec[1])-math.asin(dx/math.hypot(*vec[:2]))
    v=matrix_rotation([0,0,-deg(roll)])@vec
    pitch=deg(math.atan2(-R[2,1],R[2,2]))
    if not fore:
        angle=(max(-22,min(59,z*5.2))+lift*4 if ankle is None else ankle)-pitch
        v-=matrix_rotation([-angle,0,0])@(piv[d]-piv[c])
    u,w=(piv[b]-piv[a])[1:],(piv[c]-piv[b])[1:]
    l1,l2=np.linalg.norm(u),np.linalg.norm(w)
    reach=l1+l2-.19
    if np.linalg.norm(v[1:])>reach:
        extra=v[1:]*(1-reach/np.linalg.norm(v[1:]))
        shift=matrix_rotation([0,0,deg(roll)])@[0,*extra]
        origin+=shift;v[1:]-=extra
    pos(p,a,*(origin-piv[a])[[1,2,0]])
    rel=(-1 if fore else 1)*math.acos(np.clip((v[1:]@v[1:]-l1*l1-l2*l2)/(2*l1*l2),-1,1))
    q=math.atan2(v[2],-v[1])-math.atan2(l2*math.sin(rel),l1+l2*math.cos(rel))
    upper=deg(q-math.atan2(u[1],-u[0]))
    lower=deg(q+rel-math.atan2(w[1],-w[0]))
    rot(p,a,upper,0,deg(roll));rot(p,b,lower-upper)
    if not fore:rot(p,c,angle-lower)
    rot(p,d,toe-pitch-(lower if fore else angle),0,-deg(roll)-p['body']['rotation'][2])
def bake(name,duration,frames,loop=True):
    anim=dict(uuid=uid('motion.'+name),name='animation.hyde.'+name,loop='loop' if loop else 'hold',override=False,length=duration,snapping=120,animators={})
    tracks={}
    clips[anim['name']]=dict(loop=True if loop else 'hold_on_last_frame',animation_length=duration,bones=tracks)
    for bone,channels in frames[0][1].items():
        keys=[]
        for channel in channels:
            arr=np.array([p[bone][channel] for t,p in frames])
            if loop:assert np.allclose(arr[0],arr[-1]),(name,bone,channel,arr[[0,-1]])
            times=np.array([t for t,p in frames])*duration
            def reduce(i,j):
                if j<=i+1:return [i]
                expect=arr[i]+((times[i+1:j]-times[i])/(times[j]-times[i]))[:,None]*(arr[j]-arr[i])
                err=np.abs(expect-arr[i+1:j]).max(1)
                if err.max() < (.11 if channel=='rotation' else .013):return [i]
                k=i+1+int(err.argmax())
                return reduce(i,k)+reduce(k,j)
            ix=[0] if np.allclose(arr,arr[0]) else reduce(0,len(arr)-1)+[len(arr)-1]
            values={}
            for i in ix:
                t=round(times[i],5)
                v=arr[i].round(4)
                values[str(t)]=v.tolist()
                bbv=v*({'rotation':[-1,-1,1],'position':[-1,1,1],'scale':[1,1,1]}[channel])
                keys.append(dict(channel=channel,data_points=[dict(zip('xyz',map(str,bbv)))],uuid=uid(name+bone+channel+str(t)),time=t,interpolation='linear'))
            tracks.setdefault(bone,{})[channel]=values if len(ix)>1 else values['0.0']
        anim['animators'][uid(bone)]=dict(name=bone,type='bone',keyframes=keys)
    bb['animations'].append(anim)
def cycle(name,duration,count,fn,loop=True):
    bake(name,duration,[(i/count,fn(i/count)) for i in range(count+1)],loop)
def step(p,k,fore,t,duty,stride,high):
    span=duty*stride
    if t<duty:
        z=t*stride-span/2; lift=toe=0
    else:
        u=(t-duty)/(1-duty)
        # Peel, fold under, reach, then sweep back into contact.
        z=span*float(bez(u,[(0,.5),(.11,.57),(.36,.24),(.72,-.49),(.89,-.57),(1,-.5)]))
        lift=high*float(bez(u,[(0,0),(.19,.64),(.38,1),(.68,.72),(.87,.28),(1,0)]))
        toe=high*float(bez(u,[(0,0),(.15,3),(.39,5.2),(.6,1),(.78,-2.2),(1,0)]))
    if t>=duty and high>4.5:
        burst=max(0,high-4.5)
        if fore:
            z-=burst*2.45*float(bez(u,[(0,0),(.56,0),(.78,1),(1,0)]))
        else:
            push=float(bez(u,[(0,0),(.17,1),(.39,0)]))
            z+=burst*3.55*push
            toe+=burst*16*push
            lift+=burst*1.4*push
    blade=z*(.30 if fore else .17)
    ground(p,k,fore,z,lift,toe,blade=blade)
# Timing measured from first fore contact, left lead. Offsets are contact times.
gaits={'walk':(.95,.63,23,2.75,[.50,0,.24,.74]),
       'trot':(.65,.41,41,4.3,[.50,0,0,.50]),
       'run':(.55,.326,55,5.3,[.25,0,0,.72]),
       'sprint':(.45,.238,79,7.25,[.115,0,.50,.605]),
       'charge':(.45,.254,72,6.5,[.12,0,.52,.64])}
def gait(t,n):
    dur,plant,stride,high,contacts=gaits[n]
    p=pose()
    if n in ('walk','trot'):
        slow=n=='walk'
        pulse=wave(2*t-.03)
        rot(p,'body',(.98 if slow else 1.6)*pulse,2.35*wave(t-.16),(-2.6 if slow else -1.7)*wave(t-.11))
        pos(p,'body',-.24-(.39 if slow else .77)*pulse,0,(-.6 if slow else -.29)*wave(t-.06))
        rot(p,'pelvis',-1.95*pulse,-4.3*wave(t-.1),3.1*wave(t-.2))
        pos(p,'pelvis',.25*wave(2*t+.2))
        rot(p,'neck',(1 if slow else 5)-2.9*wave(2*t-.15),-3*wave(t-.18),1.4*wave(t-.15))
        rot(p,'head',-1-1.65*wave(2*t+.09),1.3*wave(t-.25),.7*wave(t-.23))
        rot(p,'jaw',(2 if slow else 6)+1.7*wave(2*t-.35))
        tail(p,[5+2*wave(2*t-.12),4-2.6*wave(2*t-.24),1.9*wave(2*t-.33),-3*wave(2*t-.49)],[a*wave(t-.14*i) for i,a in enumerate([7,6,5,9])])
    else:
        sprint=n!='run'
        # Fore catch, shoulder compression, gathering, thrust, extended suspension.
        pitch,y,hip,flex,reach,head=bez(t,[
          (0,[4,-.12,.45,-5,-.16,4]),(.18,[7,-1.52,.45,-9,.1,5]),
          (.36,[2,-.48,-.5,-12,-1.32,11]),(.54,[-5,-.64,-.6,-6,-1.85,13]),
          (.68,[-6,-.69,.42,7,-.7,10]),(.86,[-.4,.73,.75,7,.38,5]),
          (1,[4,-.12,.45,-5,-.16,4])]) if sprint else bez(t,[
          (0,[1,-.58,-.26,-3,-.32,4]),(.16,[4,-1,.26,-5,.2,4]),
          (.36,[5,-.77,.26,-7,-.21,5]),(.60,[.1,.51,-.15,-6,-1,8]),
          (.78,[-3,-.24,-.49,1,-.84,10]),(.91,[-2,-.51,.22,4,.16,7]),(1,[1,-.58,-.26,-3,-.32,4])])
        rot(p,'body',pitch,2*wave(t-.05),2.65*wave(t-.09))
        pos(p,'body',y)
        rot(p,'pelvis',flex,-4.6*wave(t+.11),-3*wave(t-.14))
        pos(p,'pelvis',hip,reach)
        rot(p,'neck',head-pitch*.58+(8 if n=='charge' else 0),-2.65*wave(t-.11),-1.7*wave(t-.11))
        rot(p,'head',-4.5-2.85*wave(t-.22),1.1*wave(t-.25),0)
        rot(p,'jaw',11+5*wave(t-.13))
        tail(p,[15-.67*(flex+pitch)+3*wave(t-.16),7+6*wave(t-.30),-4+5*wave(t-.46),-9+8*wave(t-.62)],[a*wave(t-.13*i) for i,a in enumerate([5,4,5,8])])
    for i,(s,k) in enumerate(sides):
        rot(p,'ear'+k,1.4-high+3*wave(t*(2 if high<5 else 1)-.21+.055*s),s*(high-2))
        for j in range(2):step(p,k,j==0,(t-contacts[i+2*j])%1,plant,stride,high*(1-.11*j))
    return p
for name,settings in gaits.items():cycle(name,settings[0],40,lambda t:gait(t,name))



def idle(t,n):
    p=pose()
    # Two unequal breaths; the head holds its focus while the rib cage expands.
    breathe=bez(t,[(0,0),(.145,.94),(.203,1),(.40,-.12),(.49,-.08),(.68,.76),(.74,.78),(.96,-.02),(1,0)])
    rot(p,'body',-1.22*breathe,.65*wave(t),-.71*wave(t-.12))
    pos(p,'body',.23*breathe)
    rot(p,'pelvis',.84*breathe,-.8*wave(t),.55*wave(t))
    pos(p,'pelvis',.13*wave(2*t-.08))
    for s,k in sides:
        ground(p,k,True,blade=-.21*breathe);ground(p,k,False)
        rot(p,'ear'+k,breathe+(1 if s==1 else -1)*wave(t))
    rot(p,'neck',-.72*breathe,1.7*wave(t-.06))
    rot(p,'head',1.62*breathe,1.3*wave(t-.14),-1.1*wave(t-.11))
    rot(p,'jaw',.15+1.3*(1-breathe))
    tail(p,[1.4*breathe,1.66*wave(2*t-.32),2*wave(2*t-.39),4*wave(2*t-.52)],[a*wave(t-.1*i) for i,a in enumerate([4,4,7,11])])
    if n=='idle':
        twitch=bez(t,[(0,0),(.55,0),(.566,-13),(.585,4),(.62,0),(1,0)])
        rot(p,'ear_R',twitch+breathe,-.6*twitch)
    elif n=='exhausted':
        heave=wave(2*t-.2)
        rot(p,'body',4-1.4*heave);pos(p,'body',-1.3+.52*heave)
        for s,k in sides:
            ground(p,k,True,-1,offset=s);ground(p,k,False,1)
            rot(p,'ear'+k,-12+3*heave,10*s)
        rot(p,'neck',19-4*wave(2*t-.28));rot(p,'head',-6-3*heave)
        rot(p,'jaw',18+9*wave(2*t-.38))
        tail(p,[.5,0,0,1],[2,5,4,3])
    else:
        # Pitch, gaze, tilt, mouth and the two independent ears.
        a,b,c,d,e,f=bez(t,gestures[n])
        rot(p,'neck',a*.58,b*.41,-c*.19)
        rot(p,'head',a*.42,b*.59,c);rot(p,'jaw',d)
        rot(p,'ear_L',e,-.76*e);rot(p,'ear_R',f,.73*f)
        if n in ('roar','bite','hurt'):
            load=bez(t,[(0,0),(.18,-.8),(.35,1),(.55,.65),(.84,0),(1,0)])
            pos(p,'body',-abs(load),load*{'roar':1,'bite':-3.25,'hurt':2}[n])
            for s,k in sides:ground(p,k,True);ground(p,k,False)
    return p
still=[0]*6
gestures={
'alert':[(0,still),(.10,[-8,6,0,0,19,10]),(.24,[-12,32,5,0,12,4]),(.5,[-11,33,4,0,10,6]),(.59,[-10,27,2,0,9,3]),(.74,[-6,-14,-5,2,0,16]),(.85,[-6,-14,-4,1,3,11]),(1,still)],
'sniff':[(0,still),(.26,[37,-13,3,2,4,2]),(.34,[34,-12,4,0,2,0]),(.4,[38,-11,4,1,0,0]),(.57,[40,7,-4,2,0,6]),(.63,[37,8,-4,0,2,5]),(.7,[41,9,-5,1,1,7]),(.9,[4,7,2,1,7,1]),(1,still)],
'trust':[(0,still),(.22,[7,13,-11,1,-6,2]),(.43,[11,22,-13,4,-12,-4]),(.58,[8,23,-9,3,-8,-2]),(.74,[-2,11,-3,1,-3,-2]),(1,still)],
'growl':[(0,still),(.2,[6,-6,-5,7,-9,-6]),(.4,[3,0,-2,18,-10,-12]),(.54,[4,0,-1,15,-11,-9]),(.68,[3,5,2,19,-12,-10]),(.81,[6,4,1,9,-7,-6]),(1,still)],
'roar':[(0,still),(.18,[12,-5,-3,7,2,5]),(.36,[-23,2,4,46,-17,-15]),(.5,[-27,4,6,47,-13,-15]),(.57,[-24,5,5,41,-13,-15]),(.67,[-26,6,4,44,-11,-12]),(.84,[-8,1,1,23,-8,-6]),(1,still)],
'bite':[(0,still),(.18,[-9,-7,-7,35,-11,-15]),(.34,[4,3,4,42,-16,-12]),(.46,[12,4,8,0,-14,-9]),(.6,[10,5,8,1,-11,-5]),(1,still)],
'hurt':[(0,still),(.17,[-12,17,-11,18,-21,-9]),(.36,[-7,22,-8,12,-17,-12]),(.65,[5,7,4,3,-9,-5]),(1,still)]}
cycle('idle',7.6,120,lambda t:idle(t,'idle'))
cycle('exhausted',1.95,36,lambda t:idle(t,'exhausted'))
for n,duration in zip(gestures,[3.1,2.85,2.4,1.85,2.2,.65,.55]):
    cycle(n,duration,round(duration*22),lambda t:idle(t,n),False)

def slide(t,sign):
    p=pose()
    load=wave(2*t-.06)
    rot(p,'body',3+1.8*load,sign*(5+2*wave(t)),sign*(-12+2*wave(t-.15)))
    pos(p,'body',-2.5-.43*load,.65,sign*1.55)
    rot(p,'pelvis',-6+3*wave(t),-sign*13,sign*6)
    pos(p,'pelvis',.55,-.55,-sign*.6)
    rot(p,'neck',7-2*load,sign*13,sign*5)
    rot(p,'head',-5-2*wave(2*t-.12),sign*11,sign*6)
    rot(p,'jaw',10+4*wave(2*t-.24))
    for s,k in sides:
        inside=s==sign
        rot(p,'ear'+k,-14 if inside else 1,6*s)
        for fore in (True,False):
            u=(t+(.5 if inside else 0)+(0 if fore else .43))%1
            z,h=bez(u,[(0,[-4,0]),(.48,[3.8,0]),(.62,[5,1.6]),(.84,[-2,3.1]),(1,[-4,0])])
            offset=(.2 if inside else 3.7)*s+(1 if fore else -1.5)*sign
            ground(p,k,fore,z+(-3.2 if fore else 2.6)*(1.28 if not inside else .48),h*(1 if inside else .68),h*3,offset,z*.24)
    tail(p,[20+3*load,10+3*wave(t),-6+5*wave(t-.19),-11+7*wave(t-.35)],
         [sign*(31+4*wave(t)),sign*(20+6*wave(t-.15)),sign*(5+7*wave(t-.3)),-sign*(13-10*wave(t-.48))])
    return p
for sign,n in [(-1,'drift_left'),(1,'drift_right')]:cycle(n,.55,32,lambda t:slide(t,sign))

def catch(t,n):
    p=pose()
    # Breast catches first. The hips continue down before the lumbar rebound.
    brake=n=='brake'
    wall=n=='impact'
    power={'landing':.72,'landing_heavy':1.18,'impact':1,'brake':.85}[n]
    y,x,hip,drop,jaw,bend=bez(t,[(0,[-.2,-1,1,0,3,8]),(.22,[-2.9,7,-3,5,9,16]),(.39,[-2.25,3,-8,11,16,21]),(.67,[-.25,-1,-2,4,7,11]),(.86,[.12,-.8,2,-2,3,3]),(1,[0]*6)])*power
    if wall:drop=-drop*1.65
    if brake:x-=5*math.sin(math.pi*t)
    rot(p,'body',x);pos(p,'body',y,(2.3 if wall or brake else -.84)*math.sin(math.pi*t))
    rot(p,'pelvis',hip);pos(p,'pelvis',-.8*math.sin(math.pi*t))
    rot(p,'neck',drop,(-12 if wall else 0)*math.sin(math.pi*t))
    rot(p,'head',-drop*.42,0,drop*.42 if wall else 0);rot(p,'jaw',jaw)
    for s,k in sides:
        rot(p,'ear'+k,-jaw*.63,3*s)
        late=max(0,1-t*3.1)
        for fore in (True,False):
            start=(-6 if brake else -3.7) if fore else (5 if not brake else -3)
            recovery=bez(t,[(0,[1,0]),(.38+.07*s,[1,0]),(.59+.07*s,[.54,1.85]),(.85+.07*s,[0,0]),(1,[0,0])])
            ground(p,k,fore,start*recovery[0],recovery[1]+(late*4 if not fore and not brake else 0),offset=s*recovery[0],blade=start*.3*recovery[0])
    tail(p,[bend,.38*bend,-.46*bend,7*wave(t)], [3*wave(t-i*.08) for i in range(4)])
    return p
for n,duration in [('landing',.38),('landing_heavy',.55),('impact',.61),('brake',.54)]:
    cycle(n,duration,20,lambda t:catch(t,n),False)

def leap(t,fast):
    p=pose()
    key=bez(t,[
      (0,[4,-1.6,-6,6,-3,-7,-12,13,-8,10,-7,0,7]),
      (.19,[-4,-.56,-11,-1,-9,-21,-21,26,9,6,4,9,12]),
      (.44,[-16,1,9,0,3,-33,-6,41,48,-13,29,21,14]),
      (.73,[-9,1,7,2,3,-31,-23,54,34,15,9,18,22]),
      (1,[-1,.19,-5,5,-2,-18,-33,42,10,31,6,7,18])])
    x,y,hip,neck,look,a,b,c,d,e,f,g,w=key
    if fast:
        x*=.53;neck+=4;a-=9;d+=16;w+=4
    rot(p,'body',x);pos(p,'body',y)
    rot(p,'pelvis',hip);rot(p,'neck',neck);rot(p,'head',look);rot(p,'jaw',6+4*wave(t-.2))
    for s,k in sides:
        rot(p,'ear'+k,-12*math.sin(math.pi*t),s*6)
        rot(p,'front'+k,a+s*(6 if fast else 2),0,s*5);rot(p,'forearm'+k,b);rot(p,'hand'+k,c)
        rot(p,'hind'+k,d-s*(6 if fast else 2),0,s*4);rot(p,'shin'+k,e);rot(p,'hock'+k,f);rot(p,'foot'+k,g)
    tail(p,[w,6+6*wave(t-.25),-6+7*wave(t-.4),-12+7*wave(t-.52)])
    return p
for n in ('jump','jump_run'):cycle(n,.34,14,lambda t:leap(t,n=='jump_run'),False)
def fall(t):
    p=pose()
    rot(p,'body',8+2*wave(t),0,2*wave(t+.2));rot(p,'pelvis',-7+2*wave(t-.2))
    rot(p,'neck',5-3*wave(t));rot(p,'head',-6+2*wave(t-.16));rot(p,'jaw',9+2*wave(t-.27))
    for s,k in sides:
        rot(p,'ear'+k,7+2*wave(t),s*2)
        rot(p,'front'+k,-26+4*wave(t+.12*s),0,s*18);rot(p,'forearm'+k,19+3*wave(t-.1));rot(p,'hand'+k,-9,0,-s*11)
        rot(p,'hind'+k,9+3*wave(t-.3*s),0,s*11);rot(p,'shin'+k,10);rot(p,'hock'+k,-12);rot(p,'foot'+k,8)
    tail(p,[21,10+6*wave(t),-6+6*wave(t-.2),-12+9*wave(t-.38)],[5*wave(t-.2*i) for i in range(4)])
    return p
cycle('fall',1.25,26,fall)
def glide(t):
    p=pose()
    bank=2.9*wave(t)+1.4*wave(2*t-.04)
    rot(p,'body',1.65+1.5*wave(t+.24),0,bank)
    rot(p,'pelvis',-1.6-1.65*wave(t+.07),2*wave(t-.21),-.56*bank)
    rot(p,'neck',3.25-2.5*wave(t+.08),2*wave(t),-bank*.45)
    rot(p,'head',-3+1.5*wave(t-.17),1.2*wave(t-.2),-bank*.45)
    rot(p,'jaw',1.4+.96*wave(t-.37))
    for s,k in sides:
        rot(p,'ear'+k,-11+1.4*wave(3*t+.21*s),s*6)
        rot(p,'spread'+k,0,0,90*s)
        rot(p,'front'+k,-16+2*wave(t-.04*s),0,-12*s+bank*.43)
        rot(p,'forearm'+k,30+1.55*wave(t-.19*s),0,6*s-bank*.33)
        rot(p,'hand'+k,39+3*wave(t-.43*s),43*s,-4*s)
        rot(p,'hind'+k,49+3*wave(t-.23*s),0,s*12);rot(p,'shin'+k,4-3*wave(t-.18));rot(p,'hock'+k,20+4*wave(t+.22*s));rot(p,'foot'+k,17)
        p['patagium'+k]['scale']=[1,20.44,1.49]
    tail(p,[19-3*wave(t),10+3*wave(t-.21),-9+4*wave(t-.38),-23+6*wave(t-.6)],[a*wave(t-.13*i) for i,a in enumerate([7,5,5,8])])
    return p
cycle('glide',3.4,44,glide)
def deploy(t):
    p,q=fall(0),glide(0)
    for n,trs in p.items():
        for ch,v in trs.items():
            u=t*t*(3-2*t)
            if 'patagium' in n:u=u*u
            trs[ch]=mix(np.array(v),np.array(q[n][ch]),u)
    return p
cycle('deploy',.3,12,deploy,False)
if __name__=='__main__':
    out.mkdir(exist_ok=True)
    for f in ['hyde.geo.json','hyde.png','hyde_glowmask.png']:shutil.copyfile(base/f,out/f)
    (out/'hyde_motion.bbmodel').write_text(json.dumps(bb,ensure_ascii=False),encoding='utf8')
    (out/'hyde.animation.json').write_text(json.dumps(dict(format_version='1.8.0',animations=clips),indent=2))
    shutil.copyfile(out/'hyde.animation.json',runtime/'hyde.animation.json')
    print(len(clips),'clips')
