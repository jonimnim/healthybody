"""Build the rigged mascot and workout clips. Units here are millimetres, Y up, +Z forward."""
from pathlib import Path
import json
import struct
from motions import CLIPS, motion
import numpy as np
from scipy.spatial.transform import Rotation
from skimage.measure import marching_cubes
import fast_simplification
import trimesh
from trimesh.ray.ray_pyembree import RayMeshIntersector

OUT = Path(__file__).resolve().parents[2] / 'app/src/main/assets/coach.glb'
SKIN, BLUE, NAVY = 'f7f3f6', '1566b8', '0a3979'
parts = []
bones = []
def joint(name, parent, x, y, z):
    bones.append((name, parent, np.array([x,y,z], float)))
    return len(bones)-1

root = joint('Pelvis', -1, 0,166,0)
spine = joint('Spine', root, 0,188,0)
head = joint('Head', spine, 0,352,0)
sides = {}
for s, suffix in [(-1,'.R'), (1,'.L')]:
    thigh = joint('Thigh'+suffix, root, s*31,166,0)
    shin = joint('Shin'+suffix, thigh, s*42,99,5)
    foot = joint('Foot'+suffix, shin, s*49,32,0)
    arm = joint('UpperArm'+suffix, spine, s*66,299,0)
    fore = joint('Forearm'+suffix, arm, s*82,234,-5)
    hand = joint('Hand'+suffix, fore, s*99,162,5)
    eye = joint('Eye'+suffix, head, s*21,425,46)
    lid = joint('Eyelid'+suffix, head, s*21,425,46)
    sides[s] = thigh,shin,foot,arm,fore,hand,eye,lid

def smooth(a,b,k):
    return np.minimum(a,b)-np.maximum(k-np.abs(a-b),0)**2/(4*k)

def fade(x,lo,hi):
    t = np.clip((x-lo)/(hi-lo),0,1)
    return t*t*(3-2*t)

def surface(bounds, step, field, target):
    axes = [np.arange(a,b,step,dtype='f') for a,b in bounds]
    grid = field(*np.meshgrid(*axes,indexing='ij',sparse=True))
    v,f,_,_ = marching_cubes(grid,0,spacing=(step,)*3,gradient_direction='ascent')
    v += np.array([a[0] for a in axes])
    if len(f)>target:
        v,f = fast_simplification.simplify(v,f,target_count=target,agg=5)
    return v, f

def add(mesh, color, weights, shade=1):
    v,f = mesh
    v = np.asarray(v,float)
    f = np.array(f,int)
    a,b,c = v[f].transpose(1,0,2)
    if np.sum(np.cross(b-a,c-a)*a) < 0: f = f[:,::-1]
    normal = np.zeros_like(v)
    a,b,c = v[f].transpose(1,0,2)
    n = np.cross(b-a,c-a)
    for i in range(3): np.add.at(normal, f[:,i], n)
    _, group = np.unique(v.round(5),axis=0,return_inverse=True)
    welded = np.zeros_like(v)
    np.add.at(welded,group,normal)
    normal = welded[group]
    normal /= np.maximum(np.linalg.norm(normal,axis=1,keepdims=True),1e-10)
    if isinstance(weights,int): weights={weights:1}
    w = np.zeros((len(v),len(bones)))
    for index,value in weights.items(): w[:,index] = value
    idx = np.argsort(-w,axis=1)[:,:4]
    w = np.take_along_axis(w,idx,axis=1)
    w /= w.sum(axis=1,keepdims=True)
    idx[w==0] = 0
    colors = np.ones((len(v),3))*list(bytes.fromhex(color)) if isinstance(color,str) else color
    parts.append((v,normal,colors*np.asarray(shade).reshape(-1,1),idx,w,f))

def ell(x,y,z,cx,cy,cz,a,b,c):
    return (np.sqrt(((x-cx)/a)**2+((y-cy)/b)**2+((z-cz)/c)**2)-1)*min(a,b,c)

