"""Original soundscapes and illustrated soil swatches. Python 3, NumPy, SciPy and Pillow."""
from pathlib import Path
import numpy as np, wave, json, zlib, hashlib
from scipy.signal import butter,sosfilt
from PIL import Image,ImageDraw
root=Path('app/src/main/assets/village')
root.mkdir(exist_ok=True,parents=True)
rate=22050
seconds=75
# Wind in reeds, bank wash, rain, frogs, birds and cicadas. Pan individual
# calls across the bank. Each month pair has its own acoustic habitat.
def bank(season):
    rng=np.random.default_rng(1129+season)
    n=rate*seconds
    t=np.arange(n)/rate
    mix=np.zeros((n,2))
    def band(l,h):
        a=sosfilt(butter(3,[l,h],fs=rate,btype='band',output='sos'),rng.standard_normal(n))
        return a/a.std()
    rain=[0,1,.12,0,0,.03][season]
    for c in range(2):
        gust=(1+.48*np.sin(.58*t+c*.38)+.22*np.sin(1.27*t))
        wavelet=(.53+.47*np.cos(2.7*t+.65*np.sin(t*.53)+c*.39))**3
        mix[:,c]=band(90,345)*.033*gust+band(420,1550)*(.015+.032*wavelet)+band(2100,8400)*(.005*gust+rain*.054)
        mix[:,c]+=band(4350-season*180,4500-season*180)*(.5+.5*np.sin(t*23))**2*.018*(1+np.sin(.35*t+c))
    def call(at,dur,freq,glide,wobble,vol,pan,beat=0):
        start=int(at*rate); m=min(int(dur*rate),n-start)
        if m<1:return
        x=t[:m]; q=x/dur
        voice=np.sin(2*np.pi*(freq*x+.5*glide*x*q)+wobble*np.sin(41*x))
        voice*=vol*np.sin(np.pi*q)**1.6*(.72+.28*np.cos(beat*x))
        mix[start:start+m,0]+=voice*np.sqrt(1-pan);mix[start:start+m,1]+=voice*np.sqrt(pan)
    for j in range(85+int(rain*380)):
        call(rng.uniform(0,seconds),rng.uniform(.018,.065),rng.uniform(450,1600),660,0,rng.uniform(.025,.105),rng.random())
    for j in range([32,16,40,21,15,54][season]):
        at=rng.uniform(0,seconds); pan=rng.random(); base=rng.uniform(1420,3220)
        for k in range(rng.integers(2,6)):
            call(at,.17,base,rng.uniform(-820,630),rng.uniform(2,12),.105,pan)
            at+=rng.uniform(.16,.33)
    for j in range([7,34,20,9,3,13][season]):
        at=rng.uniform(0,seconds); pan=rng.random()
        for k in range(3):
            call(at+k*.33,.28,380,-95,2,.088,pan,174);call(at+k*.33,.28,760,-190,4,.048,pan,174)
    mix*=np.clip(np.minimum(t,seconds-t)*1.2,0,1)[:,None]
    with wave.open(str(root/f'bank{season}.wav'),'wb') as f:
        f.setparams((2,2,rate,0,'NONE','')); f.writeframes((np.tanh(mix)*31000).astype('<i2').tobytes())

def meadow(index):
    rng=np.random.default_rng(2500+index)
    # 8x8 tiles, repeatable islands of silt, stones, blades, rushes and blooms.
    palette=['829942','5c9c47','53925f','b9a466','649c72','9ca657','578b35','ad935f','789a53']
    rgb=np.array(list(bytes.fromhex(palette[index])))
    height=np.zeros((512,512))
    for k,a in [(8,33),(32,25),(128,14),(256,10)]:
        h=Image.fromarray(rng.normal(0,a,(k,k)).astype('float32')).resize((512,512),Image.Resampling.BICUBIC)
        height+=np.asarray(h)
    im=Image.fromarray(np.clip(rgb+height[:,:,None]*[1,.87,.48],0,255).astype('uint8'))
    d=ImageDraw.Draw(im,'RGBA');pick=rng.integers
    for i in range(5500):
        x,y=pick(512,size=2).tolist();w=int(pick(1,6))
        d.ellipse((x-w,y,x+w,y+w),fill=(57,43,17,75));d.arc((x-w,y-1,x+w,y+w-1),190,310,fill=(255,231,154,122))
    for i in range(1400):
        x,y=pick(512,size=2).tolist();h=int(pick(3,13));d.ellipse((x-5,y-1,x+5,y+2),fill=(25,45,20,85))
        for s in [-1,0,1]:
            d.line((x,y,x+s*4,y-h+abs(s)*3),fill=(46,81,28,173),width=2);d.line((x+1,y-2,x+s*4+1,y-h),fill=(223,236,123,190))
        if i%13==0:
            d.ellipse((x-2,y-h-2,x+2,y-h+2),fill=['#ffe78c','#fffdef','#ffa074'][index%3]);d.point((x,y-h),fill='#db7321')
    im.save(root/f'meadow{index}.png')

stamp=hashlib.sha256(Path(__file__).read_bytes()).hexdigest()
manifest=root/'manifest.json'
known=json.loads(manifest.read_text()) if manifest.exists() else {}
def valid(path):
    entry=known.get('files',{}).get(path.name,{})
    return known.get('script')==stamp and path.exists() and entry.get('crc')==zlib.crc32(path.read_bytes())
files={}
for stem,ext,count,make in [('meadow','png',9,meadow),('bank','wav',6,bank)]:
    for i in range(count):
        p=root/f'{stem}{i}.{ext}'
        if not valid(p): make(i)
        files[p.name]=dict(bytes=p.stat().st_size,crc=zlib.crc32(p.read_bytes()))
        if ext=='wav':
            with p.open('rb') as stream:
                stream.read(44)
                files[p.name]['blocks']=[zlib.crc32(block) for block in iter(lambda: stream.read(16384), b'')]
manifest.write_text(json.dumps(dict(script=stamp,files=files),indent=2))
print('Village assets',sum(f['bytes'] for f in files.values()))
