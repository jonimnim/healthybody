"""Global joint targets for the workout catalogue. Coordinates in mm."""
import numpy as np
from scipy.spatial.transform import Rotation

# Name, camera yaw and pitch, target height and depth, half-frame, visible equipment.
CLIPS = [
    ('Dumbbell squat', 14,5,233,0,258,'RL'),
    ('Bench press', 60,17,150,-55,267,'RLB'),
    ('One arm row', -62,12,198,18,231,'RB'),
    ('Biceps curl', 26,6,233,0,258,'RL'),
    ('Seated triceps extension', 72,8,220,0,251,'RS'),
    ('Crunch', 73,14,109,-66,255,''),
    ('Step up', -76,6,262,2,293,'RLP'),
    ('Deadlift', 46,8,229,53,264,'RL'),
    ('Seated press', 19,7,207,0,244,'RLS'),
    ('Calf raise', -62,5,255,0,279,'RLC'),
    ('Shrug', 17,5,233,0,258,'RL'),
    ('Side bend', 15,5,233,0,258,'R'),
    ('Forward lunge', -73,7,231,53,266,'RL'),
    ('Floor press', 54,19,116,-65,257,'RL'),
    ('Pull up', 24,2,305,15,333,'T'),
    ('Hammer curl', 32,6,233,0,258,'RL'),
    ('Lying triceps extension', 68,16,150,-55,267,'RLB'),
    ('Leg raise', 77,13,109,-76,268,''),
]

def unit(v):
    return v / np.linalg.norm(v)

def turn(axis, degrees):
    return Rotation.from_euler(axis, degrees, degrees=True)

def bend(a, b, pole, first, second):
    # Intersect two spheres and pick the elbow or knee on the requested side.
    direction = unit(b-a)
    distance = np.linalg.norm(b-a)
    assert abs(first-second)<distance<=first+second, (a,b,distance)
    along = (distance**2 + first**2 - second**2)/(2*distance)
    transverse = unit(pole - direction*np.dot(pole,direction))
    return a + along*direction + np.sqrt(max(0,first**2-along**2))*transverse

def grip(direction, thumb):
    # Local +Z points toward the thumb. Reversing it flips the palm on a symmetric bar.
    z = unit(np.array(thumb,float))
    x = unit(np.cross(-direction,z))
    return Rotation.from_matrix(np.column_stack((x,np.cross(z,x),z)))