def tube(x,y,z,p,q,r):
    a,b,c = np.subtract(q,p)
    x,y,z = x-p[0],y-p[1],z-p[2]
    h = np.clip((x*a+y*b+z*c)/(a*a+b*b+c*c),0,1)
    return np.sqrt((x-h*a)**2+(y-h*b)**2+(z-h*c)**2)-r

def upper(x,y,z):
    x = abs(x)
    body = ell(x,y,z,0,256,0,53,92,35)
    body = smooth(body,ell(x,y,z,0,211,0,48,42,33),8)
    body = smooth(body,ell(x,y,z,0,299,0,73,45,41),14)
    body = smooth(body,ell(x,y,z,0,342,0,23,27,22),8)
    body = smooth(body,ell(x,y,z,28,297,21,36,32,22),10)
    for i in range(3):
        body = smooth(body,ell(x,y,z,11,228+14*i,30+i*1.35,12.5,9,7),3)
    arm = ell(x,y,z,67,300,0,25,30,29)
    arm = smooth(arm,ell(x+(y-263)*.23,y,z,78,263,0,24,36,25),8)
    arm = smooth(arm,tube(x,y,z,(81,240,-4),(90,207,0),18),9)
    arm = smooth(arm,ell(x+(y-210)*.24,y,z,89,210,-1,22,32,23),6)
    arm = smooth(arm,tube(x,y,z,(92,202,0),(99,167,5),16),5)
    return smooth(np.maximum(body,182-y),arm,9)

v,f = surface([(-124,125),(145,368),(-56,56)],2,upper,17300)
x,y,z = v.T
w = {}
w[head] = fade(y,336,355)
w[root] = (1-fade(y,180,228))*(1-fade(abs(x),48,65))
for s,(_,_,_,a,b,h,_,_) in sides.items():
    influence = fade(s*x,42,78)
    elbow = 1-fade(y,211,256)
    hand = 1-fade(y,161,188)
    w[a],w[b],w[h] = influence*(1-elbow),influence*(elbow-hand),influence*hand
w[spine] = np.maximum(0,1-sum(w.values()))
add((v,f),SKIN,w,1-.16*np.exp(-((y-345)/15)**2)-.08*np.exp(-((abs(x)-58)/8)**2-((y-271)/17)**2))

def leg(x,y,z):
    calf = ell(x+(y-65)*.11,y,z,46,63,-3,25,35,26)
    calf = smooth(calf,tube(x,y,z,(49,20,0),(42,92,5),19),6)
    calf = smooth(calf,ell(x,y,z,42,100,6,22,21,23),5)
    thigh = ell(x+(y-141)*.18,y,z,34,142,3,29,45,32)
    thigh = smooth(thigh,ell(x,y,z,30,168,-5,31,34,36),6)
    foot = ell(x,y,z,52,13,13,27,15,37)
    foot = smooth(foot,ell(x,y,z,56,11,31,29,12,22),6)
    return np.maximum(-y,smooth(smooth(calf,thigh,9),foot,9))

def seam(v, faces, height):
    # Cut the shared surface on the hem so blue and skin never interpolate across a triangle.
    delta = v[:,1] - height - .14*(v[:,0]-34)
    for sign in (-1,1):
        inside = sign*delta >= 0
        points = list(v)
        polygons = list(faces[inside[faces].all(axis=1)])
        cache = {}
        for face in faces[inside[faces].any(axis=1) & ~inside[faces].all(axis=1)]:
            poly = []
            for a,b in zip(face,np.roll(face,-1)):
                if inside[a]: poly.append(a)
                if inside[a] != inside[b]:
                    key = (min(a,b),max(a,b))
                    if key not in cache:
                        cache[key] = len(points)
                        points.append(v[a]+(v[b]-v[a])*delta[a]/(delta[a]-delta[b]))
                    poly.append(cache[key])
            for i in range(1,len(poly)-1): polygons.append([poly[0],poly[i],poly[i+1]])
        used,indices = np.unique(polygons,return_inverse=True)
        yield np.array(points)[used],indices.reshape(-1,3)

