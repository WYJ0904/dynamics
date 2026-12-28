from act import *
from stats import calc
def log():
 return Path('final.log').read_text(encoding='utf-8',errors='replace')
def wait(term,baseline,timeout=50):
 start=time.monotonic()
 while time.monotonic()-start<timeout:
  if term in log()[baseline:]:return
  time.sleep(.4)
 raise TimeoutError(term)
def build(size):
 z={'small':310,'medium':300,'large':291}[size]
 act('dynamics preset balanced', 'dynamics slow off','tp @s 322 64 %d 0 0'%z)
 time.sleep(1)
 mark=len(log())
 act('dynamics demo '+size)
 wait('0/'+{'small':'111','medium':'489','large':'968'}[size]+' @',mark,12)
 print('built',size,flush=True)
def takes(name,size,mode='movie',slow='half',bench=9000):
 cam={'small':('330 66 314 34 -4','322.5 68.7 325.5 -0.91 0.21 2.2',11150,6600),
      'medium':('309 68 303 -30 0','322.5 70 325.5 1.06 0.2 6.6',11500,9400),
      'large':('344 75 294 35 -10','322.5 80 325.5 -0.93 0.37 3.3',11800,10200)}[size]
 movie=mode=='movie'
 act('dynamics reset','dynamics preset '+('cinema' if movie else 'balanced'),'dynamics slow '+(slow if movie else 'off'),'time set '+str(cam[2]),'tp @s '+cam[0])
 time.sleep(3 if movie else 2)
 duration=cam[3] if movie else bench
 mark=len(log())
 act(f'{mode} {name} {duration} 1500 '+cam[1])
 wait(('LAB saved ' if movie else 'LAB end ')+name,mark,50)
 assert '[Dynamics] done '+size in log()[mark:],log()[-700:]
 act('dynamics status')
 calc(name)
if __name__=='__main__':
 for token in sys.argv[1:]:
  if token=='clear':act('dynamics clear')
  elif token=='gc':act('collect','dynamics status');time.sleep(1)
  elif token.startswith('build'):build(token[5:])
  else:
   name,size,mode=token.split(':')
   takes(name,size,mode)