def motion(i,t,bones,sides,fade,between):
    u = fade(t,.18,2.02)-fade(t,2.42,4.62)
    breath = np.sin(2*np.pi*t/4.8)
    base = np.array([0.,166.,0.])
    dumbbell = np.zeros(3)
    rot = [Rotation.identity() for _ in bones]
    spine,head = 1,2
    lean,look,roll,lift = .6*breath,breath,0,0
    lying = i in (1,5,13,16,17)
    if lying:
        pad = 88 if i in (1,16) else 0
        base = np.array([0.,pad+36.,0.])
        rot[0] = turn('x',-90)
        lean = -85 + (29*u if i==5 else 0)
        look = -73 + (24*u if i==5 else 0)
    elif i==2:
        base[:] = [-35,166,-53]
        lean,look = 68-2*u,29-2*u
    elif i in (4,8):
        base[:] = [0,104,0]
        if i==4:
            lean,look,lift = 3,21,24+9*u
        else:
            lift = 15*u
    elif i==6:
        base[:] = [0,165+61*u,-55+96*u]
        lean,look = 13*(1-u),5*(1-u)
    elif i==7:
        base[:] = [0,166-25*u,-51*u]
        lean,look = 60*u,39*u
    elif i==9:
        rotFoot = turn('x',31*u)
        base += [0,25,0]+np.array([0,-32,41])-rotFoot.apply([0,-32,41])
    elif i==10:
        lift = 24*u
    elif i==11:
        roll = 25*u
    elif i==12:
        stride = fade(t,.18,1.30)-fade(t,3.32,4.62)
        depth = fade(t,.83,2.12)-fade(t,2.45,3.83)
        base[:] = [0,166-31*stride-48*depth,79*stride+37*depth]
        lean,look = 8*depth,3*depth
    elif i==14:
        base[:] = [0,160+156*u,4-15*np.sin(np.pi*u)]
        lean,look,lift = -4*u,-9*u,47*(1-u)
    rot[spine] = turn('z',roll)*turn('x',lean)
    rot[head] = turn('z',roll*.85)*turn('x',look)
    chest = base + rot[0].apply([0,22,0])
    for s,(thigh,shin,foot,arm,fore,hand,eye,lid) in sides.items():
        def link(j,k,vector):
            rot[j] = between(bones[k][2]-bones[j][2],vector)
        hip = base + [31*s,0,0]
        ankle = bones[foot][2].copy()
        pole = [s*.13,0,1]
        if lying and i!=17:
            ankle[:] = [s*50,32,89 if pad else 114]
            pole = [s*.16,1,0]
        elif i==17:
            angle = -7-80*u
            rot[thigh] = rot[shin] = rot[foot] = turn('x',angle-90)
        elif i==2:
            ankle[:] = [-75,32,-66] if s<0 else [5,114,-121]
        elif i in (4,8):
            ankle[:] = [s*60,32,74]
        elif i==6:
            if s<0:
                ankle[:] = [s*49,92,42]
            else:
                travel = fade(u,.16,.95)
                ankle[:] = [s*49,32+60*fade(u,0,.49)+13*np.sin(np.pi*u),-65+107*travel]
        elif i==9:
            ankle += base-[0,166,0]
            rot[foot] = rotFoot
        elif i==12:
            if s<0:
                ankle += [0,32*np.sin(np.pi*stride),166*stride]
            else:
                rot[foot] = turn('x',65*depth)
                ankle += np.array([0,-32,43])-rot[foot].apply([0,-32,43])
                pole = [0,-.8,1]
        elif i==14:
            rot[foot] = turn('x',24)
            ankle = hip+[s*1,-130,-34]
        if i!=17:
            lengths = [np.linalg.norm(bones[b][2]-bones[a][2]) for a,b in ((thigh,shin),(shin,foot))]
            knee = bend(hip,ankle,pole,*lengths)
            link(thigh,shin,knee-hip)
            link(shin,foot,ankle-knee)

        shoulder = chest+rot[spine].apply([66*s,111+lift,0])
        thumb = [0,0,1]
        if i in (3,15):
            angle = 12+124*u
            upper = np.array([17*s,-64,6+12*u])
            lower = turn('x',-angle).apply([8*s,-74,0])
            rot[hand] = turn('x',-angle)*turn('y',90*s if i==3 else 0)
        elif i==16:
            upper = np.array([32*s,59,-6])
            lower = turn('x',-103*u).apply([0,74,0])
            rot[hand] = turn('x',180-103*u)
        elif i==4:
            upper = np.array([9*s,54+9*u,-40+17*u])
            lower = np.array([-58*s,-27+69*u,-39])
            wrist = shoulder+unit(upper)*np.linalg.norm(bones[fore][2]-bones[arm][2])
            wrist += unit(lower)*np.linalg.norm(bones[hand][2]-bones[fore][2])
            dumbbell[:] = [0,7-abs(wrist[0]),-23]
            rot[hand] = turn('x',-90)*turn('z',-s*90)
        elif i==8:
            angle = np.deg2rad(64*u)
            upper = np.array([s*63*np.cos(angle),67*np.sin(angle),23*np.cos(angle)])
            lower = np.array([s*(8+26*u),74,1])
            rot[hand] = grip(lower,[-s,0,0])
        elif i in (1,13):
            height = -35 if i==1 else -21
            angle = np.deg2rad(height+(93-height)*u)
            upper = np.array([s*57*np.cos(angle),66*np.sin(angle),28*np.cos(angle)])
            lower = np.array([-s*6,74,0])
            rot[hand] = grip(lower,[-s,0,0])
        elif i==2 and s<0:
            upper = np.array([-28,-60+57*u,-64*u])
            lower = np.array([-4,-74,7])
            rot[hand] = grip(lower,thumb)
        elif i in (2,5,11,14) and (i!=11 or s>0):
            if i==2:
                target,pole = np.array([26,99,81]),[1,0,-1]
            elif i==5:
                target = chest+rot[spine].apply([24*s,86+16*s,52])
                pole = [s,-.9,.25]
            elif i==11:
                # The waistband follows the pelvis and spine with the same weights as its mesh.
                belt = np.array([51.,14.,2.])
                anchor = chest + .7*belt + .3*rot[spine].apply(belt)
                fingers = np.array([-.28,-.54,.8])
                outward = np.array([.945,0,.327])
                waist_hand = turn('z',.3*roll)*grip(fingers,np.cross(fingers,outward))
                target = anchor + 10*outward - waist_hand.apply([1,-7,0])
                pole = [1,0,-.32]
            else:
                target,pole = np.array([103*s,447,79]),[s,-1,-.55]
                thumb = [-s,0,0]
            upper_length = np.linalg.norm(bones[fore][2]-bones[arm][2])
            lower_length = np.linalg.norm(bones[hand][2]-bones[fore][2])
            elbow = bend(shoulder,target,pole,upper_length,lower_length)
            upper,lower = elbow-shoulder,target-elbow
            rot[hand] = grip(lower,thumb)
            if i==2:
                rot[hand] = turn('y',-90)*turn('z',90)
            elif i==5:
                rot[hand] = rot[spine]*turn('z',-90*s)*turn('y',-90*s)
            elif i==11:
                rot[hand] = waist_hand
        elif i==17:
            upper,lower = np.array([19*s,-25,60]),np.array([5*s,-7,74])
            rot[hand] = turn('y',-90*s)*turn('z',90*s)
        else:
            upper = np.array([s*21.,-64,0])
            lower = np.array([s*14.,-72,9])
            if i==7:
                upper[2],lower[2] = 22*(1-u),47*(1-u)
                thumb = [-s,0,0]
            if i==11:
                upper[0] = -21+18*u
            rot[hand] = grip(lower,thumb)
        link(arm,fore,upper)
        # Carry the roll through the forearm instead of twisting the mesh at the wrist.
        rest = bones[hand][2]-bones[fore][2]
        rot[fore] = between(rot[hand].apply(rest),lower)*rot[hand]
        rot[eye] = rot[head]*turn('y',2*breath)
        blink = 1-fade(min(abs(t-.65),abs(t-3.4)),.023,.135)
        rot[lid] = rot[head]*turn('x',127*blink)
    local = [r if p<0 else rot[p].inv()*r for r,(_,p,_) in zip(rot,bones)]
    return base,np.stack([r.as_quat() for r in local]),lift,dumbbell