v,f = surface([(-6,89),(-5,212),(-49,60)],1.8,leg,7800)
for fabric,(v,f) in enumerate(seam(v,f,142)):
    for s,(thigh,shin,foot,*_) in sides.items():
        x,y,z = v.T
        ankle = 1-fade(y,19,51)
        knee = fade(y,79,119)
        hip = fade(y,153,191)
        shade = .82+.18*fade(y,0,28)
        if fabric: shade *= .67+.33*fade(y-.14*(x-34),142,145)
        else: shade *= 1-.09*fade(y,126,142)
        add((v*[s,1,1],f),BLUE if fabric else SKIN,
            {root:hip,thigh:knee-hip,shin:1-knee-ankle,foot:ankle},shade)

def grid(u,v,fn):
    cols = len(v)
    a = np.arange((len(u)-1)*cols).reshape(-1,cols)[:,:-1].ravel()
    f = np.vstack([np.stack([a,a+1,a+cols],1),np.stack([a+1,a+cols+1,a+cols],1)])
    return np.stack(fn(*np.meshgrid(u,v,indexing='ij')),axis=-1).reshape(-1,3),f

def ball(center,radii,color,bone,n=16,rotation=None):
    v,f = grid(np.linspace(-np.pi/2,np.pi/2,n+1),np.linspace(0,2*np.pi,n*2+1),
        lambda t,a:(np.cos(t)*np.sin(a),np.sin(t),np.cos(t)*np.cos(a)))
    v *= radii
    if rotation is not None: v = rotation.apply(v)
    add((v+center,f),color,bone)

def cord(points,radii,color,bone,n=12):
    path = np.array(points,float)
    tangent = np.gradient(path,axis=0)
    if np.all(path[:,:2] == path[0,:2]): tangent[:] = [0,0,1]
    tangent /= np.linalg.norm(tangent,axis=1,keepdims=True)
    u = np.cross(tangent,[0,0,1] if abs(tangent[0,2])<.9 else [0,1,0])
    u /= np.linalg.norm(u,axis=1,keepdims=True)
    v = np.cross(tangent,u)
    def ring(i,t):
        i = i.astype(int)
        d = np.cos(t)[...,None]*u[i]+np.sin(t)[...,None]*v[i]
        p = path[i]+d*np.asarray(radii)[i,None]
        return tuple(p.transpose(2,0,1))
    add(grid(np.arange(len(path)),np.linspace(0,2*np.pi,n+1),ring),color,bone)

ball((0,174,-1),(55,30,38),BLUE,root,24)
for y,r,h,col in [(195,51,7,BLUE),(201,51,2,NAVY)]:
    v,f = grid(np.linspace(-1,1,5),np.linspace(0,2*np.pi,65),
        lambda t,a:((r+1-t*t)*np.sin(a),y+t*h,(36+1-t*t)*np.cos(a)))
    add((v,f),col,{root:.7,spine:.3})

face_start = len(parts)
def skull(x,y,z):
    d = ell(x,y,z,0,413,0,60,62,58)
    d = smooth(d,ell(x,y,z,0,393,12,53,41,46),9)
    d = smooth(d,ell(abs(x),y,z,32,404,42,21,15,12),9)
    d = -smooth(-d,ell(abs(x),y,z,21,425,54,17,18,16),4)
    return d

