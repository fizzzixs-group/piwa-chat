import json,re,sys
cases=[x.strip().split('|') for x in open('cases')]
def words(s):return re.findall(r'[а-яёa-z0-9]+',s.lower())
def ngrams(s,n=5):
 t=words(s)
 return {tuple(t[i:i+n]) for i in range(len(t)-n+1)}
def read(filename):
 return [json.loads(s) for s in open(filename)]
models=sys.argv[1:]
all_results=[read(m) for m in models]
assert all(len(rr)==len(cases) for rr in all_results)
for name,rr in zip(models,all_results):
 overlap=sum(bool(ngrams(c[0])&ngrams(r)) for c,r in zip(cases,rr))
 facts=sum(bool(re.search(regex,rr[i].lower())) for i,regex in [(2,'день рождения|днём рождения|поздрав'),(3,'под синим креслом'),(5,'пончик'),(7,'воскресен')])
 print(name,'анкет с дословным совпадением от пяти слов',overlap,'из 8, совпадений по ключевым словам',facts,'из 4')
for i,fields in enumerate(cases):
 print('\n',fields[0])
 print(*fields[1:],sep='\n')
 for m,r in zip(models,all_results):
  print(m,'—',r[i])
