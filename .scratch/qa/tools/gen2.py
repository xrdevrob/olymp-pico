import sys
# gen2.py <lang> <prefix> <S> -> prints batch specs: a carousel pass, then one batch per Japanese hike
lang,prefix,S=sys.argv[1:4]
out=[]
def batch(name, steps):
    sc=['tour-off',f'language {lang}','wait 9000']; plan=[]; t=12
    for lines,secs,shot in steps:
        sc.extend(lines+[f'wait {int(secs*1000)}'])
        if shot: plan.append(f'{int(t+secs-1)} {prefix}-{shot}')
        t+=secs
    open(f'{S}/{prefix}-{name}.s','w').write('\n'.join(sc)+'\n'); open(f'{S}/{prefix}-{name}.p','w').write('\n'.join(plan)+'\n')
    out.append(f'{S}/{prefix}-{name}.s:{S}/{prefix}-{name}.p')
steps=[]
for c in ['switzerland','china','japan']:
    steps.append(([f'country {c}'],3,None))
    for i in range(5): steps.append(([f'front {i}'],5,f'car-{c}-{i}'))
batch('carousels',steps)
for i in range(5):
    steps=[(['country japan',f'front {i}'],4,None),(['explore'],12,f'jp{i}-trail'),(['waypoint 0'],6,f'jp{i}-start'),
           (['tab weather'],7,f'jp{i}-weather'),(['tab history'],7,f'jp{i}-history')]
    if i==0: steps.append((['tab trail','progress 1'],8,f'jp{i}-arrival'))
    batch(f'jp{i}',steps)
print(' '.join(out))