v,f = surface([(-65,66),(345,480),(-65,80)],1.45,skull,10500)
x,y,z = v.T
cheek = np.exp(-((abs(x)-36)/16)**2-((y-404)/10)**2)*fade(z,28,47)
shade = 1-.2*np.exp(-((abs(x)-21)/19)**2-((y-425)/20)**2)*fade(z,25,42)
shade -= .18*np.exp(-(x/16)**2-((y-400)/5)**2)*fade(z,30,50)
add((v,f),np.array([248,244,247])-cheek[:,None]*[0,25,20],head,shade)
ball((0,408,59),(12.6,9.4,11.3),'f0cdca',head,24)
for s,(*_,eye,lid) in sides.items():
    ball((s*6,403,66),(2,1.05,1.5),'b58580',head,8)
    ball((s*21,425,46),(16,17,14),'fffefe',eye,24)
    for r,col,lift in [(11.9,'11243a',.18),(10.9,'116caf',.36),(8.8,'080e1a',.52)]:
        def iris(d,a):
            x = d*np.cos(a)-s
            y = d*np.sin(a)-1
            return s*21+x,425+y,46+14*np.sqrt(1-(x/16)**2-(y/17)**2)+lift
        add(grid(np.linspace(0,r,8),np.linspace(0,2*np.pi,36),iris),col,eye)
    ball((s*20-4,429,59.7),(2.6,2.6,1.3),'ffffff',eye,9)
    ball((s*20+5,420,59),(1,1,.6),'9dd7ff',eye,7)
    t = np.linspace(0,1,22)
    x = 10+30*t
    y = 455-11*t+6*np.sin(np.pi*t)
    z = np.sqrt(np.maximum(0,60**2-x*x-((y-413)*.96)**2))
    cord(np.stack([s*x,y,z],1),[0,3.8,*np.linspace(4.6,1.8,19),0],'654032',head)
    # A spherical cap pivots over the eye on its own lid joint.
    def cap(t,a):
        return s*21+17.1*np.sin(a),425+17.9*np.cos(a)*np.sin(t),46+17.9*np.cos(a)*np.cos(t)
    add(grid(np.linspace(.89,3.8,24),np.linspace(-1.57,1.57,30),cap),SKIN,lid)

def smile(t,q):
    x = 30*t
    top = 391+9*t*t
    y = top-q*17*(1-t*t)**.82
    z = 12+46*np.sqrt(np.maximum(.001,1-(x/53)**2-((y-393)/41)**2))
    return x,y,z+2.25
for lo,hi,col,offset in [(0,1,'411a23',0),(.055,.41,'fffefa',.5),(.73,.97,'e87371',.6)]:
    t = np.linspace(-1,1,48)*(.64 if lo>.5 else .85 if lo else 1)
    v,f = grid(t,np.linspace(lo,hi,8),smile)
    if lo>.5: v[:,1] += 1.4*(1-(v[:,0]/19.2)**2)
    add((v+[0,0,offset],f),col,head)

# The squat plate has a slightly larger head than the standing curl plate.
pivot = np.array([0,413,0])
for part in parts[face_start:]:
    part[0][:] = (part[0]-pivot)*1.105+pivot-[0,4,0]
for _,(*_,eye,lid) in sides.items():
    for index in (eye,lid):
        point = bones[index][2]
        point[:] = (point-pivot)*1.105+pivot-[0,4,0]

def emblem(t,a):
    r = np.cos(t)
    x = np.sin(a)**3
    y = (13*np.cos(a)-5*np.cos(2*a)-2*np.cos(3*a)-np.cos(4*a))/16
    return 32+18*x*r,319+18*y*r,40+7*np.sin(t)-x*r*4+y*r*-5
add(grid(np.linspace(-1.57,1.57,16),np.linspace(0,2*np.pi,48),emblem),'ce3638',spine)

def grip(x,y,z):
    # Local +X is the back of the hand. The thumb crosses the curled index finger on -X.
    palm = ell(x,y,z,4,169,5,15,12,22)
    palm = smooth(palm,ell(x,y,z,13,160,5,7,13,21),4)
    for i in range(4):
        along = -10 + 10*i
        path = [(14,158),(15,152),(12,146),(5,142),(-3,142),(-10,146),(-12,153)]
        finger = np.inf
        for (xa,ya),(xb,yb) in zip(path,path[1:]):
            finger = smooth(finger,tube(x,y,z,(xa,ya,along),(xb,yb,along),4.8),.9)
        palm = smooth(palm,finger,2.7)
    thumb = tube(x,y,z,(-6,170,17),(-15,161,19),6.2)
    thumb = smooth(thumb,tube(x,y,z,(-15,161,19),(-16,154,9),5.7),2)
    return smooth(palm,thumb,2.2)

before_grips = len(parts)
props = {}
def open_hand(x,y,z):
    palm = ell(x,y,z,1,155,5,11,20,20)
    for i,length in enumerate((26,31,34,30)):
        along = -9+9*i
        finger = tube(x,y,z,(0,147,along),(-2,147-length,along),4.35)
        palm = smooth(palm,finger,3)
    thumb = tube(x,y,z,(-3,160,20),(-8,141,29),5.6)
    return smooth(palm,thumb,4)

