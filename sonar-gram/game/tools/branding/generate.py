"""Draw the Sonar Gram sunrise emblem. Requires Pillow with RAQM and Noto Serif fonts."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageColor, ImageChops
from math import cos, sin, pi

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT/'app/src/main/res'
STORE = ROOT/'store'
S = 3
N = 512*S
teal = '#073B39'

def mix(a,b,t):
    return tuple(round(x+(y-x)*t) for x,y in zip(ImageColor.getrgb(a),ImageColor.getrgb(b)))

def gradient(width,height,start,end):
    line=Image.new('RGB',(1,height))
    line.putdata([mix(start,end,i/(height-1)) for i in range(height)])
    return line.resize((width,height)).convert('RGBA')

def xy(pts): return [(round(x*S),round(y*S)) for x,y in pts]
def poly(col,*pts): draw.polygon(xy(pts),fill=col)
def line(col,w,*pts): draw.line(xy(pts),fill=col,width=round(w*S),joint='curve')
def oval(col,x,y,a,b): draw.ellipse(xy([(x-a,y-b),(x+a,y+b)]),fill=col)
def arc(p,q,r,n=26):
    return [tuple((1-t)**2*a+2*t*(1-t)*b+t*t*c for a,b,c in zip(p,q,r)) for t in [i/n for i in range(n+1)]]
def field(col,*pts): poly(col,*pts,(530,520),(-10,520))

def palm(x,y,k):
    def p(a,b): return (x+a*k,y+b*k)
    poly('#56352B',*arc(p(-6,-2),p(14,92),p(-37,191)),*arc(p(-10,191),p(30,94),p(4,0)))
    line('#B86C31',3*k,*arc(p(-4,4),p(16,95),p(-32,184)))
    for i,(a,b,m,h) in enumerate([(-47,-57,-44,-59),(53,-57,20,-68),(-109,0,-68,-59),(96,4,55,-56),(-89,59,-67,-4),(70,71,55,-9),(-26,83,-45,25)]):
        top=arc(p(0,0),p(m,h),p(a,b))
        bottom=arc(p(0,0),p(m*.75,h+46),p(a,b))
        for j in (12,17,21):
            bottom[j]=tuple((5*c+d)/6 for c,d in zip(top[j],bottom[j]))
        poly(['#064E41','#096347','#083F3A'][i%3],*top,*reversed(bottom))
        line('#559841',3*k,*top[:21])
    for a,b in [(-6,10),(6,12),(2,20)]: oval('#AA6327',x+a*k,y+b*k,5*k,6*k)

art=gradient(N,N,'#EB6430','#FFEC86'); draw=ImageDraw.Draw(art)
for i in range(24):
    a=i*pi/12
    poly('#FFB543',(238,186),*[(238+260*cos(b),186+260*sin(b)) for b in (a,a+.071)])
oval('#FFD353',231,189,131,131); oval('#FFF9BB',231,189,112,112)
for x,y,w in [(66,123,50),(113,133,41),(329,151,65),(369,140,40),(146,160,36)]: oval('#FFF2A1',x,y,w,4)
for x,y,k in [(156,105,1),(204,76,.6),(112,82,.48)]:
    for d in [-1,1]: poly('#453126',*arc((x,y),(x+d*11*k,y-26*k),(x+d*36*k,y-19*k)),*arc((x+d*36*k,y-19*k),(x+d*16*k,y-16*k),(x,y+5*k)))
for x in range(5,545,33):
    oval('#6F9535',x,230+22*sin(x/41),34,44)
    oval('#1A7048',x,258+21*sin(x/27),36,47)
field('#58A735',*arc((-10,242),(270,275),(530,228)))
field('#EFE049',*arc((-10,252),(270,292),(530,246)))
palm(364,135,1.05)
field('#118D96',(-10,315),(530,274))
field('#085C72',*arc((-10,384),(346,350),(530,328)))
for x,y,w in [(369,301,87),(404,313,78),(293,358,90),(271,370,61),(349,389,87),(309,410,40),(350,426,85)]:
    oval('#78E3C5',x,y,w,3)
# Sunlit gable, recessed veranda, terracotta roof and a golden ridge.
poly('#673427',(87,289),(89,219),(214,205),(325,229),(319,316),(196,333))
poly('#FFCA58',(87,288),(90,211),(147,150),(217,221),(214,322))
poly('#DE7229',(216,221),(325,215),(320,306),(214,323))
poly('#8E3922',(216,225),(327,206),(324,262),(217,277))
for x in (235,280):
    poly('#39272A',(x,254),(x+24,250),(x+24,287),(x,291))
    line('#FFAE40',4,(x+12,252),(x+12,289))
for x in (91,198,315): line('#763121',9,(x,225),(x,315))
poly('#432429',(122,306),(122,242),(162,247),(162,319)); line('#B35A25',6,(126,300),(126,245),(162,250))
oval('#963F1F',145,206,12,13); oval('#4A2C27',145,206,8,9)
poly('#6D271C',(53,227),(143,133),(259,120),(348,229),(212,250),(145,173),(67,239))
poly('#F18124',(141,138),(267,124),*arc((267,124),(294,179),(352,217)),(212,237))
for j in range(1,8):
    x=143+16*j; line('#FFC13A',5,*arc((x,139-j*2),(x+29,191-j*2),(x+71+j,232-j*2)))
line('#FFE26D',10,(52,224),(143,133),(268,120));line('#FFAC29',10,(143,134),(212,236),(353,215))
# Riverbank and terraces.
field('#146A3F',*arc((-10,255),(103,282),(294,328)),*arc((294,328),(100,353),(495,451)))
poly('#BBD833',*arc((-10,251),(107,269),(294,328)),*arc((294,328),(178,304),(-10,349)))
poly('#FFE15A',*arc((0,299),(205,337),(293,328)),*arc((293,328),(165,363),(0,311)))
poly('#68AD32',*arc((5,332),(157,326),(331,425)),*arc((331,425),(173,373),(5,407)))
field('#0D5442',*arc((-10,366),(175,388),(530,505)))
line('#88BF33',8,*arc((130,347),(160,389),(226,433)))
# Foreground paddy ears.
for x,y,dx,dy in [(179,436,-68,-115),(123,396,-48,-120),(225,449,-54,-89)]:
    stem=arc((x,y),(x+dx*.4,y+dy*1.17),(x+dx,y+dy))
    line('#F0AD2B',4,*stem)
    for i in range(9,26,4):
        a,b=stem[i]
        for sign in (-1,1):
            poly('#FFE468' if sign==1 else '#FFA425',*arc((a,b),(a+13*sign,b-1),(a+17*sign-6,b-22)),*arc((a+17*sign-6,b-22),(a-3,b-15),(a,b)))
# Circular seal on a full-bleed background for legacy launchers and Play.
seal=Image.new('RGBA',(N,N)); draw=ImageDraw.Draw(seal)
oval('#032D2E',256,264,240,240); oval('#FFA824',256,256,240,240); oval('#FFE783',256,250,235,235); oval(teal,256,256,225,225)
mask=Image.new('L',(N,N)); ImageDraw.Draw(mask).ellipse(xy([(38,38),(474,474)]),255)
seal.paste(art,(0,0),mask)
icon=gradient(N,N,'#0A5950','#042B33'); icon.alpha_composite(seal)

def save(image,path,size):
    path.parent.mkdir(exist_ok=True,parents=True)
    image.resize((size,size),Image.Resampling.LANCZOS).save(path,optimize=True)

save(icon,STORE/'icon-512.png',512)
foreground=Image.new('RGBA',(N,N)); side=round(N*.666)
foreground.alpha_composite(seal.resize((side,side),Image.Resampling.LANCZOS),((N-side)//2,)*2)
for dpi,size in zip(('ldpi','mdpi','hdpi','xhdpi','xxhdpi','xxxhdpi'),(36,48,72,96,144,192)):
    save(icon,RES/f'mipmap-{dpi}/ic_launcher.png',size)
    save(foreground,RES/f'drawable-{dpi}/sg_foreground.png',size*9//4)
save(seal,RES/'drawable-nodpi/sg_seal.png',512)
# Landscape listing. Preserve a quiet crop margin around both titles.
canvas=gradient(1024*S,500*S,'#052E34','#116354'); draw=ImageDraw.Draw(canvas)
for i,col in enumerate(['#1C7960','#145E4D','#0B443E','#063336']):
    y=347+i*35
    poly(col,*arc((0,y-66),(545,y+112),(1024,y-15)),(1024,500),(0,500))
for i in range(3): line('#26775F',1.5,*arc((0,314+i*23),(450,505+i*19),(1024,375+i*12)))
canvas.alpha_composite(seal.resize((385*S,385*S),Image.Resampling.LANCZOS),(56*S,54*S))
fonts=Path('/usr/share/fonts/truetype/noto')
for txt,font,size,y,color in [('সোনার গ্রাম','NotoSerifBengali-Black',87,206,'#FFDD76'),('SONAR GRAM','NotoSerif-Bold',44,320,'#FFF3D5')]:
    font=ImageFont.truetype(str(fonts/(font+'.ttf')),size*S)
    l,t,r,b=draw.textbbox((0,0),txt,font=font)
    p=(705*S-(l+r)//2,y*S-(t+b)//2)
    draw.text((p[0],p[1]+4*S),txt,font=font,fill='#023633'); draw.text(p,txt,font=font,fill=color)
for x in (482,875): line('#F9B43E',2,(x,320),(x+50,320))
canvas.convert('RGB').resize((1024,500),Image.Resampling.LANCZOS).save(STORE/'feature-1024x500.png')
