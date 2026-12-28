import csv,pathlib,sys,statistics
def rows(name):
 return list(csv.DictReader(open('run/'+name+'.csv')))
def calc(name):
 rr=rows(name)
 t=[int(r['elapsed_ns'])*1e-9 for r in rr]
 d=[b-a for a,b in zip(t,t[1:])]
 size=[int(r['displays']) for r in rr]
 dd=[dt for dt,i in zip(d,size[1:]) if i]
 peak= max(size)
 print(name,'duration %.3f'%t[-1],'n',len(rr),'mean %.1f'%((len(t)-1)/(t[-1]-t[0])),'p95_ms %.2f'%(sorted(d)[int(.95*len(d))]*1000),'active fps', round(len(dd)/sum(dd),1) if dd else '--','active frames',len(dd),'peak',peak,'last',size[-1],'entities',rr[0]['entities'],rr[-1]['entities'],'heap',rr[0]['heap_MiB'],rr[-1]['heap_MiB'],'audio',rr[0]['audio_bytes'],rr[-1]['audio_bytes'])
if __name__=='__main__':
 for f in sys.argv[1:]:calc(f)