open_vertices,open_faces = surface([(-18,17),(103,181),(-19,39)],1,open_hand,3100)

grip_vertices,grip_faces = surface([(-25,25),(133,185),(-20,31)],.85,grip,5700)
for s,(_,_,_,_,_,hand,*_) in sides.items():
    cx = s*99
    key = "R" if s<0 else "L"
    props['grip'+key] = joint("Grip."+key,hand,cx,162,5)
    add((grip_vertices*[s,1,1]+[cx,0,0],grip_faces),SKIN,props['grip'+key])
    props[key] = hand = joint("Dumbbell."+key,hand,cx,162,5)
    cord([(cx,155,z) for z in (-36,46)],[7,7],'718097',hand,24)
    for end in (-1,1):
        for profile,col in [([(24,0),(24,21),(25,25),(28,27),(43,27),(46,25),(47,22),(47,0)],'38465c'),
                            ([(47,20),(48,19),(48,0)],'273549'), ([(48,12),(50,11),(51,0)],'526079'),
                            ([(29,27),(30,27.3),(31,27)],'202e43')]:
            cord([(cx,155,5+end*t) for t,_ in profile],[r for _,r in profile],col,hand,36)

body_end = len(parts)
def box(bone, center, size, color, radius=4):
    half = np.array(size)*.5
    def field(x,y,z):
        d = [abs(c)-h+radius for c,h in zip((x,y,z),half)]
        return np.sqrt(sum(np.maximum(q,0)**2 for q in d))-radius
    v,f = surface([(-h-5,h+5) for h in half],2,field,530)
    add((v+center,f),color,bone)

for s,key in [(-1,'R'),(1,'L')]:
    props['palm'+key] = joint("Palm."+key,sides[s][5],99*s,162,5)
    add((open_vertices*[s,1,1]+[99*s,0,0],open_faces),SKIN,props['palm'+key])

for key,name in zip('BSPCT',('Bench','Seat','Step','Calf block','Bar')):
    props[key] = joint(name,-1,0,0,0)
for key,length,center in [('B',340,-116),('S',100,0)]:
    bone = props[key]
    height = 88 if key=='B' else 74
    box(bone,[0,height-11,center],[119,22,length],'2d4463',8)
    box(bone,[0,height-25,center],[87,10,length-14],'182d46')
    for s in (-1,1):
        z = center+s*(length/2-22)
        box(bone,[0,(height-24)/2,z],[21,height-28,18],'78899d')
        box(bone,[0,6,z],[135,12,23],'364963')
        for x in (-58,58):
            box(bone,[x,6,z],[20,12,25],'233148')
for key,h,z,length in [('P',60,52,109),('C',25,45,46)]:
    box(props[key],[0,h/2,z],[196,h,length],'405573',6)
    box(props[key],[0,h-4,z],[193,8,length-3],'243752',3)
cord([(-218,453,83),(218,453,83)],[7,7],'a1aec1',props['T'],24)
for s in (-1,1):
    cord([(s*x,453,83) for x in (74,138)],[8,8],'364963',props['T'],24)

def rotate_between(a,b):
    a,b = a/np.linalg.norm(a),b/np.linalg.norm(b)
    axis = np.cross(a,b)
    return Rotation.from_quat([*axis,1+np.dot(a,b)])

def squat_chain(depth):
    # Start at the planted ankle. Each link keeps its bind length as the knees open.
    thigh,shin,foot,*_ = sides[1]
    hip0,knee0,ankle = (bones[i][2] for i in (thigh,shin,foot))
    knee_x = knee0[0]+13*depth
    def link(rest, lateral, angle):
        start = np.arctan2(rest[2],rest[1])
        tilt = start + (np.deg2rad(angle)-start)*depth
        radius = np.sqrt(rest@rest - lateral*lateral)
        return np.array([lateral,radius*np.cos(tilt),radius*np.sin(tilt)])
    knee = ankle + link(knee0-ankle,knee_x-ankle[0],26)
    hip = knee + link(hip0-knee0,hip0[0]-knee_x,-85)
    return hip-[hip0[0],0,0],knee

