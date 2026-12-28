from pathlib import Path
import os,sys,time,subprocess
r=Path('run')
p=r/'action'
def act(*cmds):
 start=time.monotonic()
 while p.exists():
  if time.monotonic()-start>150:raise TimeoutError('action pending')
  time.sleep(.12)
 print(*cmds,flush=True)
 (r/'temp.act').write_text('\n'.join(cmds),encoding='utf-8')
 (r/'temp.act').rename(p)
 while p.exists():
  if time.monotonic()-start>150:raise TimeoutError('action timeout')
  time.sleep(.12)
def shot(name,wait=1.5):
 time.sleep(wait)
 act('shot '+name)
 for i in range(100):
  if (r/(name+'.png')).is_file():break
  time.sleep(.15)
 time.sleep(.45)
 subprocess.run(['ffmpeg','-loglevel','error','-y','-i',str(r/(name+'.png')),'-vf','scale=760:-2',name+'.jpg'],check=True)
if __name__=='__main__':
 for part in sys.argv[1:]:
  if part.startswith('+'):time.sleep(float(part[1:]))
  elif part.startswith('@'):shot(part[1:],.1)
  else:act(*part.split('|'))
