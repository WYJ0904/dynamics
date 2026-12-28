from test import *
def trial(name,n,disable=False):
 # Build an unsupported roof of side 2*n+1 on a single three-block pier.
 # Player stands at (322,70,310); Lab breaks the block three positions south.
 act('fill 314 70 306 330 90 322 air','fill 314 69 306 330 69 322 obsidian',
     'fill 322 70 313 322 72 313 stone_bricks',
     f'fill {322-n} 73 {313-n} {322+n} 73 {313+n} oak_planks',
     'gamemode creative','tp @s 322 70 310 0 0','dynamics off' if disable else 'dynamics on')
 time.sleep(1)
 mark=len(log())
 act('bench '+name+' 7200 -1')
 time.sleep(1)
 act('mine')
 time.sleep(2)
 y=73 if disable else 72
 empty=70 if disable else 73
 act(f'execute if block 322 {y} 313 oak_planks run say {name}_CENTER_OK',
     f'execute if block 322 {empty} 313 air run say {name}_EMPTY_OK',
     f'execute if block {322+n} {73 if disable else 70} 313 oak_planks run say {name}_BEAM_OK','dynamics status')
 wait('LAB end '+name,mark)
 out=log()[mark:]
 print([x for x in out.splitlines() if 'support lost' in x or '_OK' in x or 'mine true' in x])
 assert all(name+x+'_OK' in out for x in ('_CENTER','_EMPTY','_BEAM'))
 assert ('support lost=' in out)!=disable
 calc(name)
def blast():
 act('gamemode spectator','tp @s 329 73 305 29 4','dynamics on','dynamics preset balanced','dynamics slow off','fill 314 70 306 330 90 322 air','fill 314 69 306 330 69 322 obsidian','fill 322 70 315 322 76 315 oak_planks','fill 319 77 313 325 77 317 bricks','fill 319 78 313 325 78 317 oak_planks')
 time.sleep(1.5)
 mark=len(log())
 act('bench TNT 8500 -1')
 time.sleep(1)
 act('summon tnt 322.5 70 315.5 {fuse:30}')
 wait('LAB end TNT',mark)
 print([x for x in log()[mark:].splitlines() if 'support lost' in x])
 calc('TNT')
 act('dynamics status','fill 314 69 306 330 90 322 air')
if __name__=='__main__':
 act('dynamics slow off','dynamics preset balanced','time set 10000')
 trial('disabled',1,True)
 for n in (1,2,3):trial('pier'+str(n),n)
 blast()