def pose(t):
    # Slower eccentric phase, brief hold, then rise. Both ankles stay in bind space.
    down = fade(t,.23,2.25) - fade(t,2.54,4.35)
    breathing = np.sin(2*np.pi*t/4.8)
    base,knee_left = squat_chain(down)
    rotations = [Rotation.identity() for _ in bones]
    rotations[spine] = Rotation.from_euler('x', 21*down + 4*np.sin(np.pi*down) + .9*breathing,degrees=True)
    rotations[head] = Rotation.from_euler('xy',[6*down+breathing, -3*down],degrees=True)
    for s,(thigh,shin,foot,arm,fore,hand,eye,lid) in sides.items():
        hip = base + [31*s,0,0]
        ankle = bones[foot][2]
        knee = knee_left*[s,1,1]
        upper = bones[shin][2]-bones[thigh][2]
        lower = ankle-bones[shin][2]
        rotations[thigh] = rotate_between(upper,knee-hip)
        rotations[shin] = rotate_between(lower,ankle-knee)
        rotations[arm] = Rotation.from_euler('xz',[3*down, s*(8*down+.5*breathing)],degrees=True)
        rotations[fore] = Rotation.from_euler('xz',[-4*down-1.6*breathing,s*5*down],degrees=True)
        rotations[hand] = Rotation.from_euler('yz',[-s*3,s*4*down],degrees=True)
        rotations[eye] = rotations[head]*Rotation.from_euler('xy',[-2*down,2*breathing],degrees=True)
        blink = 1-fade(min(abs(t-.65),abs(t-3.4)),.023,.135)
        rotations[lid] = rotations[head]*Rotation.from_euler('x',127*blink,degrees=True)
    local = [r if p<0 else rotations[p].inv()*r for r,(_,p,_) in zip(rotations,bones)]
    return base, np.stack([r.as_quat() for r in local])

binary = bytearray()
doc = dict(asset=dict(version='2.0',generator='Healthy Body'),bufferViews=[],accessors=[],nodes=[],
           scenes=[dict(nodes=[len(bones)+1,len(bones)])],scene=0)
def accessor(data,kind,component=5126,bounds=False):
    data = np.ascontiguousarray(data,dtype={5126:'<f4',5123:'<u2',5121:'u1'}[component])
    assert np.isfinite(data).all()
    binary.extend(bytes(-len(binary)%4))
    index = len(doc['bufferViews'])
    doc['bufferViews'].append(dict(buffer=0,byteOffset=len(binary),byteLength=data.nbytes))
    binary.extend(data.tobytes())
    acc = dict(bufferView=index,componentType=component,type=kind,count=len(data))
    if bounds:
        acc.update(min=np.atleast_1d(data.min(0)).tolist(),max=np.atleast_1d(data.max(0)).tolist())
    doc['accessors'].append(acc)
    return index

v,n,color,j,w = [np.concatenate(a) for a in list(zip(*parts))[:5]]
assert len(v)<65536
offsets = np.cumsum([0]+[len(p[0]) for p in parts])
triangles = np.concatenate([p[-1]+offset for p,offset in zip(parts,offsets)])
norms = np.linalg.norm(n,axis=1)
n[norms<.5] = [0,1,0]
def occlusion(v,n,triangles):
    mesh = trimesh.Trimesh(vertices=v,faces=triangles,process=False)
    tracer = RayMeshIntersector(mesh)
    occ = np.zeros(len(v))
    start = v+n*.35
    for i in range(48):
        h = (i+.5)/24-1
        radius = np.sqrt(1-h*h)
        rays = n + [radius*np.sin(i*2.39996),h,radius*np.cos(i*2.39996)]
        hit,idx,_ = tracer.intersects_location(start,rays,multiple_hits=False)
        occ[idx] += np.exp(-np.linalg.norm(hit-start[idx],axis=1)/22)
    return 1-.46*occ/48

