import sys
# gen_extras.py <lang> <prefix> <S> -> writes <prefix>-x<i>.s/.p and prints batch list
lang,prefix,S=sys.argv[1:4]
base=['tour-off',f'language {lang}']
X=[]
def b(name,lines,shots,tour=False):
    sc=([f'language {lang}'] if tour else base)+lines
    X.append((name,sc,shots))
b('settings',['settings'],[(20,'settings')])
b('credits',['credits'],[(20,'credits')])
for n in range(1,7): b(f'tour{n}',[f'tour-step {n}'],[(22,f'tour{n}')],tour=True)
b('unavail',['country switzerland','wait 8000','explore','wait 6000','landscape-failed'],[(30,'unavailable')])
b('compact',['compact','country japan','front 1','wait 12000','explore','wait 9000','tab weather','wait 7000','tab history','wait 7000','tab trail'],[(18,'compact-carousel'),(33,'compact-trail'),(40,'compact-weather'),(47,'compact-history')])
b('arrival',['country switzerland','front 0','wait 8000','explore','wait 15000','progress 1'],[(38,'arrival'),(44,'arrival2')])
b('offline',['weather-offline','country china','front 2','wait 8000','explore','wait 7000','tab weather'],[(30,'offline-weather')])
out=[]
for name,sc,shots in X:
    open(f'{S}/{prefix}-{name}.s','w').write('\n'.join(sc)+'\n')
    open(f'{S}/{prefix}-{name}.p','w').write('\n'.join(f'{t} {prefix}-{n}' for t,n in shots)+'\n')
    out.append(f'{S}/{prefix}-{name}.s:{S}/{prefix}-{name}.p')
print(' '.join(out))