end = offsets[body_end]
# A closed fist and dumbbell are hidden in open-hand poses. Their baked shadow
# would leave a dark ring on the exposed wrist.
arms_end = offsets[before_grips]
color[:arms_end] *= occlusion(v[:arms_end],n[:arms_end],triangles[triangles[:,0]<arms_end])[:,None]
grip_faces = triangles[(triangles[:,0]>=arms_end) & (triangles[:,0]<end)] - arms_end
color[arms_end:end] *= occlusion(v[arms_end:end],n[arms_end:end],grip_faces)[:,None]
attr = dict(POSITION=accessor(v/1000,'VEC3',bounds=True), NORMAL=accessor(n,'VEC3'),
            COLOR_0=accessor((np.clip(color,0,255)/255)**2.2,'VEC3'),
            JOINTS_0=accessor(j,'VEC4',5121),WEIGHTS_0=accessor(w,'VEC4'))
for acc in attr.values(): doc['bufferViews'][acc]['target'] = 34962
doc['materials'] = [dict(name='Satin',doubleSided=True,pbrMetallicRoughness=dict(metallicFactor=0,roughnessFactor=.56))]
doc['meshes'] = [dict(name='Coach',primitives=[dict(attributes=attr,indices=accessor(triangles.ravel(),'SCALAR',5123),material=0)])]
doc['bufferViews'][-1]['target'] = 34963
inverse = []
for i,(name,parent,point) in enumerate(bones):
    shift = point if parent<0 else point-bones[parent][2]
    node = dict(name=name,translation=(shift/1000).tolist())
    if parent>=0: doc['nodes'][parent].setdefault('children',[]).append(i)
    doc['nodes'].append(node)
    matrix = np.eye(4)
    matrix[3,:3] = -point/1000
    inverse.append(matrix.ravel())
doc['skins'] = [dict(joints=list(range(len(bones))),skeleton=len(bones)+1,inverseBindMatrices=accessor(inverse,'MAT4'))]
doc['nodes'].append(dict(name='Mascot',mesh=0,skin=0))
doc['nodes'].append(dict(name='World',children=[i for i,(_,p,_) in enumerate(bones) if p<0]))
times = np.linspace(0,4.8,145)
timeline = accessor(times,'SCALAR',bounds=True)
positions,rotations = map(np.array,zip(*(pose(t) for t in times)))
assert np.allclose(positions[0],positions[-1]) and np.allclose(rotations[0],rotations[-1])
assert np.min(np.sum(rotations[1:]*rotations[:-1],axis=2))>0
knees = []
for point,frame in zip(positions,rotations):
    joints = [point]
    angles = [Rotation.from_quat(frame[0])]
    for i,(name,parent,bind) in enumerate(bones[1:],1):
        if parent<0: continue
        joints.append(joints[parent]+angles[parent].apply(bind-bones[parent][2]))
        angles.append(angles[parent]*Rotation.from_quat(frame[i]))
        if name.startswith('Foot'):
            assert np.linalg.norm(joints[i]-bind)<.001 and angles[i].magnitude()<1e-6
    knees.append(joints[sides[1][1]][2])
# A descending hip must not pull the knee back toward the ankle at the bottom.
assert np.all(np.diff(knees)*np.diff(positions[:,1]) <= 1e-6)
assert min(positions[:,2]) > -40 and 26 < max(knees) < 33
def check_wrists(number, frames):
    # Check the final local tracks, including inherited shoulder and elbow rotations.
    for side,(_,_,_,arm,fore,hand,*_) in sides.items():
        wrist = Rotation.from_quat(frames[:,hand])
        label = (CLIPS[number][0], bones[hand][0])
        assert wrist.magnitude().max() < np.deg2rad(85), label
        world = Rotation.identity()
        for joint_id in (root,spine,arm,fore,hand):
            world = world * Rotation.from_quat(frames[:,joint_id])
        palm = world.apply([-side,0,0])
        thumb = world.apply([0,0,1])
        if number in (1,8,13,14):  # Presses and overhand pull-up
            assert np.all(palm[:,2] > 0) and np.all(side*thumb[:,0] < -.95), label
        elif number == 7:
            assert np.all(palm[:,2] < -.8) and np.all(side*thumb[:,0] < -.95), label
        elif number == 3:
            assert np.all(side*thumb[:,0] > .95), label
        elif number == 4:
            assert np.all(thumb[:,1] > .95), label
        elif number == 11 and side > 0:
            # The inner surface of the open palm must stay on the side of the waist.
            torso = Rotation.from_quat(frames[:,spine])
            upper = torso * Rotation.from_quat(frames[:,arm])
            lower = upper * Rotation.from_quat(frames[:,fore])
            elbow = torso.apply(bones[arm][2]-bones[spine][2]) + upper.apply(bones[fore][2]-bones[arm][2])
            contact = elbow + lower.apply(bones[hand][2]-bones[fore][2]) + world.apply([-10,-7,0])
            belt = .7*np.array([51,14,2]) + .3*torso.apply([51,14,2])
            assert np.max(np.linalg.norm(contact-belt,axis=1)) < 2, label
            assert np.all(np.abs(contact[:,2]) < 5), label
            assert np.all(elbow[:,0] > contact[:,0]+18), label
            assert np.all(palm[:,0] < -.9) and np.all(thumb[:,1] > .6), label
        elif number in (5,17) or (number == 2 and side > 0):
            assert np.all(palm[:,1] < -.7), label
        else:
            assert np.all(side*palm[:,0] < -.7), label

doc['animations'] = []
for number,(name,yaw,pitch,y,z,half,visible) in enumerate(CLIPS):
    if number:
        samples = (motion(number,t,bones,sides,fade,rotate_between) for t in times)
        positions,rotations,lifts,hands = map(np.array,zip(*samples))
    else:
        lifts = np.zeros(len(times))
    for k in range(1,len(times)):
        dots = (rotations[k]*rotations[k-1]).sum(1)
        rotations[k,dots<0] *= -1
    assert np.allclose(positions[0],positions[-1]) and np.allclose(rotations[0],rotations[-1]), name
    assert np.min(np.sum(rotations[1:]*rotations[:-1],axis=2))>.85,name
    check_wrists(number,rotations)
    clip = dict(name=name,samplers=[],channels=[],extras=dict(yaw=yaw,pitch=pitch,y=y,z=z,half=half))
    def channel(node,path,values):
        output = accessor(values,'VEC4' if path=='rotation' else 'VEC3')
        clip['channels'].append(dict(sampler=len(clip['samplers']),target=dict(node=node,path=path)))
        clip['samplers'].append(dict(input=timeline,output=output,interpolation='LINEAR'))
    channel(root,'translation',positions/1000)
    for i in range(19):
        channel(i,'rotation',rotations[:,i])
    for s,(_,_,_,arm,*_) in sides.items():
        shift = np.tile(bones[arm][2]-bones[spine][2],(len(times),1))
        shift[:,1] += lifts
        channel(arm,'translation',shift/1000)
    visible = set(visible)
    for side in 'RL':
        palm = number in (5,17) or (number in (2,11) and side=='L')
        visible.add(('palm' if palm else 'grip')+side)
    for key,index in props.items():
        channel(index,'scale',np.full((len(times),3),float(key in visible)))
    if number==4:
        # Both palms support the top plate of one upright dumbbell.
        channel(props['R'],'translation',hands/1000)
    channel(props['B'],'translation',np.tile([.022,0,.129] if number==2 else [0,0,0],(len(times),1)))
    doc['animations'].append(clip)
doc['buffers'] = [dict(byteLength=len(binary))]
header = json.dumps(doc,separators=(',',':')).encode()
header += b' '*(-len(header)%4)
binary.extend(bytes(-len(binary)%4))
OUT.write_bytes(struct.pack('<4sIII4s',b'glTF',2,len(header)+len(binary)+28,len(header),b'JSON')+
                header+struct.pack('<I4s',len(binary),b'BIN\0')+binary)
print(len(v),'vertices,',len(triangles),'triangles,',len(bones),'joints')
